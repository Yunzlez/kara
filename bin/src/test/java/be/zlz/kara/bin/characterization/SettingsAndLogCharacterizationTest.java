package be.zlz.kara.bin.characterization;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import java.util.Map;

/** Bin lifecycle, settings, custom replies, log views (JSON + HTML) and paging. */
@TestPropertySource(properties = "list.bins.enabled=true") // off by default, see ListBinsDisabledTest
class SettingsAndLogCharacterizationTest extends CharacterizationBase {

    private static final Map<String, String> JSON = Map.of("Content-Type", "application/json");

    @Test
    void binLifecycleAndListing() {
        Transcript t = transcript();
        t.call("create bin (api)", "POST", "/api/v1/bins");
        t.call("create bin (legacy page route)", "GET", "/bin/create");
        t.call("list bins", "GET", "/api/v1/bins");
        t.call("list bins page 0 limit 1", "GET", "/api/v1/bins?page=0&limit=1");
        t.call("list bins page 1 limit 1", "GET", "/api/v1/bins?page=1&limit=1");
        t.call("list bins limit 0 (falls back to max page size)", "GET", "/api/v1/bins?limit=0");
        t.call("list bins limit above max page size", "GET", "/api/v1/bins?limit=500");
        t.call("list bins page beyond the end", "GET", "/api/v1/bins?page=9");
        t.call("list bins negative page", "GET", "/api/v1/bins?page=-1");
        t.call("list bins non numeric page", "GET", "/api/v1/bins?page=abc");
        t.call("list bins negative limit", "GET", "/api/v1/bins?limit=-1");
        t.section("db: bins", dump("select id, request_count from bin order by id"));
        t.section("db: bin_config", dump("select bin_id, config_key, config from bin_config order by bin_id, config_key"));
        t.section("db: request_metric", dump("select id, bin_id from request_metric order by id"));
        Golden.check("lifecycle-and-listing", t.text());
    }

    @Test
    void logViewsJsonAndHtml() throws Exception {
        Transcript t = transcript();
        String bin = newBin(t);
        t.call("req 1", "POST", "/bin/" + bin, Map.of("Content-Type", "text/plain"), "first");
        Thread.sleep(1100);
        t.call("req 2", "PUT", "/bin/" + bin + "?k=v", Map.of("Content-Type", "application/json"), "{\"second\":true}");
        Thread.sleep(1100);
        t.call("req 3", "GET", "/bin/" + bin);
        t.call("api logs", "GET", "/api/v1/bins/" + bin + "/logs");
        t.call("api logs page 1 limit 2", "GET", "/api/v1/bins/" + bin + "/logs?page=1&limit=2");
        t.call("legacy log, accept json", "GET", "/bin/" + bin + "/log", Map.of("Accept", "application/json"), null);
        t.call("legacy log, accept html", "GET", "/bin/" + bin + "/log", Map.of("Accept", "text/html"), null);
        t.call("legacy log, browser accept", "GET", "/bin/" + bin + "/log", Map.of("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"), null);
        t.call("legacy log, no accept header", "GET", "/bin/" + bin + "/log");
        t.call("legacy log html, page value that is not a number", "GET", "/bin/" + bin + "/log?page=1/settings", Map.of("Accept", "text/html"), null);
        t.call("legacy log html, negative page", "GET", "/bin/" + bin + "/log?page=-1", Map.of("Accept", "text/html"), null);
        t.call("api logs negative limit", "GET", "/api/v1/bins/" + bin + "/logs?limit=-1");
        t.call("legacy log, accept xml", "GET", "/bin/" + bin + "/log", Map.of("Accept", "application/xml"), null);
        t.call("unknown bin log json", "GET", "/api/v1/bins/unknown/logs");
        t.call("unknown bin log html", "GET", "/bin/unknown/log", Map.of("Accept", "text/html"), null);
        t.call("requests endpoint (ordered newest first)", "GET", "/api/v1/bins/" + bin + "/requests");
        t.call("requests with fields", "GET", "/api/v1/bins/" + bin + "/requests?fields=method,body");
        t.call("requests with fields (case insensitive, unknown field)", "GET", "/api/v1/bins/" + bin + "/requests?fields=Protocol,QueryParams,nope");
        t.call("requests unknown bin", "GET", "/api/v1/bins/unknown/requests");
        t.call("requests paging", "GET", "/api/v1/bins/" + bin + "/requests?page=1&limit=2");
        Golden.check("log-views", t.text());
    }

    @Test
    void customReplyAndSettingsApi() {
        Transcript t = transcript();
        String bin = newBin(t);
        t.call("settings before", "GET", "/api/v1/bins/" + bin + "/settings");
        t.call("set reply", "PUT", "/api/v1/bins/" + bin + "/settings", JSON,
                "{\"code\":201,\"mimeType\":\"text/xml\",\"body\":\"<ok/>\",\"headers\":{\"X-Reply\":\"yes\",\"Content-Type\":\"ignored\"}}");
        t.call("settings after", "GET", "/api/v1/bins/" + bin + "/settings");
        t.call("request gets custom reply", "POST", "/bin/" + bin, Map.of("Content-Type", "text/plain"), "hi");
        t.call("request gets custom reply (api route)", "GET", "/api/v1/bins/" + bin);
        t.call("reply with unicode body (content-length in bytes)", "PUT", "/api/v1/bins/" + bin + "/settings", JSON,
                "{\"code\":200,\"mimeType\":\"text/plain\",\"body\":\"h\u00e9llo \u20ac\"}");
        t.call("request gets unicode reply", "GET", "/bin/" + bin);
        t.call("reply with unusual status", "PUT", "/api/v1/bins/" + bin + "/settings", JSON,
                "{\"code\":418,\"mimeType\":\"text/plain\",\"body\":\"teapot\"}");
        t.call("request gets 418", "GET", "/bin/" + bin);
        t.call("reply with 204", "PUT", "/api/v1/bins/" + bin + "/settings", JSON, "{\"code\":204}");
        t.call("request gets 204", "GET", "/bin/" + bin);
        t.call("invalid status code", "PUT", "/api/v1/bins/" + bin + "/settings", JSON, "{\"code\":999}");
        t.call("settings with unknown json field", "PUT", "/api/v1/bins/" + bin + "/settings", JSON, "{\"nonsense\":1}");
        t.call("settings with malformed json", "PUT", "/api/v1/bins/" + bin + "/settings", JSON, "{not json");
        t.call("settings with wrong content type", "PUT", "/api/v1/bins/" + bin + "/settings", Map.of("Content-Type", "text/plain"), "x");
        t.call("settings for unknown bin", "GET", "/api/v1/bins/unknown/settings");
        t.section("db: replies (code is stored as the HttpStatus ordinal)", dump("select id, code, mime_type, body, custom from reply order by id"));
        t.section("db: reply headers", dump("select reply_id, headers_key, headers from reply_headers order by reply_id, headers_key"));
        Golden.check("settings-custom-reply", t.text());
    }

    @Test
    void renamePermanentAndClear() {
        Transcript t = transcript();
        String bin = newBin(t);
        t.call("req", "GET", "/bin/" + bin + "?a=b");
        t.call("rename", "PUT", "/api/v1/bins/" + bin + "/settings", JSON, "{\"customName\":\"my-custom-bin\"}");
        t.call("old name is gone", "GET", "/api/v1/bins/" + bin + "/logs");
        t.call("new name works", "GET", "/api/v1/bins/my-custom-bin/logs");
        t.call("rename onto an existing name", "PUT", "/api/v1/bins/my-custom-bin/settings", JSON, "{\"customName\":\"my-custom-bin\"}");
        String other = newBin(t);
        t.call("rename onto a different existing name (unique violation)", "PUT", "/api/v1/bins/" + other + "/settings", JSON, "{\"customName\":\"my-custom-bin\"}");
        t.call("make permanent clears existing requests", "PUT", "/api/v1/bins/my-custom-bin/settings", JSON, "{\"permanent\":true}");
        t.call("logs after permanent", "GET", "/api/v1/bins/my-custom-bin/logs");
        t.call("req on permanent", "GET", "/bin/my-custom-bin");
        t.call("clear via api", "DELETE", "/api/v1/bins/my-custom-bin/logs");
        t.call("logs after clear", "GET", "/api/v1/bins/my-custom-bin/logs");
        t.call("req again", "GET", "/bin/my-custom-bin");
        t.call("clear via legacy get route", "GET", "/bin/my-custom-bin/delete");
        t.call("logs after legacy clear", "GET", "/api/v1/bins/my-custom-bin/logs");
        t.call("clear unknown bin", "DELETE", "/api/v1/bins/unknown/logs");
        t.section("db: bin_config", dump("select b.name, c.config_key, c.config from bin_config c join bin b on b.id = c.bin_id order by b.id, c.config_key"));
        Golden.check("rename-permanent-clear", t.text());
    }

    @Test
    void htmlSettingsForm() {
        Transcript t = transcript();
        String bin = newBin(t);
        t.call("settings page (html)", "GET", "/bin/" + bin + "/log/settings", Map.of("Accept", "text/html"), null);
        t.call("settings page (json accept)", "GET", "/bin/" + bin + "/log/settings", Map.of("Accept", "application/json"), null);
        t.call("settings page (no accept)", "GET", "/bin/" + bin + "/log/settings");
        t.call("settings page unknown bin", "GET", "/bin/unknown/log/settings", Map.of("Accept", "text/html"), null);
        t.call("save form", "POST", "/bin/" + bin + "/log/settings", Map.of("Content-Type", "application/x-www-form-urlencoded", "Accept", "application/json"),
                "code=202&mimeType=text%2Fplain&body=form+body&customName=" + bin + "&headerNames=X-A&headerValues=1&headerNames=X-B&headerValues=2");
        t.call("settings page after save", "GET", "/bin/" + bin + "/log/settings", Map.of("Accept", "text/html"), null);
        t.call("request gets the form reply", "GET", "/bin/" + bin);
        t.call("save form with permanent + rename", "POST", "/bin/" + bin + "/log/settings", Map.of("Content-Type", "application/x-www-form-urlencoded"),
                "code=200&mimeType=text%2Fplain&body=&customName=renamed-by-form&permanent=true");
        t.call("settings page for renamed", "GET", "/bin/renamed-by-form/log/settings", Map.of("Accept", "text/html"), null);
        t.call("charts stub", "GET", "/bin/renamed-by-form/log/charts");
        Golden.check("html-settings-form", t.text());
    }
}
