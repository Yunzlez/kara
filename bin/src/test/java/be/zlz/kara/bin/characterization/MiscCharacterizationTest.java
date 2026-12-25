package be.zlz.kara.bin.characterization;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import java.util.Map;

/** Static pages, helper endpoints (code, delay), error handling and routing edge cases. */
@TestPropertySource(properties = "list.bins.enabled=true") // off by default, see ListBinsDisabledTest
class MiscCharacterizationTest extends CharacterizationBase {

    @Test
    void pagesAndStaticResources() {
        Transcript t = transcript();
        t.call("home page", "GET", "/", Map.of("Accept", "text/html"), null);
        t.call("api docs page", "GET", "/api/v1/swagger", Map.of("Accept", "text/html"), null);
        t.call("openapi.yml", "GET", "/openapi.yml", Map.of(), null, true);
        t.call("main.css", "GET", "/css/main.css", Map.of(), null, true);
        t.call("main.js", "GET", "/js/main.js", Map.of(), null, true);
        t.call("websockets.js", "GET", "/js/websockets.js", Map.of(), null, true);
        t.call("favicon", "GET", "/favicon.ico", Map.of(), null, true);
        t.call("missing static", "GET", "/css/missing.css", Map.of("Accept", "text/css"), null);
        Golden.check("pages-and-static", t.text());
    }

    @Test
    void codeEndpoint() {
        Transcript t = transcript();
        for (String code : new String[]{"200", "201", "204", "301", "302", "400", "404", "418", "500", "503", "999", "99", "abc"}) {
            t.call("GET /code/" + code, "GET", "/code/" + code);
        }
        t.call("POST with body", "POST", "/code/202", Map.of("Content-Type", "text/plain"), "echoed body");
        t.call("PUT with json body (api route)", "PUT", "/api/v1/code/203", Map.of("Content-Type", "application/json"), "{\"a\":1}");
        t.call("DELETE", "DELETE", "/code/205");
        t.call("PATCH", "PATCH", "/code/206", Map.of("Content-Type", "text/plain"), "p");
        t.call("invalid code with body", "POST", "/code/999", Map.of("Content-Type", "text/plain"), "x");
        Golden.check("code-endpoint", t.text());
    }

    @Test
    void delayEndpoints() {
        Transcript t = transcript();
        t.call("delay 10ms", "GET", "/delay/10");
        t.call("delay 0", "GET", "/delay/0");
        t.call("delay negative", "GET", "/delay/-5");
        t.call("delay too long", "GET", "/delay/9000");
        t.call("delay api route POST", "POST", "/api/v1/delay/10");
        t.call("delay non numeric", "GET", "/delay/abc");
        String bin = newBin(t);
        t.call("bin delayed", "GET", "/bin/" + bin + "/delay/10");
        t.call("bin delayed (api route)", "POST", "/api/v1/bins/" + bin + "/delay/10", Map.of("Content-Type", "text/plain"), "x");
        t.call("bin delay too long", "GET", "/bin/" + bin + "/delay/9000");
        t.call("bin delay unknown bin", "GET", "/bin/unknown/delay/10");
        Golden.check("delay-endpoints", t.text());
    }

    @Test
    void errorPagesAndRouting() {
        Transcript t = transcript();
        t.call("404 html", "GET", "/nope", Map.of("Accept", "text/html"), null);
        t.call("404 json", "GET", "/nope", Map.of("Accept", "application/json"), null);
        t.call("404 nested", "GET", "/a/b/c/d", Map.of("Accept", "text/html"), null);
        t.call("/error directly", "GET", "/error", Map.of("Accept", "text/html"), null);
        t.call("405 on bins collection", "PUT", "/api/v1/bins");
        t.call("405 on bins collection DELETE", "DELETE", "/api/v1/bins");
        t.call("HEAD on bins collection", "HEAD", "/api/v1/bins");
        t.call("OPTIONS on bins collection (cors preflight)", "OPTIONS", "/api/v1/bins",
                Map.of("Origin", "http://example.org", "Access-Control-Request-Method", "GET"), null);
        t.call("GET with Origin header (cors)", "GET", "/api/v1/bins", Map.of("Origin", "http://example.org"), null);
        t.call("trailing slash on collection", "GET", "/api/v1/bins/");
        t.call("trailing slash on legacy create", "GET", "/bin/create/");
        t.call("trailing slash on home", "GET", "//");
        t.call("extension suffix", "GET", "/api/v1/bins.json");
        t.call("matrix style param", "GET", "/api/v1/bins;x=1");
        t.call("encoded slash in bin name", "GET", "/bin/a%2Fb");
        t.call("very long path segment", "GET", "/bin/" + "x".repeat(300));
        t.call("double dots", "GET", "/bin/../api/v1/bins");
        t.call("legacy create with POST", "POST", "/bin/create");
        t.call("swagger trailing slash", "GET", "/api/v1/swagger/");
        Golden.check("error-pages-and-routing", t.text());
    }
}
