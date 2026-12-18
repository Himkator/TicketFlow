CREATE ROLE streamer WITH REPLICATION LOGIN PASSWORD 'streamdemo';
CREATE ROLE catalog LOGIN PASSWORD 'localdemo';
CREATE SCHEMA AUTHORIZATION catalog;
SET ROLE catalog;
CREATE TABLE inbox (event_id uuid PRIMARY KEY, received_at timestamptz DEFAULT now());
CREATE TABLE outbox (id bigserial PRIMARY KEY, message text NOT NULL, sent_at timestamptz);
CREATE INDEX pending_messages ON outbox(id) WHERE sent_at IS NULL;
RESET ROLE;
CREATE ROLE booking LOGIN PASSWORD 'localdemo';
CREATE SCHEMA AUTHORIZATION booking;
SET ROLE booking;
CREATE TABLE inbox (event_id uuid PRIMARY KEY, received_at timestamptz DEFAULT now());
CREATE TABLE outbox (id bigserial PRIMARY KEY, message text NOT NULL, sent_at timestamptz);
CREATE INDEX pending_messages ON outbox(id) WHERE sent_at IS NULL;
RESET ROLE;
CREATE ROLE payment LOGIN PASSWORD 'localdemo';
CREATE SCHEMA AUTHORIZATION payment;
SET ROLE payment;
CREATE TABLE inbox (event_id uuid PRIMARY KEY, received_at timestamptz DEFAULT now());
CREATE TABLE outbox (id bigserial PRIMARY KEY, message text NOT NULL, sent_at timestamptz);
CREATE INDEX pending_messages ON outbox(id) WHERE sent_at IS NULL;
RESET ROLE;
CREATE ROLE notification LOGIN PASSWORD 'localdemo';
CREATE SCHEMA AUTHORIZATION notification;
SET ROLE notification;
CREATE TABLE inbox (event_id uuid PRIMARY KEY, received_at timestamptz DEFAULT now());
CREATE TABLE outbox (id bigserial PRIMARY KEY, message text NOT NULL, sent_at timestamptz);
CREATE INDEX pending_messages ON outbox(id) WHERE sent_at IS NULL;
RESET ROLE;
SET ROLE catalog;
CREATE TABLE concerts(id bigserial PRIMARY KEY, title text NOT NULL, venue text NOT NULL,
 starts_at timestamptz NOT NULL, price int CHECK(price>0) NOT NULL, capacity int CHECK(capacity BETWEEN 1 AND 10000) NOT NULL);
CREATE INDEX upcoming ON concerts(starts_at);
INSERT INTO concerts(title,venue,starts_at,price,capacity) VALUES
 ('Steppe Jazz','Almaty Hall',now()+interval '10 days',15000,500),
 ('Neon Nights','Astana Arena',now()+interval '20 days',18000,800),
 ('Strings at Sunset','Syr Hall',now()+interval '30 days',9000,300),
 ('Indie Weekend','Open Air',now()+interval '40 days',12000,1000);
RESET ROLE;
SET ROLE booking;
CREATE TABLE seats(concert bigint, seat int, price int NOT NULL, starts_at timestamptz NOT NULL,
 holder uuid UNIQUE, PRIMARY KEY(concert,seat));
RESET ROLE;
INSERT INTO booking.seats SELECT id,n,price,starts_at,NULL FROM catalog.concerts CROSS JOIN LATERAL generate_series(1,capacity) n;
SET ROLE booking;
CREATE TABLE bookings(id uuid PRIMARY KEY, concert bigint NOT NULL, seat int NOT NULL,
 customer text NOT NULL, amount int NOT NULL, status text NOT NULL CHECK(status IN ('PENDING','CONFIRMED','CANCELLED','EXPIRED')),
 expires_at timestamptz NOT NULL, created_at timestamptz DEFAULT now(),
 FOREIGN KEY(concert,seat) REFERENCES seats);
CREATE UNIQUE INDEX one_live_booking ON bookings(concert,seat) WHERE status IN ('PENDING','CONFIRMED');
CREATE INDEX expiring ON bookings(expires_at) WHERE status='PENDING';
CREATE INDEX customer_history ON bookings(customer,created_at DESC);
CREATE TABLE history(booking_id uuid, status text, changed_at timestamptz DEFAULT clock_timestamp()) PARTITION BY HASH(booking_id);
CREATE TABLE history_0 PARTITION OF history FOR VALUES WITH (modulus 4,remainder 0);
CREATE TABLE history_1 PARTITION OF history FOR VALUES WITH (modulus 4,remainder 1);
CREATE TABLE history_2 PARTITION OF history FOR VALUES WITH (modulus 4,remainder 2);
CREATE TABLE history_3 PARTITION OF history FOR VALUES WITH (modulus 4,remainder 3);
CREATE INDEX history_lookup ON history(booking_id,changed_at);
RESET ROLE;
SET ROLE payment;
CREATE TABLE payments(id uuid PRIMARY KEY, amount int NOT NULL, status text NOT NULL);
RESET ROLE;
SET ROLE notification;
CREATE TABLE notifications(event_id uuid PRIMARY KEY, booking_id uuid, message text, created_at timestamptz DEFAULT now());
CREATE INDEX by_booking ON notifications(booking_id);
RESET ROLE;
