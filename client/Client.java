import java.io.*;
import java.net.*;
import java.util.*;

public class Client {
    private static final List<Integer> NODES = List.of(9090, 9091, 9092);
    private static final int REPLICATION_FACTOR = 2;

    public static void main(String[] args) {
        ConsistentHash router = new ConsistentHash(NODES, 10);
        Scanner sc = new Scanner(System.in);

        System.out.println("Distributed KV Client ready (cluster: " + NODES + ", RF=" + REPLICATION_FACTOR + ")");
        System.out.println("Commands: put <key> <value> | get <key> | del <key> | exit");

        while (true) {
            System.out.print("> ");
            String line = sc.nextLine().trim();
            if (line.equalsIgnoreCase("exit")) break;
            if (line.isEmpty()) continue;

            String[] parts = line.split("\\s+", 3);
            String cmd = parts[0].toLowerCase();
            if (parts.length < 2) {
                System.out.println("Usage: put <k> <v> | get <k> | del <k>");
                continue;
            }
            String key = parts[1];
            List<Integer> targets = router.getNodesForKey(key, REPLICATION_FACTOR);
            System.out.println("[Router] key='" + key + "' -> nodes " + targets);

            switch (cmd) {
                case "put" -> {
                    if (parts.length < 3) { System.out.println("Missing value"); continue; }
                    String id = UUID.randomUUID().toString().substring(0, 8);
                    Wire.Request req = new Wire.Request(id, "put", new Class<?>[]{String.class, String.class}, new Object[]{key, parts[2]});
                    replicateWrite(targets, req);
                }
                case "del" -> {
                    String id = UUID.randomUUID().toString().substring(0, 8);
                    Wire.Request req = new Wire.Request(id, "delete", new Class<?>[]{String.class}, new Object[]{key});
                    replicateWrite(targets, req);
                }
                case "get" -> {
                    String id = UUID.randomUUID().toString().substring(0, 8);
                    Wire.Request req = new Wire.Request(id, "get", new Class<?>[]{String.class}, new Object[]{key});
                    readWithFailover(targets, req);
                }
                default -> System.out.println("Unknown command");
            }
        }
    }

    private static void replicateWrite(List<Integer> targets, Wire.Request req) {
        int acks = 0;
        for (int port : targets) {
            try {
                Wire.Response resp = sendRpc(port, req);
                System.out.println("  [Node " + port + "] OK (prev=" + resp.result() + ")");
                acks++;
            } catch (Exception e) {
                System.out.println("  [Node " + port + "] DOWN (" + e.getMessage() + ")");
            }
        }
        if (acks == 0) System.out.println("ERROR: All replicas for this key are down!");
    }

    private static void readWithFailover(List<Integer> targets, Wire.Request req) {
        for (int port : targets) {
            try {
                Wire.Response resp = sendRpc(port, req);
                System.out.println("  [Node " + port + "] val = " + resp.result());
                return;
            } catch (Exception e) {
                System.out.println("  [Node " + port + "] unreachable, failing over...");
            }
        }
        System.out.println("ERROR: All replicas for this key are down!");
    }

    private static Wire.Response sendRpc(int port, Wire.Request req) throws Exception {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 1000);
            socket.setSoTimeout(3000);
            DataOutputStream out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
            DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            Wire.send(out, req);
            Wire.Response resp = (Wire.Response) Wire.receive(in);
            if (resp.error() != null) throw new RuntimeException(resp.error());
            return resp;
        }
    }
}