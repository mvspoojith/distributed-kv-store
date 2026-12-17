import java.io.*;

public final class Wire {
    public record Request(String id, String method, Class<?>[] paramTypes, Object[] args) implements Serializable {}
    public record Response(String id, Object result, String error) implements Serializable {}

    public static void send(DataOutputStream out, Object obj) throws IOException {
        byte[] bytes;
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(obj);
            bytes = baos.toByteArray();
        }
        synchronized (out) {
            out.writeInt(bytes.length);
            out.write(bytes);
            out.flush();
        }
    }

    public static Object receive(DataInputStream in) throws IOException, ClassNotFoundException {
        int len = in.readInt();
        byte[] bytes = new byte[len];
        in.readFully(bytes);
        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
             ObjectInputStream ois = new ObjectInputStream(bais)) {
            return ois.readObject();
        }
    }
}