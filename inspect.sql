-- Run on primary in the ticketflow database.
SELECT application_name,state,sync_state,sent_lsn,replay_lsn,
       pg_wal_lsn_diff(sent_lsn,replay_lsn) AS bytes_behind FROM pg_stat_replication;

-- Run on both servers. Replica returns true, read only = on.
SELECT pg_is_in_recovery(), current_setting('transaction_read_only'), pg_last_wal_replay_lsn();
SELECT * FROM booking.bookings ORDER BY created_at DESC LIMIT 10;
SELECT * FROM payment.payments;
SELECT * FROM notification.notifications ORDER BY created_at DESC LIMIT 10;

-- See the real physical child tables and their row counts, including empty ones.
SELECT inhrelid::regclass AS partition, count(h.booking_id)
FROM pg_inherits LEFT JOIN booking.history h ON h.tableoid=inhrelid
WHERE inhparent='booking.history'::regclass GROUP BY 1 ORDER BY 1;
SELECT tableoid::regclass AS partition,* FROM booking.history ORDER BY changed_at DESC LIMIT 30;
-- Replace the UUID with the winner from the race. Look for a single history child.
EXPLAIN (ANALYZE, BUFFERS) SELECT * FROM booking.history
WHERE booking_id='00000000-0000-0000-0000-000000000000';
SELECT concert,seat,count(*) FROM booking.bookings
WHERE status IN ('CONFIRMED','PENDING') GROUP BY concert,seat HAVING count(*)>1;
SELECT concert,count(*) AS sold,sum(amount) AS revenue_kzt
FROM booking.bookings WHERE status='CONFIRMED' GROUP BY concert;
SELECT id,message::jsonb->>'type' AS event,sent_at FROM booking.outbox ORDER BY id DESC LIMIT 15;
SELECT * FROM payment.inbox ORDER BY received_at DESC LIMIT 15;
