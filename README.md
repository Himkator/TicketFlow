# TicketFlow

Four independent Spring Boot processes sell numbered concert seats. Each booking holds one seat for five minutes or until showtime, whichever comes first. Prices are whole KZT. The payment decision and notification are simulations. Use fictional customer names.

## React booking demo

After starting the four services, open the frontend folder and run npm ci followed by npm run dev. Visit http://127.0.0.1:5173. See the [browser walkthrough](frontend/README.md) for the live event feed and booking demonstration.

## Postman and Java packages

[Import and run both collections](postman/README.md). Each creates isolated test inventory. Use the lifecycle suite for the defense and the conflict suite to verify error handling.

Each application class only starts Spring. Controllers in controller/ map HTTP requests to DTOs. Classes in service/ own business decisions and transaction boundaries. repository/ contains JDBC queries. messaging/ filters Kafka events and delegates to the service. scheduler/ExpirationJob invokes the booking service, and cache/CatalogCache handles Redis. Dependencies are supplied by constructor injection.

## 1. Start locally

Choose one Java launcher. For IntelliJ, start Docker Compose, then open Services, select the Spring Boot group and click Run. If you previously launched with start.ps1, first run ./stop.ps1 from the project folder to release ports 28081 through 28084. To switch back, stop the IntelliJ group before using the script. The script skips healthy services already running in IntelliJ. Only processes launched by the script are managed by stop.ps1.

Open the root pom.xml in IntelliJ with Java 21. In the Maven panel select the root Lifecycle → package. Alternatively run mvn package from this folder. Maven builds shared first, then four executable JARs. Docker Desktop should be running with Linux containers.

```powershell
docker compose up -d --wait
docker compose ps
./start.ps1
./demo.ps1
java tests/Race.java 100 42
```

Use PowerShell from this directory. If the four apps are already running, go straight to demo.ps1. Alternatively run each Application main class from IntelliJ instead of start.ps1. The race requires a free seat at concert 2. Change 42 to another seat from 1 to 800 for immediate repeats. The winner is left unpaid so you can watch expiration. See run/*.log for each process. GET /ready tests HTTP and database connectivity, not Kafka readiness.

To stop local processes launched by the script run ./stop.ps1, then docker compose stop. Start again with docker compose up -d --wait and ./start.ps1. Named volumes retain data. SQL and pgAdmin server registration run on first initialization only. Do not delete the volumes to restart. Apply future schema changes as migrations.

## 2. Architecture

```mermaid
flowchart LR
  U[React via Vite or test clients] -->|HTTP 28081| C[Catalog]
  U -->|HTTP 28082| B[Booking]
  U -->|HTTP 28083| P[Payment simulator]
  U -->|HTTP 28084| N[Notification]
  C <-->|10 second cache| R[(Redis)]
  C -->|catalog writes and fallback| D[(PostgreSQL primary)]
  D -->|asynchronous WAL| S[(PostgreSQL standby)]
  C -->|catalog reads| S
  B -->|seats, bookings, partitioned history| D
  P -->|payments| D
  N -->|notifications| D
  C -->|outbox| K[Kafka ticketflow.events]
  B <-->|outbox and inbox| K
  P <-->|outbox and inbox| K
  K -->|inbox| N
  A[pgAdmin] --> D
  A --> S
  UI[Kafka UI] --> K
  K -->|KafkaJS observer| V[Local event feed]
  V -->|HTTP polling| U
```

See compose.yaml. Host ports bind to loopback. Docker services use their internal names and ports. The app uses 25432 and 25433 for the two PostgreSQL servers, 26379 for Redis and 29092 for Kafka. Kafka UI connects internally to kafka:19092. The short-lived broker-init container fixes volume ownership, then exits. There is one Kafka broker and one topic partition for business traffic. A separate dead-letter topic holds failed messages.

## 3. Make a booking by hand

Use PowerShell. Each HTTP call can also be made in Postman. Wait for Kafka delivery between stages.

```powershell
Invoke-RestMethod http://127.0.0.1:28081/events
Invoke-RestMethod http://127.0.0.1:28082/events/3/seats | Select-Object -ExpandProperty Count
$id = [guid]::NewGuid().ToString()
Invoke-RestMethod http://127.0.0.1:28082/bookings -Method Post -Headers @{'Idempotency-Key'=$id} -ContentType application/json -Body '{"concert":3,"seat":17,"customer":"Ali"}'
Invoke-RestMethod "http://127.0.0.1:28083/payments/$id"
# Once PENDING appears, choose true or false. Leave unpaid to observe expiration.
Invoke-RestMethod "http://127.0.0.1:28083/payments/$($id)?success=true" -Method Post
Invoke-RestMethod "http://127.0.0.1:28082/bookings/$id"
Invoke-RestMethod "http://127.0.0.1:28084/notifications/$id"
Invoke-RestMethod http://127.0.0.1:28082/customers/Ali/bookings
```

Reuse the UUID only to retry the same request. A different request with that UUID gets 409. A new UUID competing for a held seat also gets 409. Choose a free seat each time.

Create another concert to see how inventory is generated. Allow a few seconds for the consumer and up to ten seconds plus replica lag for the catalog.

```powershell
$body = @{title="River Sessions";venue="Hall B";startsAt=[DateTime]::UtcNow.AddDays(7).ToString("o");capacity=50;price=7000} | ConvertTo-Json
$new = Invoke-RestMethod http://127.0.0.1:28081/events -Method Post -ContentType application/json -Body $body
Invoke-RestMethod "http://127.0.0.1:28082/events/$($new.id)/seats"
```

## 4. Trace producers and consumers

Open [Kafka UI](http://127.0.0.1:28090) → ticketflow → Topics → ticketflow.events → Messages. Read from the beginning. Match bookingId across messages. eventId identifies one message, not an entire booking. Inspect Consumers for three separate groups. Each group gets its own copy of the stream and filters by type.

| Event | Producer | Consumer and effect |
|---|---|---|
| ConcertCreated | Catalog | Booking builds numbered seats |
| BookingCreated | Booking | Payment creates PENDING row |
| PaymentSucceeded | Payment | Booking confirms a valid hold or requests refund |
| PaymentFailed | Payment | Booking cancels and releases a valid hold |
| BookingConfirmed | Booking | Notification stores ticket text |
| BookingCancelled | Booking | Notification records cancellation |
| BookingExpired | Booking | Payment voids pending payment and Notification records expiry |
| RefundRequested | Booking | Payment compensates a late charge |
| PaymentRefunded | Payment | Notification records refund |

Code tour. Start in shared/src/main/java/dev/ticketflow. Event.java defines the JSON contract. Messaging.java serializes outbox messages and records consumer IDs. messaging/OutboxProducer.java publishes them. config/KafkaConfig.java defines topics and retries. Search for messaging.enqueue in each service package and @KafkaListener in each messaging package. Each consumer delegates to a transactional service method. Trace a reservation from BookingController.reserve to BookingService.reserve to BookingRepository.claim. The outbox producer runs after the reservation commits.

## 5. See replication and partitioning

Open [pgAdmin](http://127.0.0.1:25050). Sign in with admin@ticketflow.dev and localdemo. Expand TicketFlow and select either server. The database user is postgres and password localdemo. If registering manually, use primary or replica on port 5432, maintenance database ticketflow.

Right-click Databases → ticketflow → Query Tool. Open inspect.sql and run highlighted statements separately. On the primary look for streaming and async. On the standby check pg_is_in_recovery() is true and transaction_read_only is on. Compare the same booking UUID on each server. Zero lag at one instant does not guarantee synchronous replication.

Expand Schemas → booking → Tables → history → Partitions, or query tableoid. Four hash children share one primary. A booking's changes stay together. Run demo.ps1 several times to populate more buckets. Replace the sample UUID in EXPLAIN with a real one. PostgreSQL should prune three partitions. Partitioning divides rows while replication copies the whole cluster, including all four partitions.

Read [DEFENSE.md](DEFENSE.md) for failure drills, trade-offs and the lecture mapping.
