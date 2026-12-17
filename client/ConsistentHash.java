import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

public class ConsistentHash {
    private final TreeMap<Integer, Integer> ring = new TreeMap<>();
    private final int virtualNodes;

    public ConsistentHash(List<Integer> ports, int virtualNodes) {
        this.virtualNodes = virtualNodes;
        for (int port : ports) {
            for (int v = 0; v < virtualNodes; v++) {
                ring.put(hash(port + "#" + v), port);
            }
        }
    }

    // Returns [primaryPort, replicaPort] for a given key
    public List<Integer> getNodesForKey(String key, int replicationFactor) {
        int h = hash(key);
        List<Integer> result = new ArrayList<>();
        SortedMap<Integer, Integer> tail = ring.tailMap(h);

        Iterator<Integer> it = tail.values().iterator();
        while (result.size() < replicationFactor && it.hasNext()) {
            int port = it.next();
            if (!result.contains(port)) result.add(port);
        }
        // Wrap around the circle if needed
        for (int port : ring.values()) {
            if (result.size() >= replicationFactor) break;
            if (!result.contains(port)) result.add(port);
        }
        return result;
    }

    private static int hash(String s) {
        try {
            byte[] digest = MessageDigest.getInstance("MD5").digest(s.getBytes(StandardCharsets.UTF_8));
            return ((digest[0] & 0x7F) << 24) | ((digest[1] & 0xFF) << 16) | ((digest[2] & 0xFF) << 8) | (digest[3] & 0xFF);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}