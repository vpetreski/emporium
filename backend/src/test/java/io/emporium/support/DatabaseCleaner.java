package io.emporium.support;

import org.springframework.jdbc.core.simple.JdbcClient;

public final class DatabaseCleaner {

    private DatabaseCleaner() {}

    public static void truncateAll(JdbcClient jdbc) {
        String tables = jdbc.sql("""
                        SELECT string_agg(format('%I', tablename), ', ')
                          FROM pg_tables
                         WHERE schemaname = 'public' AND tablename <> 'flyway_schema_history'
                        """).query(String.class).single();
        jdbc.sql("TRUNCATE TABLE " + tables + " CASCADE").update();
    }
}
