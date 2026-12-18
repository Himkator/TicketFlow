import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.*;

public class Race {
    public static void main(String[] args) throws Exception {
        int n = args.length == 0 ? 100 : Integer.parseInt(args[0]);
        int seat = args.length < 2 ? 42 : Integer.parseInt(args[1]);
        var start = new CountDownLatch(1);
        var codes = new ConcurrentHashMap<Integer,Integer>();
        var latencies = new ConcurrentLinkedQueue<Long>();
        try (var client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
             var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var tasks = IntStream.range(0,n).mapToObj(i -> pool.submit(() -> {
                var id = UUID.randomUUID();
                var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:28082/bookings"))
                    .timeout(java.time.Duration.ofSeconds(45))
                    .header("Content-Type","application/json").header("Idempotency-Key",id.toString())
                    .POST(HttpRequest.BodyPublishers.ofString("""
                        {"concert":2,"customer":"race-%d","seat":%d}
                        """.formatted(i,seat))).build();
                start.await();
                long t = System.nanoTime();
                int status = client.send(request,HttpResponse.BodyHandlers.discarding()).statusCode();
                latencies.add((System.nanoTime()-t)/1_000_000);
                codes.merge(status,1,Integer::sum);
                if (status==200) System.out.println("Winner: "+id);
                return status;
            })).toList();
            long t = System.nanoTime();
            start.countDown();
            for (var task : tasks) task.get();
            System.out.printf("%s, %.1f requests/sec, p95 %d ms%n",codes,n*1e9/(System.nanoTime()-t),
                    latencies.stream().sorted().toList().get((int)Math.ceil(n*.95)-1));
            if (codes.getOrDefault(200,0)!=1 || codes.getOrDefault(409,0)!=n-1)
                throw new AssertionError("Expected one winner. Use an available seat.");
        }
    }
}
