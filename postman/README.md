# Run the TicketFlow collections

Use Postman Desktop → Import and select both JSON files in this folder. They use Postman collection v2.1. No API keys, external services or environment file are required. The default variables catalog, booking, payment and notification point at 127.0.0.1 on ports 28081 through 28084. If using Postman Web, choose the Desktop Agent. Avoid selecting an environment that overrides those names.

1. Start the infrastructure and Java services as described in the root README.
2. Open **TicketFlow - Booking lifecycle**, choose **Run collection** and run all requests in order with one iteration. Use the Collection Runner, not a parallel performance run.
3. The first requests check database connectivity. Create fresh concert sets a future date, generates three UUIDs and saves the returned concertId. Wait for ConcertCreated checks the three generated seats.
4. Seat 1 is reserved twice using the same key. Check that both responses contain the same bookingId as their id. A successful simulated payment confirms it. Seat 2 is declined and released. Open Kafka UI and match bookingId across events.
5. Run **TicketFlow - Conflicts and validation** independently. The 400, 404 and 409 responses are expected and checked. The final payment failure frees the seat. Both suites leave persistent demonstration data in TicketFlow.

When stepping through requests by hand, start at Create fresh concert, send the requests in order and repeat wait requests if data has not arrived. A hold expires in five minutes. Restart from Create fresh concert if you take longer. In the runner, requests that check asynchronous state repeat up to 40 times at 750 ms intervals. A status mismatch stops the sequence. If a wait times out, check the Kafka consumer groups, the corresponding service log and its outbox before retrying.

To run with a separately installed Newman CLI from the project root:

```powershell
newman run postman/Booking.postman_collection.json
newman run postman/Conflicts.postman_collection.json
```
