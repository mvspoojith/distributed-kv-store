import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.util.concurrent.*;

public class Server {
    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 9090;
        new File("data").mkdirs();
        String walFile = "data/wal-" + port + ".log";

        WalStore store = new WalStore(walFile);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        ConcurrentHashMap<String, Wire.Response> seenRequests = new ConcurrentHashMap<>();

        try (ServerSocket ss = new ServerSocket(port, 50)) {
            System.out.println("[Server] Listening on 0.0.0.0:" + port + " (WAL: " + walFile + ")");
            while (true) {
                Socket client = ss.accept();
                pool.submit(() -> handleClient(client, store, seenRequests));
            }
        }
    }

    private static void handleClient(
            Socket socket,
            WalStore store,
            ConcurrentHashMap<String, Wire.Response> seenRequests
    ) {
        try (socket;
             DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
             DataOutputStream out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()))) {

            while (true) {
                Wire.Request req = (Wire.Request) Wire.receive(in);

                Wire.Response cached = seenRequests.get(req.id());
                if (cached != null) {
                    System.out.println("[Server] Duplicate requestId " + req.id() + " -> returning cached response");
                    Wire.send(out, cached);
                    continue;
                }

                Wire.Response resp;
                try {
                    Method m = store.getClass().getMethod(req.method(), req.paramTypes());
                    Object res = m.invoke(store, req.args());
                    resp = new Wire.Response(req.id(), res, null);
                    seenRequests.put(req.id(), resp);
                } catch (InvocationTargetException e) {
                    resp = new Wire.Response(req.id(), null, e.getCause().getMessage());
                } catch (Exception e) {
                    resp = new Wire.Response(req.id(), null, e.getMessage());
                }
                Wire.send(out, resp);
            }
        } catch (EOFException ignored) {
        } catch (Exception e) {
            System.err.println("[Server] Client error: " + e.getMessage());
        }
    }
}