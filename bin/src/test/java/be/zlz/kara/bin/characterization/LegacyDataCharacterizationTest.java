package be.zlz.kara.bin.characterization;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import java.util.Map;

/**
 * Rows written by earlier versions must stay readable. Request.method and Reply.code are stored as the ordinal of
 * Spring 5's HttpMethod / HttpStatus enums; these rows are inserted by hand with those ordinals, exactly as
 * 1.4.x wrote them, and then read through the application.
 */
@TestPropertySource(properties = "list.bins.enabled=true") // off by default, see ListBinsDisabledTest
class LegacyDataCharacterizationTest extends CharacterizationBase {

    @Test
    void rowsWrittenByOlderVersionsAreReadCorrectly() {
        execute("insert into reply (id, code, mime_type, body, custom) values (1, 5, 'text/plain', 'legacy reply', 1)");   // 5 = CREATED
        execute("insert into reply_headers (reply_id, headers, headers_key) values (1, 'yes', 'X-Legacy')");
        execute("insert into request_metric (id, bin_id) values (1, 1)");
        execute("insert into bin (id, creation_date, last_request, name, request_count, reply_id, request_metric_id) " +
                "values (1, curdate(), curdate(), 'legacy-bin', 8, 1, 1)");
        execute("insert into bin_config (bin_id, config_key, config) values (1, 'isPermanent', 0)");
        // method ordinals of Spring 5's HttpMethod: GET=0 HEAD=1 POST=2 PUT=3 PATCH=4 DELETE=5 OPTIONS=6 TRACE=7
        for (int m = 0; m < 8; m++) {
            execute("insert into request (id, body, method, mqtt, protocol, request_time, bin_id) values (" + (m + 1) +
                    ", 'body " + m + "', " + m + ", 0, 'HTTP/1.1', date_sub(now(), interval " + (m + 1) + " minute), 1)");
            execute("insert into request_headers (request_id, headers, headers_key) values (" + (m + 1) + ", 'v" + m + "', 'x-n')");
            execute("insert into request_query_params (request_id, query_params, query_params_key) values (" + (m + 1) + ", '" + m + "', 'q')");
            execute("insert into request_metric_counts (request_metric_id, counts, counts_key) values (1, 1, '" +
                    new String[]{"GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "TRACE"}[m] + "') ");
        }
        // reply codes written for other statuses: 4 = OK, 43 = I_AM_A_TEAPOT, 56 = INTERNAL_SERVER_ERROR, 17 = MOVED_TEMPORARILY (302)
        execute("insert into reply (id, code, mime_type, body, custom) values (2, 43, 'text/plain', 'teapot', 1), (3, 56, 'text/plain', 'broken', 1), (4, 4, 'text/plain', 'fine', 1), (5, 17, 'text/plain', 'moved', 1)");
        for (int i = 2; i <= 5; i++) {
            execute("insert into request_metric (id, bin_id) values (" + i + ", " + i + ")");
            execute("insert into bin (id, creation_date, last_request, name, request_count, reply_id, request_metric_id) values (" + i +
                    ", curdate(), curdate(), 'legacy-bin-" + i + "', 0, " + i + ", " + i + ")");
        }

        Transcript t = transcript();
        t.call("legacy bin logs", "GET", "/api/v1/bins/legacy-bin/logs?limit=50");
        t.call("legacy bin requests", "GET", "/api/v1/bins/legacy-bin/requests?limit=50");
        t.call("legacy bin settings", "GET", "/api/v1/bins/legacy-bin/settings");
        t.call("legacy bin html", "GET", "/bin/legacy-bin/log?limit=50", Map.of("Accept", "text/html"), null);
        t.call("legacy bin settings page", "GET", "/bin/legacy-bin/log/settings", Map.of("Accept", "text/html"), null);
        t.call("list bins", "GET", "/api/v1/bins");
        t.call("legacy reply is served (201)", "GET", "/bin/legacy-bin");
        for (int i = 2; i <= 5; i++) {
            t.call("legacy reply " + i, "GET", "/bin/legacy-bin-" + i);
            t.call("legacy settings " + i, "GET", "/api/v1/bins/legacy-bin-" + i + "/settings");
        }
        t.call("new request on legacy bin", "PATCH", "/bin/legacy-bin", Map.of("Content-Type", "text/plain"), "new");
        t.section("db: methods after", dump("select id, method, body from request order by id"));
        t.section("db: counts after", dump("select counts_key, counts from request_metric_counts where request_metric_id = 1 order by counts_key"));
        Golden.check("legacy-data", t.text());
    }
}
