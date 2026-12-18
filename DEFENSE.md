# TicketFlow defense notes

## A five-minute demonstration

1. Show the architecture diagram in README. Four Spring processes share one physical PostgreSQL cluster. Each service logs in with a different role and owns a separate schema. No application joins another service's tables. This is cheap to run but shares a failure domain.
2. Open pgAdmin on both database servers. Run the first two queries in inspect.sql. Identify the writer and read-only standby. Explain that a commit need not wait for the standby.
3. Run demo.ps1. Trace one UUID in Kafka UI from BookingCreated to PaymentSucceeded and BookingConfirmed. Find its ticket in notification.notifications. Repeat with the failed payment and show the seat is free again.
4. Run java tests/Race.java 100 73 on a free seat. Explain why 99 conflicts are correct. Run the duplicate-seat check in inspect.sql. The result should have no rows.
5. Show the physical partitions, then show the execution plan filtered by one booking UUID. Return to the race winner after five minutes and show EXPIRED. The application checks every two seconds, so release can lag the deadline.

## What the instructor may ask

**1. How do you know whether this scales?** Measure completed requests per second and p95 latency, which 95 percent of requests meet or beat. The race is a contention test, not a sustained production benchmark. The initial local run sent 100 competing requests, observed one 200 and 99 conflicts, 36.7 requests/s and p95 of 2,371 ms. Startup, hardware and other workloads affect these numbers. Repeat with warm services and compare distinct seats versus one hot seat. A single seat must serialize even if you add more service instances.

**2. Why SQL?** A concert has many seats. A seat is identified by concert and seat number. A booking references that pair. The current holder is stored separately from past booking attempts. The partial unique index allows multiple failed attempts but at most one active booking. Check db/01-schema.sql. Prices come from inventory, never the request.

**3. Why these indexes?** The seats primary key supports a concert lookup and a single seat update. The customer index starts with equality on customer and follows with descending creation time for recent bookings. The expiry index contains only pending rows. Every additional index costs writes. With tiny tables PostgreSQL may correctly choose a sequential scan.

**4. Why JSON?** Kafka carries JSON strings. Jackson maps those strings to Event records. IDs are UUIDs, timestamps represent instants, and prices use integer KZT. Add optional fields within version 1. Old readers ignore extra properties. Breaking changes require a reader upgrade before publishing a new version. Unknown versions are rejected. The shared record is convenient but couples releases.

**5. What if a replica is behind?** The catalog can tolerate old results and caches for ten seconds. The booking decision always runs on the primary. PostgreSQL streams WAL to a standby initialized by pg_basebackup -R. An asynchronous standby can miss acknowledged writes after a primary crash. There is no automatic promotion. An extended outage beyond retained WAL may require reseeding.

**6. What is partitioned?** The history table is hash partitioned by booking UUID. Each booking's changes land in one child. Equality lookup permits partition pruning. Time-only reports touch all four. This is local partitioning, not cross-server sharding. The standby has a copy of every partition.

**7. Why can't two buyers win?** Under PostgreSQL READ COMMITTED the conditional UPDATE locks the row. A waiting writer rechecks holder IS NULL against the updated row. Zero returned rows means conflict. A partial unique index provides an additional safeguard. Spring commits the seat, booking, history and outbox together or rolls them all back. An advisory transaction lock serializes retries of the same UUID. It does not coordinate different buyers, the seat update does.

**8. What if a component crashes?** A committed unsent event stays in outbox. The relay retries on a later polling cycle. A crash after Kafka acknowledges but before sent_at commits can cause duplicates. Each consumer inserts the event UUID in its own inbox in the same local transaction as its effect. Kafka offsets are acknowledged after processing. This provides at-least-once delivery with idempotent database effects. After bounded listener retries unresolved records go to ticketflow.events.DLT for operator review. A dead-lettered workflow may need manual recovery.

**9. Is this consensus?** One writer serializes seat claims. A single KRaft controller cannot demonstrate majority failover across nodes. The standby is not a voting consensus cluster. During a database partition, stop sales if the writer is unreachable. Promoting the standby safely would require fencing the old writer, checking replication lag and a separate coordinated election mechanism. The system chooses correctness over accepting independent sales on both sides. Notifications converge later.

**10. Why a saga?** Each service commits independently. Payment failure releases inventory. A late successful payment cannot revive an expired booking. The booking consumer requests a refund, then payment records REFUNDED and emits PaymentRefunded. The expiry worker and payment handler lock the same booking row. No global transaction spans PostgreSQL and Kafka.

## Failure drill

For a controlled broker outage use docker compose stop kafka. Submit a fresh booking manually, then inspect booking.outbox for a null sent_at. Run docker compose start kafka promptly. Wait for delivery and check payment.payments. Do not run demo.ps1 during the outage because it waits for payment. The single broker is a deliberate availability limit. Persistent volumes protect restarts, not disk loss.

## Boundaries

Local educational demo only. The API has no authentication or real payment provider. Credentials are local examples. Notification rows simulate delivery. Protect access and replace credentials before any public deployment. A single topic partition limits throughput. Each service currently has one instance. The relay waits for broker acknowledgements inside a separate batch transaction. Monitor backlog and disk growth during long outages. There is no automatic dead-letter replay, automatic standby failover or multi-node consensus demo.
