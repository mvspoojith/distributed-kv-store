import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;

public class WalStore implements KVService {
    private final ConcurrentHashMap<String, String> map = new ConcurrentHashMap<>();
    private final Path walPath;
    private final BufferedWriter writer;

    public WalStore(String logFile) throws IOException {
        this.walPath = Paths.get(logFile);
        recover(); // Replay existing WAL on startup
        this.writer = Files.newBufferedWriter(
                walPath,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND
        );
    }

    private void recover() throws IOException {
        if (!Files.exists(walPath)) return;
        int replayed = 0;
        for (String line : Files.readAllLines(walPath, StandardCharsets.UTF_8)) {
            if (line.isBlank()) continue;
            String[] parts = line.split(" ");
            if (parts[0].equals("PUT") && parts.length == 3) {
                map.put(decode(parts[1]), decode(parts[2]));
                replayed++;
            } else if (parts[0].equals("DEL") && parts.length == 2) {
                map.remove(decode(parts[1]));
                replayed++;
            }
        }
        System.out.println("[WAL] Recovered " + replayed + " log entries. Keys in RAM: " + map.size());
    }

    @Override
    public synchronized String put(String key, String value) {
        appendLine("PUT " + encode(key) + " " + encode(value));
        return map.put(key, value);
    }

    @Override
    public String get(String key) {
        return map.get(key);
    }

    @Override
    public synchronized boolean delete(String key) {
        appendLine("DEL " + encode(key));
        return map.remove(key) != null;
    }

    private void appendLine(String line) {
        try {
            writer.write(line);
            writer.newLine();
            writer.flush(); // Flush to OS buffer before updating RAM
        } catch (IOException e) {
            throw new UncheckedIOException("WAL write failed", e);
        }
    }

    private static String encode(String s) {
        return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    private static String decode(String s) {
        return new String(Base64.getDecoder().decode(s), StandardCharsets.UTF_8);
    }
}