package be.zlz.kara.bin.config;

import org.hibernate.boot.Metadata;
import org.hibernate.boot.model.relational.SqlStringGenerationContext;
import org.hibernate.dialect.MySQLDialect;
import org.hibernate.engine.jdbc.dialect.spi.DialectResolutionInfo;
import org.hibernate.mapping.Table;
import org.hibernate.tool.schema.extract.spi.TableInformation;
import org.hibernate.tool.schema.internal.StandardTableMigrator;
import org.hibernate.tool.schema.spi.TableMigrator;

import java.util.Arrays;

/**
 * The stock MySQL dialect, except that {@code ddl-auto=update} never modifies the type or length of a column that
 * already exists.
 * <p>
 * Hibernate 5 (Spring Boot 2) only ever added missing columns. Hibernate 6 also issues {@code modify column} whenever
 * an existing column differs from the mapping default, for example {@code text} becoming {@code varchar(255)}, which
 * truncates data. Production schemas have drifted from what Flyway creates, so this restores the old behaviour for
 * every column rather than relying on pinning each one in the mappings.
 */
public class KaraMySQLDialect extends MySQLDialect {

    public KaraMySQLDialect(DialectResolutionInfo info) {
        super(info);
    }

    /**
     * Hibernate 7 adds {@code CHECK} constraints for enum-typed columns. {@code reply.code} and {@code request.method}
     * hold the frozen Spring 5 ordinals (see the converters), which are not the ordinals of the current enums, so such a
     * constraint would reject rows written by older versions. No version before 1.6 had them either.
     */
    @Override
    public boolean supportsColumnCheck() {
        return false;
    }

    @Override
    public boolean supportsTableCheck() {
        return false;
    }

    @Override
    public TableMigrator getTableMigrator() {
        return new StandardTableMigrator(this) {
            @Override
            public String[] getSqlAlterStrings(Table table, Metadata metadata, TableInformation tableInfo,
                                               SqlStringGenerationContext context) {
                return Arrays.stream(super.getSqlAlterStrings(table, metadata, tableInfo, context))
                        .filter(sql -> !sql.matches("(?is)\\s*alter\\s+table\\s+\\S+\\s+(modify|change|alter)\\b.*"))
                        .toArray(String[]::new);
            }
        };
    }
}
