import com.wwaypoints.bundleprototype.CompactPayloads;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Properties;
import java.util.TreeMap;

/** Runs without Minecraft; verifies the real Java decoder against the packaged graph. */
public final class DecoderRegression {
    public static void main(String[] args) throws Exception {
        Properties properties = new Properties();
        try (var input = CompactPayloads.class.getResourceAsStream("/META-INF/wwaypoints-bundle.properties")) {
            properties.load(input);
        }
        var payloads = new TreeMap<String, String>();
        for (String key : properties.stringPropertyNames()) {
            if (key.endsWith(".path")) {
                payloads.put(properties.getProperty(key),
                        properties.getProperty(key.substring(0, key.length() - 5) + ".sha256"));
            }
        }
        var first = payloads.firstEntry();
        Path cached = CompactPayloads.restore(first.getKey(), first.getValue());
        require("false".equals(System.getProperty("wwaypoints.compact.cacheHit")), "Expected cold cache");
        CompactPayloads.restore(first.getKey(), first.getValue());
        require("true".equals(System.getProperty("wwaypoints.compact.cacheHit")), "Cache was not reused");
        Files.write(cached, new byte[] {1, 2, 3});
        CompactPayloads.restore(first.getKey(), first.getValue());
        require(first.getValue().equals(hash(cached)), "Corrupt cache was not repaired");
        require("false".equals(System.getProperty("wwaypoints.compact.cacheHit")), "Corrupt cache was reused");
        boolean wrongHashRejected = false;
        try { CompactPayloads.restore(first.getKey(), "0".repeat(64)); }
        catch (IOException error) { wrongHashRejected = error.getMessage().contains("checksum mismatch"); }
        require(wrongHashRejected, "Wrong checksum was accepted");
        boolean unknownRejected = false;
        try { CompactPayloads.restore("unsupported.jar", "1".repeat(64)); }
        catch (IOException error) { unknownRejected = error.getMessage().contains("Unknown compact payload"); }
        require(unknownRejected, "Unknown payload was accepted");

        var restored = new StringBuilder();
        for (var payload : payloads.entrySet()) {
            Path path = CompactPayloads.restore(payload.getKey(), payload.getValue());
            require(payload.getValue().equals(hash(path)), "Reconstructed payload hash mismatch");
            restored.append(payload.getKey()).append('\t').append(payload.getValue())
                    .append('\t').append(path).append('\n');
        }
        Files.writeString(Path.of(args[0]), restored);
        System.out.println("Decoder cache/failure checks passed; verified " + payloads.size() + " payloads");
    }

    private static String hash(Path file) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
