package io.madden;

import org.springframework.boot.CommandLineRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Local databases created before booking holds existed have a fixed list of allowed statuses (BOOKED, CANCELLED).
 * This turns that column into plain text so PENDING is accepted. It does nothing harmful if already done.
 * Production uses proper migrations instead.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class SchemaFixes implements CommandLineRunner {
    private final JdbcTemplate jdbc;

    SchemaFixes(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public void run(String... args) {
        try {
            jdbc.execute("ALTER TABLE booking ALTER COLUMN status VARCHAR(20)");
        } catch (Exception ignored) {
            // Another database, or the table is new and already correct
        }
    }
}
