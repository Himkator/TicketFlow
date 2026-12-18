# TicketFlow React demo

Start Docker Compose and the four Spring applications as described in the project README. Use either IntelliJ or start.ps1. When all services are ready, open a PowerShell terminal in this frontend folder. Use Node 20 and npm.

```powershell
npm ci
npm run dev
```

Open http://127.0.0.1:5173. Leave this terminal open during the demo. Ctrl+C stops this frontend. If the port is occupied, check the existing page before launching a second copy. For a production bundle check run npm run build and then npm run preview after stopping the dev server. The Vite server provides both the API proxy and the read-only event feed. Opening dist/index.html directly will not provide these functions.

## A short defense demo

1. Choose an upcoming concert or create one with a start time in the future and 60 seats. Wait for Booking to consume ConcertCreated.
2. Enter a fictional customer name and choose an available seat. Click Reserve seat. The browser generates a UUID for the Idempotency-Key header.
3. Wait until the payment buttons appear. Approve the simulated payment. Check the ticket and open each message under Booking events. Read the sequence from the bottom up. Compare bookingId with eventId.
4. Book another seat and decline the payment. Show that the booking becomes CANCELLED and the seat becomes available. Use My bookings to look up both outcomes by customer name.
5. Open Event log for the latest 500 records. Compare their offsets with Kafka UI on port 28090. Optional demonstration: leave a reservation unpaid and check for BookingExpired after five minutes.

## How it works

React polls the catalog, inventory and workflow endpoints through Vite. The four HTTP proxies map catalog, booking, payment and notification to 28081 through 28084. The Vite Node process uses KafkaJS on 29092 and its own observer group. It reads ticketflow.events from the beginning of the retained log and holds the newest 500 messages in memory. Reconnecting may replay records. The observer does not commit offsets or change the three application groups. The JSON view adds the Kafka offset to the stored event fields. The green indicator means the observer joined its consumer group, not that all Spring services are healthy.

This is a loopback-only class demonstration. Customer lookup has no authentication, payments are simulated, and the event viewer exposes local demo records. Use fictional names only. The seat map lays out the existing numbered inventory ten per row with 60 seats per page. It does not model a venue floor plan.
