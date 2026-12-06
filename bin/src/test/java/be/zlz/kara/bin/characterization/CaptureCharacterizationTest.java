package be.zlz.kara.bin.characterization;

import org.junit.jupiter.api.Test;

import java.util.Map;

/** Capturing requests in a bin: the core feature of Kara. */
class CaptureCharacterizationTest extends CharacterizationBase {

    private static final Map<String, String> JSON = Map.of("Content-Type", "application/json", "X-Custom", "abc");

    @Test
    void allMethodsOnBothRoutes() {
        Transcript t = transcript();
        String bin = newBin(t);
        for (String method : new String[]{"GET", "POST", "PUT", "DELETE", "PATCH"}) {
            boolean hasBody = !method.equals("GET") && !method.equals("DELETE");
            t.call(method + " /bin", method, "/bin/" + bin + "?a=1&b=two", JSON, hasBody ? "{\"m\":\"" + method + "\"}" : null);
            t.call(method + " /api/v1/bins", method, "/api/v1/bins/" + bin + "?c=3", JSON, hasBody ? "{\"api\":\"" + method + "\"}" : null);
        }
        t.call("HEAD", "HEAD", "/bin/" + bin);
        t.call("OPTIONS", "OPTIONS", "/bin/" + bin, Map.of("Origin", "http://example.org", "Access-Control-Request-Method", "POST"), null);
        t.call("log after all", "GET", "/api/v1/bins/" + bin + "/logs?limit=100");
        t.call("log after all, requests endpoint", "GET", "/api/v1/bins/" + bin + "/requests?limit=100");
        t.section("db: methods stored as ordinals", dump("select method, count(*) as n from request group by method order by method"));
        t.section("db: metrics", dump("select counts_key, counts from request_metric_counts order by counts_key"));
        t.section("db: bin", dump("select id, name, request_count from bin order by id"));
        Golden.check("capture-all-methods", t.text());
    }

    @Test
    void bodiesHeadersAndQueryParams() {
        Transcript t = transcript();
        String bin = newBin(t);
        t.call("empty post", "POST", "/bin/" + bin);
        t.call("latin1 representable unicode body", "POST", "/bin/" + bin, Map.of("Content-Type", "text/plain; charset=utf-8"), "h\u00e9llo w\u00f6rld \u20ac");
        t.call("non latin1 unicode body (emoji)", "POST", "/bin/" + bin, Map.of("Content-Type", "text/plain; charset=utf-8"), "smile \uD83D\uDE00");
        t.call("non latin1 unicode body (cjk)", "POST", "/bin/" + bin, Map.of("Content-Type", "text/plain; charset=utf-8"), "\u4f60\u597d");
        t.call("form body", "POST", "/bin/" + bin, Map.of("Content-Type", "application/x-www-form-urlencoded"), "a=1&b=2");
        t.call("cookie header is dropped", "GET", "/bin/" + bin, Map.of("Cookie", "session=secret; other=1", "X-Keep", "yes"), null);
        t.call("repeated query key and encoded values", "GET", "/bin/" + bin + "?x=1&x=2&y=a%20b&z=", Map.of(), null);
        t.call("query param without value", "GET", "/bin/" + bin + "?flag", Map.of(), null);
        t.call("duplicate and mixed case headers", "GET", "/bin/" + bin, Map.of("X-Mixed-Case", "Value", "Accept", "text/html,application/json;q=0.9"), null);
        t.call("logs", "GET", "/api/v1/bins/" + bin + "/logs?limit=100");
        t.section("db: requests", dump("select id, method, protocol, body, mqtt from request order by id"));
        t.section("db: headers", dump("select request_id, headers_key, headers from request_headers where headers_key not in ('host','user-agent','content-length') order by request_id, headers_key"));
        t.section("db: query params", dump("select request_id, query_params_key, query_params from request_query_params order by request_id, query_params_key"));
        Golden.check("capture-bodies-headers-params", t.text());
    }

    @Test
    void binaryBodyConfigStoresBase64() {
        Transcript t = transcript();
        String bin = newBin(t);
        t.call("enable binary", "PUT", "/api/v1/bins/" + bin + "/settings", Map.of("Content-Type", "application/json"),
                "{\"config\":{\"hasBinaryBody\":true}}");
        t.callBytes("binary post", "POST", "/bin/" + bin, Map.of("Content-Type", "application/octet-stream"), new byte[]{0, 1, 2, (byte) 0xff, 10, 13});
        t.call("settings", "GET", "/api/v1/bins/" + bin + "/settings");
        t.call("logs", "GET", "/api/v1/bins/" + bin + "/logs");
        t.section("db: bin_config", dump("select bin_id, config_key, config from bin_config order by bin_id, config_key"));
        Golden.check("capture-binary-body", t.text());
    }

    @Test
    void limitsAndErrors() throws Exception {
        Transcript t = transcript();
        String bin = newBin(t);
        t.call("unknown bin GET", "GET", "/bin/00000000-0000-0000-0000-000000000000");
        t.call("unknown bin POST on api route", "POST", "/api/v1/bins/does-not-exist", Map.of(), "x");
        t.call("body at the limit", "POST", "/bin/" + bin, Map.of("Content-Type", "text/plain"), "a".repeat(100000));
        t.call("body over the limit", "POST", "/bin/" + bin, Map.of("Content-Type", "text/plain"), "a".repeat(100001));
        for (int i = 0; i < 7; i++) {
            t.call("fill " + i, "GET", "/bin/" + bin);
        }
        t.call("over max request count", "GET", "/bin/" + bin);
        t.section("db: bin after limit", dump("select name, request_count from bin order by id"));

        String permanent = newBin(t);
        t.call("make permanent", "PUT", "/api/v1/bins/" + permanent + "/settings", Map.of("Content-Type", "application/json"), "{\"permanent\":true}");
        for (int i = 0; i < 5; i++) {
            t.call("permanent fill " + i, "GET", "/bin/" + permanent);
        }
        Golden.check("capture-limits-errors", t.text());
    }

    @Test
    void mqttRequestsAreStoredAndCounted() {
        Transcript t = transcript();
        String bin = newBin(t);
        org.springframework.context.ApplicationContext ctx = context();
        be.zlz.kara.bin.services.RequestService service = ctx.getBean(be.zlz.kara.bin.services.RequestService.class);
        java.util.Map<String, String> headers = new java.util.HashMap<>();
        headers.put("mqtt_receivedTopic", "/bin/" + bin);
        service.createMqttRequest(headers, "hello mqtt", bin);
        t.note("unknown bin returns null: " + (service.createMqttRequest(new java.util.HashMap<>(), "x", "nope") == null));
        t.call("logs", "GET", "/api/v1/bins/" + bin + "/logs");
        t.section("db: mqtt request", dump("select id, method, protocol, body, mqtt from request order by id"));
        t.section("db: metrics", dump("select counts_key, counts from request_metric_counts order by counts_key"));
        Golden.check("capture-mqtt", t.text());
    }
}
