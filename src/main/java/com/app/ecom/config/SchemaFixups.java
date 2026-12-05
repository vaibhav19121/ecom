package com.app.ecom.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.List;

/**
 * Small schema repairs that {@code ddl-auto=update} can't do by itself.
 * <p>
 * Hibernate adds a CHECK constraint listing the allowed values of every enum column when it
 * creates a table, but never updates it. When an enum gains a value (Role gained
 * SERVICE_STAFF and ANALYST), inserts of the new value fail until the old constraint is
 * dropped. The enum type in Java already limits the values, so dropping it is safe.
 * <p>
 * Replace this with real migrations (Flyway) once the schema settles.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class SchemaFixups implements ApplicationRunner {

    /** table → enum-backed columns whose constraint may be stale. */
    private static final List<String[]> ENUM_COLUMNS = List.of(
        new String[]{"users", "role"},
        new String[]{"users", "status"}
    );

    private final DataSource dataSource;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            if (!"PostgreSQL".equals(connection.getMetaData().getDatabaseProductName())) {
                return;
            }
        }
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        for (String[] tc : ENUM_COLUMNS) {
            String constraint = tc[0] + "_" + tc[1] + "_check";
            jdbc.execute("ALTER TABLE IF EXISTS " + tc[0] + " DROP CONSTRAINT IF EXISTS " + constraint);
        }
        log.debug("Dropped stale enum check constraints, if any");
    }
}
