import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;

public class SmartHomeServer {
    private static final String CHANNEL = env("THINGSPEAK_CHANNEL_ID");
    private static final String WRITE_KEY = env("THINGSPEAK_WRITE_KEY");
    private static final String READ_KEY = env("THINGSPEAK_READ_KEY");
    private static final String TOKEN = env("INGEST_TOKEN");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final String[] LABELS = {"temperature", "humidity", "day", "door", "garage", "smoke", "fan", "passwordAttempt"};
    private static final String[] latest = new String[8];
    private static long revision = 0, uploadedRevision = 0;
    private static Instant lastSeenAt = null;
    private static volatile String lastUploadError = "";

    public static void main(String[] args) throws Exception {
        if (!CHANNEL.matches("[0-9]+") || WRITE_KEY.isBlank() || READ_KEY.isBlank() || TOKEN.length() < 12)
            throw new IllegalArgumentException("Set numeric THINGSPEAK_CHANNEL_ID, THINGSPEAK_WRITE_KEY, THINGSPEAK_READ_KEY, and INGEST_TOKEN (12+ chars). See README.md.");

        String bind = System.getenv().getOrDefault("DASHBOARD_BIND", "127.0.0.1");
        HttpServer server = HttpServer.create(new InetSocketAddress(bind, 8080), 0);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.createContext("/", exchange -> {
            if (!"GET".equals(exchange.getRequestMethod())) { send(exchange, 405, "text/plain", "Method not allowed"); return; }
            if (!"/".equals(exchange.getRequestURI().getPath())) { send(exchange, 404, "text/plain", "Not found"); return; }
            byte[] data = Files.readAllBytes(Path.of("web", "index.html"));
            send(exchange, 200, "text/html; charset=utf-8", data);
        });
        server.createContext("/api/ingest", SmartHomeServer::ingest);
        server.createContext("/api/live", SmartHomeServer::live);
        server.createContext("/api/dashboard", SmartHomeServer::dashboard);

        Executors.newSingleThreadScheduledExecutor().scheduleWithFixedDelay(SmartHomeServer::upload, 20, 20, java.util.concurrent.TimeUnit.SECONDS);
        server.start();
        System.out.println("Smart home dashboard: http://" + bind + ":8080");
    }

    private static String env(String key) { return System.getenv().getOrDefault(key, "").trim(); }

    private static void ingest(HttpExchange x) throws IOException {
        if (!"POST".equals(x.getRequestMethod())) { send(x, 405, "text/plain", "Method not allowed"); return; }
        // Only a local companion process may submit sensor data.
        if (!x.getRemoteAddress().getAddress().isLoopbackAddress() || !TOKEN.equals(x.getRequestHeaders().getFirst("X-Ingest-Token"))) {
            send(x, 403, "text/plain", "Forbidden"); return;
        }
        byte[] body = x.getRequestBody().readNBytes(4097);
        if (body.length > 4096) { send(x, 413, "text/plain", "Record too large"); return; }
        int count = parseLine(new String(body, StandardCharsets.UTF_8));
        send(x, count > 0 ? 202 : 422, "application/json", "{\"acceptedFields\":" + count + "}");
    }

    private static synchronized int parseLine(String line) {
        int count = 0;
        for (String part : line.split("[,;\\r\\n]+")) {
            String[] pair = part.trim().split("\\s*[:=]\\s*", 2);
            if (pair.length != 2) continue;
            String key = pair[0].trim().toUpperCase(Locale.ROOT).replaceAll("[ _-]", "");
            String value = pair[1].trim().toUpperCase(Locale.ROOT);
            int field = switch (key) {
                case "TEMP", "TEMPERATURE" -> 0;
                case "HUM", "HUMIDITY" -> 1;
                case "LIGHT", "LIGHTLEVEL", "DAYNIGHT", "DAY", "NIGHT" -> 2;
                case "DOOR", "MAINDOOR" -> 3;
                case "GARAGE", "GARAGEDOOR" -> 4;
                case "SMOKE", "SMOKESTATUS", "SMOKEDETECTOR" -> 5;
                case "FAN", "FANSPEED" -> 6;
                case "PASS", "PASSWORDRESULT", "PASSWORDATTEMPT" -> 7;
                default -> -1;
            };
            if (field < 0) continue;
            String normalized = normalize(field, value);
            if (normalized == null) continue;
            latest[field] = normalized;
            // A fresh reading is new telemetry even when its value is unchanged.
            // Keep the ThingSpeak timestamp current while the STM32 is active.
            revision++;
            lastSeenAt = Instant.now();
            count++;
        }
        return count;
    }

    private static void live(HttpExchange x) throws IOException {
        if (!"GET".equals(x.getRequestMethod())) { send(x, 405, "text/plain", "Method not allowed"); return; }
        StringBuilder json = new StringBuilder();
        synchronized (SmartHomeServer.class) {
            json.append("{\"source\":\"Bluetooth\",\"time\":")
                    .append(lastSeenAt == null ? "null" : quote(lastSeenAt.toString()))
                    .append(",\"latest\":{");
            for (int i = 0; i < 8; i++) {
                if (i > 0) json.append(',');
                json.append(quote(LABELS[i])).append(':').append(numberOrNull(latest[i] == null ? "" : latest[i]));
            }
        }
        json.append("}}");
        x.getResponseHeaders().set("Cache-Control", "no-store");
        send(x, 200, "application/json; charset=utf-8", json.toString());
    }

    private static String normalize(int field, String raw) {
        if (field < 2) {
            String number = raw.replaceAll("(?i)\\s*(°?C|%|PERCENT)\\s*$", "").trim();
            try {
                double d = Double.parseDouble(number);
                if (!Double.isFinite(d) || (field == 0 && (d < -40 || d > 125)) || (field == 1 && (d < 0 || d > 100))) return null;
                return Double.toString(d);
            } catch (NumberFormatException e) { return null; }
        }
        return switch (field) {
            case 2 -> switch (raw) { case "DAY", "1", "LIGHT", "BRIGHT" -> "1"; case "NIGHT", "0", "DARK", "DIM" -> "0"; default -> null; };
            case 3 -> switch (raw) { case "UNLOCKED", "OPEN", "1" -> "1"; case "LOCKED", "CLOSED", "0" -> "0"; default -> null; };
            case 4 -> switch (raw) { case "OPEN", "1" -> "1"; case "CLOSED", "0" -> "0"; default -> null; };
            case 5 -> switch (raw) { case "DETECTED", "ALARM", "SMOKE", "WARNING", "DANGER", "ALERT", "1" -> "1"; case "CLEAR", "SAFE", "NORMAL", "0" -> "0"; default -> null; };
            case 6 -> switch (raw) { case "ON", "LOW", "MEDIUM", "HIGH", "1" -> "1"; case "OFF", "0" -> "0"; default -> {
                try { yield Double.parseDouble(raw) > 0 ? "1" : "0"; }
                catch (NumberFormatException e) { yield null; }
            } };
            case 7 -> switch (raw) { case "NONE", "0" -> "0"; case "ACCEPTED", "SUCCESS", "1" -> "1"; case "REJECTED", "FAILED", "2" -> "2"; default -> null; };
            default -> null;
        };
    }

    private static void upload() {
        String[] snapshot;
        long version;
        synchronized (SmartHomeServer.class) {
            if (revision == uploadedRevision) return;
            snapshot = latest.clone(); version = revision;
        }
        StringBuilder form = new StringBuilder("api_key=").append(enc(WRITE_KEY));
        for (int i = 0; i < 8; i++) if (snapshot[i] != null) form.append("&field").append(i + 1).append('=').append(enc(snapshot[i]));
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.thingspeak.com/update"))
                    .timeout(Duration.ofSeconds(12)).header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form.toString())).build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            String entry = response.body().trim();
            if (response.statusCode() != 200 || !entry.matches("[1-9][0-9]*")) throw new IOException("ThingSpeak rejected update (HTTP " + response.statusCode() + ", response " + entry + ")");
            synchronized (SmartHomeServer.class) { uploadedRevision = version; }
            lastUploadError = "";
            System.out.println("ThingSpeak entry " + entry + " uploaded at " + Instant.now());
        } catch (Exception e) {
            lastUploadError = e.getMessage();
            System.err.println("ThingSpeak upload: " + lastUploadError);
        }
    }

    private static void dashboard(HttpExchange x) throws IOException {
        if (!"GET".equals(x.getRequestMethod())) { send(x, 405, "text/plain", "Method not allowed"); return; }
        try {
            URI url = URI.create("https://api.thingspeak.com/channels/" + CHANNEL + "/feeds.csv?results=60&api_key=" + enc(READ_KEY));
            HttpRequest req = HttpRequest.newBuilder(url).timeout(Duration.ofSeconds(12)).GET().build();
            HttpResponse<String> response = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) throw new IOException("ThingSpeak read failed: HTTP " + response.statusCode());
            StringBuilder json = new StringBuilder("{\"source\":\"ThingSpeak\",\"uploadError\":").append(quote(lastUploadError)).append(",\"history\":[");
            String[] lines = response.body().split("\\r?\\n");
            int rows = 0, smokeSamples = 0, tempCount = 0, humCount = 0;
            double tempSum = 0, humSum = 0;
            String[] mostRecent = null;
            for (int n = 1; n < lines.length; n++) {
                List<String> columns = csvColumns(lines[n]);
                if (columns.size() < 10) continue; // created_at, entry_id, field1..field8
                if (rows++ > 0) json.append(',');
                json.append("{\"time\":").append(quote(columns.get(0)));
                for (int i = 0; i < 8; i++) json.append(',').append(quote(LABELS[i])).append(':').append(numberOrNull(columns.get(i + 2)));
                json.append('}');
                mostRecent = columns.toArray(new String[0]);
                Double t = numeric(columns.get(2)), h = numeric(columns.get(3));
                if (t != null) { tempSum += t; tempCount++; }
                if (h != null) { humSum += h; humCount++; }
                if ("1".equals(columns.get(7))) smokeSamples++;
            }
            json.append("],\"latest\":");
            if (mostRecent == null) json.append("null");
            else {
                json.append("{\"time\":").append(quote(mostRecent[0]));
                for (int i = 0; i < 8; i++) json.append(',').append(quote(LABELS[i])).append(':').append(numberOrNull(mostRecent[i + 2]));
                json.append('}');
            }
            json.append(",\"analysis\":{\"avgTemperature\":").append(tempCount == 0 ? "null" : Double.toString(tempSum / tempCount))
                    .append(",\"avgHumidity\":").append(humCount == 0 ? "null" : Double.toString(humSum / humCount))
                    .append(",\"smokePositiveSamples\":").append(smokeSamples).append(",\"samples\":").append(rows).append("}}");
            x.getResponseHeaders().set("Cache-Control", "no-store");
            send(x, 200, "application/json; charset=utf-8", json.toString());
        } catch (Exception e) {
            String error = "{\"error\":" + quote(e.getMessage()) + "}";
            send(x, 502, "application/json; charset=utf-8", error);
        }
    }

    private static List<String> csvColumns(String row) {
        List<String> result = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < row.length(); i++) {
            char c = row.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < row.length() && row.charAt(i + 1) == '"') { value.append('"'); i++; }
                else quoted = !quoted;
            } else if (c == ',' && !quoted) { result.add(value.toString().trim()); value.setLength(0); }
            else value.append(c);
        }
        result.add(value.toString().trim());
        return result;
    }

    private static Double numeric(String s) {
        try { double v = Double.parseDouble(s); return Double.isFinite(v) ? v : null; }
        catch (Exception e) { return null; }
    }
    private static String numberOrNull(String s) { Double n = numeric(s); return n == null ? "null" : n.toString(); }
    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }
    private static String quote(String s) {
        if (s == null) return "null";
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c == '\n') b.append("\\n");
            else if (c == '\r') b.append("\\r");
            else if (c < 32) b.append(' ');
            else b.append(c);
        }
        return b.append('"').toString();
    }
    private static void send(HttpExchange x, int status, String mime, String body) throws IOException { send(x, status, mime, body.getBytes(StandardCharsets.UTF_8)); }
    private static void send(HttpExchange x, int status, String mime, byte[] data) throws IOException {
        x.getResponseHeaders().set("Content-Type", mime);
        x.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        x.sendResponseHeaders(status, data.length);
        try (var out = x.getResponseBody()) { out.write(data); }
    }
}
