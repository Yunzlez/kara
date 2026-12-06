package be.zlz.kara.bin.characterization;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Records HTTP exchanges (and arbitrary notes / database dumps) as human readable text,
 * normalising everything that legitimately varies between runs (ports, UUIDs, timestamps).
 */
public class Transcript {

    private static final ObjectMapper PRETTY = new ObjectMapper()
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .enable(SerializationFeature.INDENT_OUTPUT);

    private static final Pattern UUID = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    private static final Pattern TS_ISO = Pattern.compile("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?(Z|[+-]\\d{2}:?\\d{2})?");
    private static final Pattern TS_SQL = Pattern.compile("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}(\\.\\d+)?");
    private static final Pattern DATE_ONLY = Pattern.compile("(?<![\\d-])\\d{4}-\\d{2}-\\d{2}(?![\\d-])");
    private static final Set<String> DROPPED_HEADERS = Set.of("date", "connection", "keep-alive", "last-modified", "etag");

    private final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final StringBuilder out = new StringBuilder();
    private final String baseUrl;
    private final int port;

    public Transcript(int port) {
        this.port = port;
        this.baseUrl = "http://localhost:" + port;
    }

    public static class Resp {
        public final int status;
        public final Map<String, List<String>> headers;
        public final String body;

        Resp(int status, Map<String, List<String>> headers, String body) {
            this.status = status;
            this.headers = headers;
            this.body = body;
        }

        public String header(String name) {
            List<String> v = headers.get(name.toLowerCase());
            return v == null || v.isEmpty() ? null : v.get(0);
        }
    }

    public Resp call(String label, String method, String path) {
        return call(label, method, path, Map.of(), null, false);
    }

    public Resp call(String label, String method, String path, Map<String, String> headers, String body) {
        return call(label, method, path, headers, body, false);
    }

    /**
     * @param opaqueBody when true the body is summarised as length + sha256 (for static assets / binary)
     */
    public Resp call(String label, String method, String path, Map<String, String> headers, String body, boolean opaqueBody) {
        Resp resp = send(method, path, headers, body == null ? null : body.getBytes(StandardCharsets.UTF_8));
        record(label, method, path, headers, body, resp, opaqueBody);
        return resp;
    }

    public Resp callBytes(String label, String method, String path, Map<String, String> headers, byte[] body) {
        Resp resp = send(method, path, headers, body);
        record(label, method, path, headers, "<" + body.length + " raw bytes>", resp, false);
        return resp;
    }

    /** A call whose result is needed but should not be part of the golden output. */
    public Resp quiet(String method, String path, Map<String, String> headers, String body) {
        return send(method, path, headers, body == null ? null : body.getBytes(StandardCharsets.UTF_8));
    }

    private Resp send(String method, String path, Map<String, String> headers, byte[] body) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(30))
                    .header("User-Agent", "kara-characterization");
            headers.forEach(b::header);
            HttpRequest.BodyPublisher pub = body == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofByteArray(body);
            b.method(method, pub);
            HttpResponse<byte[]> r = client.send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
            Map<String, List<String>> hs = new TreeMap<>();
            r.headers().map().forEach((k, v) -> hs.put(k.toLowerCase(), new ArrayList<>(v)));
            return new Resp(r.statusCode(), hs, new String(r.body(), StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("HTTP call failed: " + method + " " + path, e);
        }
    }

    private void record(String label, String method, String path, Map<String, String> reqHeaders, String reqBody,
                        Resp resp, boolean opaqueBody) {
        out.append("### ").append(label).append('\n');
        out.append("> ").append(method).append(' ').append(path).append('\n');
        new TreeMap<>(reqHeaders).forEach((k, v) -> out.append("> ").append(k.toLowerCase()).append(": ").append(v).append('\n'));
        if (reqBody != null) {
            out.append("> body: ").append(reqBody.replace("\n", "\\n")).append('\n');
        }
        out.append("< ").append(resp.status).append('\n');
        resp.headers.forEach((k, vs) -> {
            if (!DROPPED_HEADERS.contains(k)) {
                // Allow (HashSet) and the Accept sent with a 406 (handler registration order, differs per JVM) are unordered lists
                vs.forEach(v -> out.append("< ").append(k).append(": ")
                        .append(k.equals("allow") || k.equals("accept") ? sortedList(v) : v).append('\n'));
            }
        });
        out.append("<\n");
        out.append(opaqueBody ? opaque(resp.body) : canonicalBody(resp)).append("\n\n");
    }

    private static String sortedList(String commaSeparated) {
        String[] parts = commaSeparated.split(",\\s*");
        Arrays.sort(parts);
        return String.join(", ", parts);
    }

    private String opaque(String body) {
        try {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder sb = new StringBuilder();
            for (byte d : digest) sb.append(String.format("%02x", d));
            return "<opaque body: " + bytes.length + " bytes, sha256=" + sb + ">";
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String canonicalBody(Resp resp) {
        String body = resp.body;
        String trimmed = body.trim();
        String ct = resp.header("content-type");
        if (ct != null && ct.contains("json") && (trimmed.startsWith("{") || trimmed.startsWith("["))) {
            try {
                JsonNode tree = sortMapKeys(PRETTY.readTree(trimmed), false);
                sortRequestArrays(tree);
                return PRETTY.writeValueAsString(tree);
            } catch (Exception ignored) {
                // fall through to raw
            }
        }
        return body.replace("\r\n", "\n");
    }

    /**
     * request_time only has second precision in MySQL, so requests created within the same second come back in an
     * unspecified order. Sort them to keep the transcript stable.
     */
    private static final Set<String> UNORDERED_MAPS = Set.of("headers", "queryParams", "cookies", "counts", "config");

    /** Header / param maps come out of a HashMap, so their key order is not part of the contract. */
    private JsonNode sortMapKeys(JsonNode node, boolean inMap) {
        if (node.isObject()) {
            ObjectNode out = ((ObjectNode) node).objectNode();
            List<String> names = new ArrayList<>();
            node.fieldNames().forEachRemaining(names::add);
            if (inMap) {
                Collections.sort(names);
            }
            for (String name : names) {
                out.set(name, sortMapKeys(node.get(name), UNORDERED_MAPS.contains(name)));
            }
            return out;
        }
        if (node.isArray()) {
            ArrayNode out = ((ArrayNode) node).arrayNode();
            node.forEach(n -> out.add(sortMapKeys(n, false)));
            return out;
        }
        return node;
    }

    private void sortRequestArrays(JsonNode node) {
        if (node.isArray()) {
            ArrayNode arr = (ArrayNode) node;
            boolean requests = arr.size() > 1;
            for (JsonNode n : arr) {
                requests &= n.isObject() && n.has("requestTime");
            }
            if (requests) {
                List<JsonNode> items = new ArrayList<>();
                arr.forEach(items::add);
                items.sort(Comparator.comparing(n -> n.toString().replaceAll(TS_ISO.pattern(), "")));
                arr.removeAll();
                items.forEach(arr::add);
            }
            arr.forEach(this::sortRequestArrays);
        } else if (node.isObject()) {
            node.fields().forEachRemaining(e -> sortRequestArrays(e.getValue()));
        }
    }

    public void note(String text) {
        out.append("### note\n").append(text).append("\n\n");
    }

    public void section(String title, String text) {
        out.append("### ").append(title).append('\n').append(text).append("\n\n");
    }

    /** Final text with all run-specific values replaced by stable placeholders. */
    public String text() {
        String s = out.toString();
        s = s.replace("localhost:" + port, "localhost:<PORT>").replace("127.0.0.1:" + port, "127.0.0.1:<PORT>");
        s = TS_ISO.matcher(s).replaceAll("<TIMESTAMP>");
        s = TS_SQL.matcher(s).replaceAll("<TIMESTAMP>");
        s = DATE_ONLY.matcher(s).replaceAll("<DATE>");
        // stack traces differ between library / JDK versions: keep the exception line, elide the frames
        s = Pattern.compile("(<div class=\"content stacktrace\">\\s*<p>)(.*?)(<br />.*?)?(</p>)", Pattern.DOTALL)
                .matcher(s).replaceAll(m -> Matcher.quoteReplacement(
                        m.group(1) + m.group(2) + (m.group(3) != null ? "<br />&lt;stack frames elided&gt;" : "") + m.group(4)));
        // long runs of one character (size / limit tests) would bloat the golden files; keep the count
        Matcher runs = Pattern.compile("(.)\\1{99,}", Pattern.DOTALL).matcher(s);
        StringBuilder compact = new StringBuilder();
        while (runs.find()) {
            int len = runs.group().length();
            runs.appendReplacement(compact, Matcher.quoteReplacement("<" + len + " x '" + runs.group(1) + "'>"));
        }
        runs.appendTail(compact);
        s = compact.toString();
        Map<String, String> uuids = new LinkedHashMap<>();
        Matcher m = UUID.matcher(s);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String id = uuids.computeIfAbsent(m.group(), k -> "<UUID-" + (uuids.size() + 1) + ">");
            m.appendReplacement(sb, Matcher.quoteReplacement(id));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
