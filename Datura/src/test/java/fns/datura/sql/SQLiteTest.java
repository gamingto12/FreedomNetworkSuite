package fns.datura.sql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import java.nio.file.Path;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SQLiteTest
{
    @TempDir
    Path temporaryDirectory;

    @Test
    void createsSchemaAndSupportsUpsertsAndGeneratedIds()
    {
        final Executor directExecutor = Runnable::run;
        final SQLite sql = new SQLite(temporaryDirectory.resolve("datura.db"), directExecutor);

        sql.createTable("users",
            "uuid VARCHAR(36) NOT NULL PRIMARY KEY",
            "balance BIGINT NOT NULL DEFAULT 0",
            "can_interact BOOLEAN NOT NULL DEFAULT TRUE").join();
        sql.createTable("reports",
            "id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY",
            "reason TEXT NOT NULL").join();

        sql.executeUpsert("users", "uuid",
            new String[] {"uuid", "balance", "can_interact"},
            "user-uuid", 1L, true).join();
        sql.executeUpsert("users", "uuid",
            new String[] {"uuid", "balance", "can_interact"},
            "user-uuid", 5L, false).join();

        final var user = sql.executeQuery("SELECT balance, can_interact FROM users WHERE uuid = ?", "user-uuid")
            .join();
        assertEquals(5L, user.getLong("balance"));
        assertFalse(user.getBoolean("can_interact"));

        final long reportId = sql.executeInsert("INSERT INTO reports (reason) VALUES (?)", "test").join();
        assertEquals(1L, reportId);
    }
}
