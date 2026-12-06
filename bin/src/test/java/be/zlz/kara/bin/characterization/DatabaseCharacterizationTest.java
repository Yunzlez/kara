package be.zlz.kara.bin.characterization;

import be.zlz.kara.bin.tasks.BinCleanupTask;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;

/**
 * The schema that Flyway + Hibernate (ddl-auto=update) leave behind, and the raw-SQL maintenance paths.
 * Existing production databases must keep working unchanged, so this is the most upgrade-sensitive area.
 */
class DatabaseCharacterizationTest extends CharacterizationBase {

    @Autowired
    private BinCleanupTask cleanupTask;

    @Test
    void schemaAfterStartup() {
        Transcript t = transcript();
        t.section("flyway history", dump("select version, description, type, script, success from flyway_schema_history order by installed_rank"));
        t.section("tables", dump("select table_name, engine, table_collation from information_schema.tables where table_schema='kara' order by table_name"));
        t.section("columns", dump("select table_name, column_name, column_type, is_nullable, column_default, extra from information_schema.columns where table_schema='kara' order by table_name, ordinal_position"));
        t.section("indexes", dump("select table_name, index_name, non_unique, seq_in_index, column_name from information_schema.statistics where table_schema='kara' order by table_name, index_name, seq_in_index"));
        t.section("foreign keys", dump("select table_name, column_name, referenced_table_name, referenced_column_name from information_schema.key_column_usage where table_schema='kara' and referenced_table_name is not null order by table_name, column_name"));
        Golden.check("schema", t.text());
    }

    @Test
    void enumOrdinalsStayStable() {
        // Request.method and Reply.code are persisted as the ordinal of Spring's HttpMethod / HttpStatus enums.
        // If a framework upgrade reorders those enums every stored row silently changes meaning.
        Transcript t = transcript();
        StringBuilder sb = new StringBuilder();
        for (org.springframework.http.HttpStatus s : org.springframework.http.HttpStatus.values()) {
            sb.append(s.ordinal()).append(':').append(s.value()).append('\n');
        }
        t.section("HttpStatus ordinal:value", sb.toString());
        String bin = newBin(t);
        for (String m : new String[]{"GET", "POST", "PUT", "DELETE", "PATCH"}) {
            t.quiet(m, "/bin/" + bin, Map.of(), m.equals("GET") || m.equals("DELETE") ? null : "x");
        }
        t.section("stored method ordinals", dump("select method, count(*) as n from request group by method order by method"));
        for (int code : new int[]{200, 201, 404, 418, 500, 503}) {
            t.quiet("PUT", "/api/v1/bins/" + bin + "/settings", Map.of("Content-Type", "application/json"), "{\"code\":" + code + "}");
            t.section("stored code ordinal for " + code, dump("select code from reply order by id desc limit 1"));
        }
        Golden.check("enum-ordinals", t.text());
    }

    @Test
    void cleanupTaskDeletesExpiredBinsCompactsAndRemovesOrphans() {
        Transcript t = transcript();
        String fresh = newBin(t);
        String expired = newBin(t);
        String permanentOld = newBin(t);
        t.call("req fresh", "GET", "/bin/" + fresh + "?a=b");
        t.call("req expired", "POST", "/bin/" + expired + "?a=b", Map.of("Content-Type", "text/plain"), "body");
        t.call("req permanent", "POST", "/bin/" + permanentOld + "?a=b", Map.of("Content-Type", "text/plain"), "body");
        t.call("make permanent", "PUT", "/api/v1/bins/" + permanentOld + "/settings", Map.of("Content-Type", "application/json"), "{\"permanent\":true}");
        t.call("req permanent again", "POST", "/bin/" + permanentOld, Map.of("Content-Type", "text/plain"), "body2");
        execute("update bin set last_request = date_sub(curdate(), interval 10 day) where name in ('" + expired + "', '" + permanentOld + "')");

        // 150 requests of ~40 bytes in a bin that is over the (test) 500 byte compaction threshold
        String big = newBin(t);
        execute("insert into request (bin_id, body, method, mqtt, protocol, request_time) " +
                "with recursive n(i) as (select 1 union all select i + 1 from n where i < 150) " +
                "select (select id from bin where name = '" + big + "'), concat('original body number ', i), 1, 0, 'HTTP/1.1', " +
                "date_sub(now(), interval i second) from n");
        // an orphaned header row: its request does not exist
        execute("insert into request_headers (request_id, headers, headers_key) values (999999, 'orphan', 'x-orphan')");
        execute("insert into request_query_params (request_id, query_params, query_params_key) values (999999, 'orphan', 'orphan')");

        t.section("before: bins", dump("select name, request_count from bin order by id"));
        t.section("before: request counts", dump("select b.name, count(r.id) as requests from bin b left join request r on r.bin_id = b.id group by b.id order by b.id"));
        t.section("before: orphans", dump("select request_id, headers_key from request_headers where request_id = 999999"));

        cleanupTask.cleanOldBins();

        t.section("after: bins", dump("select name, request_count from bin order by id"));
        t.section("after: request counts", dump("select b.name, count(r.id) as requests, sum(r.body = 'Body truncated.') as truncated from bin b left join request r on r.bin_id = b.id group by b.id order by b.id"));
        t.section("after: orphan headers", dump("select request_id, headers_key from request_headers where request_id = 999999"));
        t.section("after: orphan query params (not cleaned by the task)", dump("select request_id, query_params_key from request_query_params where request_id = 999999"));
        t.section("after: leftovers of the deleted bin", dump("select (select count(*) from request_headers) as headers, (select count(*) from request_query_params) as params, (select count(*) from request_metric) as metrics, (select count(*) from bin_config) as configs"));
        t.call("expired bin is gone", "GET", "/api/v1/bins/" + expired + "/logs");
        t.call("fresh bin survives", "GET", "/api/v1/bins/" + fresh + "/logs");
        Golden.check("cleanup-task", t.text());
    }

    @Test
    void sizeCalculationAndFormatting() throws Exception {
        Transcript t = transcript();
        String bin = newBin(t);
        t.call("empty size", "GET", "/api/v1/bins/" + bin + "/logs");
        t.call("small", "POST", "/bin/" + bin, Map.of("Content-Type", "text/plain"), "x".repeat(2000));
        t.call("size after 2000 bytes", "GET", "/api/v1/bins/" + bin + "/logs");
        Thread.sleep(1100); // request_time has second precision; keep the html ordering deterministic
        t.call("larger", "POST", "/bin/" + bin, Map.of("Content-Type", "text/plain"), "y".repeat(90000));
        t.call("size after 92000 bytes", "GET", "/api/v1/bins/" + bin + "/logs?limit=1");
        t.call("html shows size", "GET", "/bin/" + bin + "/log", Map.of("Accept", "text/html"), null);
        Golden.check("size-calculation", t.text());
    }
}
