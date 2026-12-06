package be.zlz.kara.bin.characterization;

import be.zlz.kara.bin.Main;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Characterization tests pin down what Kara does TODAY so that dependency / framework upgrades can be proven not to
 * change behaviour. They run the real application (docker profile, as deployed) against a REAL MySQL.
 *
 * <p>WARNING: the schema is dropped and recreated, so only ever point this at a throw-away database.
 * Configure with environment variables (tests are skipped when KARA_TEST_DB_URL is not set):
 * <pre>
 *   KARA_TEST_DB_URL       jdbc:mysql://127.0.0.1:3306/kara?useSSL=false&amp;serverTimezone=UTC&amp;allowPublicKeyRetrieval=true
 *   KARA_TEST_DB_USER      (default root)
 *   KARA_TEST_DB_PASSWORD  (default empty)
 * </pre>
 * The schema must be called "kara" (the Flyway migrations hard-code it) and the host must be loopback.
 */
@SpringBootTest(classes = Main.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "mqtt.enabled=false",
                "spring.jpa.show-sql=false",
                "logging.level.root=WARN",
                "logging.level.be.zlz.kara=WARN",
                // small limits so the limit behaviour is testable
                "bin.max.count=8",
                "permanent.bin.max.count=4",
                "max.page.size=50",
                // so BinCleanupTask compaction is observable
                "bin.max.size.bytes=500",
                "bin.max.size.permanent.bytes=500",
        })
@ActiveProfiles("docker")
// skipped (not failed) when no throw-away database is configured
@ExtendWith(CharacterizationBase.RequiresDatabase.class)
public abstract class CharacterizationBase {

    static class RequiresDatabase implements ExecutionCondition {
        @Override
        public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
            return URL == null
                    ? ConditionEvaluationResult.disabled("KARA_TEST_DB_URL is not set, see src/test/README.md")
                    : ConditionEvaluationResult.enabled("database configured");
        }
    }

    private static final AtomicBoolean DB_RESET = new AtomicBoolean(false);
    private static final String URL = System.getenv("KARA_TEST_DB_URL");
    private static final String USER = System.getenv().getOrDefault("KARA_TEST_DB_USER", "root");
    private static final String PASSWORD = System.getenv().getOrDefault("KARA_TEST_DB_PASSWORD", "");

    private static final List<String> DATA_TABLES = List.of(
            "bin", "bin_config", "binary_request", "reply", "reply_cookies", "reply_headers", "request",
            "request_headers", "request_metric", "request_metric_counts", "request_query_params");

    @Autowired
    private Environment environment;

    @Autowired
    private org.springframework.context.ApplicationContext applicationContext;

    protected org.springframework.context.ApplicationContext context() {
        return applicationContext;
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) throws SQLException {
        if (!(URL.contains("//localhost") || URL.contains("//127.0.0.1"))) {
            throw new IllegalStateException("KARA_TEST_DB_URL must point at localhost: this schema is dropped on every run");
        }
        if (DB_RESET.compareAndSet(false, true)) {
            String serverUrl = URL.replaceFirst("(//[^/]+)/[^?]*", "$1/");
            try (Connection c = DriverManager.getConnection(serverUrl, USER, PASSWORD); Statement s = c.createStatement()) {
                s.execute("DROP DATABASE IF EXISTS kara");
                s.execute("CREATE DATABASE kara DEFAULT CHARACTER SET latin1");
            }
        }
        registry.add("spring.datasource.url", () -> URL);
        registry.add("spring.datasource.username", () -> USER);
        registry.add("spring.datasource.password", () -> PASSWORD);
        registry.add("spring.datasource.pass", () -> PASSWORD);
    }

    protected int port() {
        return Integer.parseInt(environment.getProperty("local.server.port"));
    }

    protected Transcript transcript() {
        return new Transcript(port());
    }

    protected static Connection db() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    @BeforeEach
    void wipeData() throws SQLException {
        try (Connection c = db(); Statement s = c.createStatement()) {
            s.execute("SET FOREIGN_KEY_CHECKS=0");
            for (String t : DATA_TABLES) {
                s.execute("TRUNCATE TABLE " + t);
            }
            s.execute("SET FOREIGN_KEY_CHECKS=1");
        }
    }

    protected static void execute(String sql) {
        try (Connection c = db(); Statement s = c.createStatement()) {
            s.execute("SET FOREIGN_KEY_CHECKS=0"); // lets tests plant orphans / out-of-order rows
            s.execute(sql);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Renders the result of a query as pipe separated rows. Always give the query an ORDER BY. */
    protected static String dump(String sql) {
        StringBuilder sb = new StringBuilder("sql: ").append(sql).append('\n');
        try (Connection c = db(); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            ResultSetMetaData md = rs.getMetaData();
            List<String> cols = new ArrayList<>();
            for (int i = 1; i <= md.getColumnCount(); i++) cols.add(md.getColumnLabel(i));
            sb.append(String.join(" | ", cols)).append('\n');
            int rows = 0;
            while (rs.next()) {
                List<String> vals = new ArrayList<>();
                for (int i = 1; i <= md.getColumnCount(); i++) {
                    Object o = rs.getObject(i);
                    vals.add(o instanceof byte[] ? "<" + ((byte[]) o).length + " bytes>" : String.valueOf(o));
                }
                sb.append(String.join(" | ", vals)).append('\n');
                rows++;
            }
            sb.append('(').append(rows).append(" rows)");
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        return sb.toString();
    }

    protected static String newBin(Transcript t) {
        Transcript.Resp r = t.quiet("POST", "/api/v1/bins", java.util.Map.of(), null);
        String loc = r.header("location");
        return loc.substring("/api/v1/bins/".length(), loc.length() - "/logs".length());
    }
}
