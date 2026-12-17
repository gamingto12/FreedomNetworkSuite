package fns.datura.sql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import fns.datura.punishment.JdbcPunishmentStore;
import fns.datura.user.JdbcPlayerDataStore;
import fns.networkdata.api.PlayerProfile;
import fns.networkdata.api.PunishmentType;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JdbcStoresTest
{
    @TempDir
    Path temporaryDirectory;

    @Test
    void playerProfilesRoundTripThroughThePlatformNeutralStore()
    {
        final SQLite sql = createDatabase();
        final JdbcPlayerDataStore store = new JdbcPlayerDataStore(sql);
        final PlayerProfile profile = new PlayerProfile(
            UUID.randomUUID(), "Player", "admin", 3_600L, false, 25L, true, "custom-format");

        store.save(profile).join();

        assertEquals(profile, store.load(profile.uniqueId()).join().orElseThrow());
    }

    @Test
    void punishmentsPersistAndCanBeRevoked()
    {
        final SQLite sql = createDatabase();
        final JdbcPunishmentStore store = new JdbcPunishmentStore(sql);
        store.initialize().join();
        final UUID playerId = UUID.randomUUID();

        store.issue(playerId, "Player", "Staff", "test reason", PunishmentType.BAN, -1L).join();
        assertTrue(store.getActive(PunishmentType.BAN, playerId).isPresent());

        final JdbcPunishmentStore reloaded = new JdbcPunishmentStore(sql);
        reloaded.initialize().join();
        assertEquals("test reason", reloaded.getActive(PunishmentType.BAN, playerId).orElseThrow().reason());
        assertTrue(reloaded.revokeByName(PunishmentType.BAN, "Player").join());
        assertFalse(reloaded.getActive(PunishmentType.BAN, playerId).isPresent());
    }

    private SQLite createDatabase()
    {
        final Executor directExecutor = Runnable::run;
        final SQLite sql = new SQLite(temporaryDirectory.resolve(UUID.randomUUID() + ".db"), directExecutor);
        sql.createTable("users",
            "uuid VARCHAR(36) NOT NULL PRIMARY KEY",
            "username VARCHAR(16) NOT NULL",
            "player_group VARCHAR(64) NULL",
            "playtime BIGINT NOT NULL DEFAULT 0",
            "can_interact BOOLEAN NOT NULL DEFAULT TRUE",
            "balance BIGINT NOT NULL DEFAULT 0",
            "transactions_frozen BOOLEAN NOT NULL DEFAULT FALSE",
            "custom_ac_format TEXT NOT NULL").join();
        for (final PunishmentType type : PunishmentType.values())
        {
            sql.createTable(type.tableName(),
                "uuid VARCHAR(36) NOT NULL PRIMARY KEY",
                "name VARCHAR(16)",
                "issuer VARCHAR(16)",
                "reason VARCHAR(255)",
                "issued BIGINT",
                "duration BIGINT").join();
        }
        return sql;
    }
}
