package fns.nexus.data;

import com.zaxxer.hikari.HikariDataSource;
import fns.networkdata.api.PlayerDataStore;
import fns.networkdata.api.PlayerProfile;
import fns.networkdata.api.PunishmentRecord;
import fns.networkdata.api.PunishmentStore;
import fns.networkdata.api.PunishmentType;
import fns.nexus.config.NexusConfig;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;

public final class MySqlNetworkDataStore implements PlayerDataStore, PunishmentStore, AutoCloseable
{
    private static final String[] PROFILE_COLUMNS = {
        "uuid", "username", "player_group", "playtime", "can_interact", "balance",
        "transactions_frozen", "custom_ac_format"
    };

    private final HikariDataSource dataSource;
    private final Logger logger;
    private final ExecutorService executor = Executors.newFixedThreadPool(4,
        Thread.ofPlatform().name("Nexus-Database-", 0).factory());
    private final Map<PunishmentType, Map<UUID, PunishmentRecord>> punishments =
        new EnumMap<>(PunishmentType.class);

    public MySqlNetworkDataStore(final NexusConfig config, final Logger logger)
    {
        dataSource = new HikariDataSource(config.hikariConfig());
        this.logger = logger;
        for (final PunishmentType type : PunishmentType.values())
            punishments.put(type, new ConcurrentHashMap<>());
    }

    @Override
    public CompletableFuture<Void> initialize()
    {
        return CompletableFuture.runAsync(() -> {
            try (Connection connection = dataSource.getConnection();
                 Statement statement = connection.createStatement())
            {
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `users` ("
                    + "`uuid` VARCHAR(36) NOT NULL PRIMARY KEY, "
                    + "`username` VARCHAR(16) NOT NULL, "
                    + "`player_group` VARCHAR(64) NULL, "
                    + "`playtime` BIGINT NOT NULL DEFAULT 0, "
                    + "`can_interact` BOOLEAN NOT NULL DEFAULT TRUE, "
                    + "`balance` BIGINT NOT NULL DEFAULT 0, "
                    + "`transactions_frozen` BOOLEAN NOT NULL DEFAULT FALSE, "
                    + "`custom_ac_format` TEXT NOT NULL)");
                for (final PunishmentType type : PunishmentType.values())
                    statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + type.tableName() + "` ("
                        + "`uuid` VARCHAR(36) NOT NULL PRIMARY KEY, "
                        + "`name` VARCHAR(16), `issuer` VARCHAR(16), `reason` VARCHAR(255), "
                        + "`issued` BIGINT, `duration` BIGINT)");
            }
            catch (SQLException failure)
            {
                throw new CompletionException("Could not create Nexus data tables.", failure);
            }
        }, executor).thenCompose(ignored -> CompletableFuture.allOf(
            java.util.Arrays.stream(PunishmentType.values())
                .map(this::loadPunishments)
                .toArray(CompletableFuture[]::new)));
    }

    @Override
    public CompletableFuture<Optional<PlayerProfile>> load(final UUID playerId)
    {
        return supply(() -> {
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                     "SELECT * FROM `users` WHERE `uuid` = ?"))
            {
                statement.setString(1, playerId.toString());
                try (ResultSet result = statement.executeQuery())
                {
                    if (!result.next())
                        return Optional.empty();
                    return Optional.of(new PlayerProfile(playerId,
                        result.getString("username"),
                        result.getString("player_group"),
                        result.getLong("playtime"),
                        result.getBoolean("can_interact"),
                        result.getLong("balance"),
                        result.getBoolean("transactions_frozen"),
                        result.getString("custom_ac_format")));
                }
            }
        });
    }

    @Override
    public CompletableFuture<Void> save(final PlayerProfile profile)
    {
        return run(() -> {
            final String columns = String.join(", ", java.util.Arrays.stream(PROFILE_COLUMNS)
                .map(column -> "`" + column + "`")
                .toList());
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO `users` (" + columns + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?) "
                         + "ON DUPLICATE KEY UPDATE `username` = VALUES(`username`), "
                         + "`player_group` = VALUES(`player_group`), `playtime` = VALUES(`playtime`), "
                         + "`can_interact` = VALUES(`can_interact`), `balance` = VALUES(`balance`), "
                         + "`transactions_frozen` = VALUES(`transactions_frozen`), "
                         + "`custom_ac_format` = VALUES(`custom_ac_format`)"))
            {
                statement.setString(1, profile.uniqueId().toString());
                statement.setString(2, profile.username());
                statement.setString(3, profile.primaryGroup());
                statement.setLong(4, profile.playtimeSeconds());
                statement.setBoolean(5, profile.canInteract());
                statement.setLong(6, profile.balance());
                statement.setBoolean(7, profile.transactionsFrozen());
                statement.setString(8, profile.adminChatFormat());
                statement.executeUpdate();
            }
        });
    }

    @Override
    public CompletableFuture<PunishmentRecord> issue(final UUID playerId, final String username,
                                                      final String issuer, final String reason,
                                                      final PunishmentType type, final long durationMillis)
    {
        return supply(() -> {
            final long issuedAt = System.currentTimeMillis();
            final String normalizedReason = reason == null || reason.isBlank()
                ? "No reason specified."
                : reason;
            final PunishmentRecord record = new PunishmentRecord(playerId, type, username, issuer,
                normalizedReason, issuedAt, durationMillis);
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO `" + type.tableName()
                         + "` (`uuid`, `name`, `issuer`, `reason`, `issued`, `duration`) VALUES (?, ?, ?, ?, ?, ?) "
                         + "ON DUPLICATE KEY UPDATE `name` = VALUES(`name`), `issuer` = VALUES(`issuer`), "
                         + "`reason` = VALUES(`reason`), `issued` = VALUES(`issued`), "
                         + "`duration` = VALUES(`duration`)"))
            {
                statement.setString(1, playerId.toString());
                statement.setString(2, username);
                statement.setString(3, issuer);
                statement.setString(4, normalizedReason);
                statement.setLong(5, issuedAt);
                statement.setLong(6, durationMillis);
                statement.executeUpdate();
                punishments.get(type).put(playerId, record);
                return record;
            }
        });
    }

    @Override
    public CompletableFuture<Boolean> revokeByName(final PunishmentType type, final String usernameOrUuid)
    {
        return supply(() -> {
            final List<UUID> matches = new ArrayList<>();
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                     "SELECT `uuid` FROM `" + type.tableName()
                         + "` WHERE `uuid` = ? OR LOWER(`name`) = LOWER(?)"))
            {
                statement.setString(1, usernameOrUuid);
                statement.setString(2, usernameOrUuid);
                try (ResultSet result = statement.executeQuery())
                {
                    while (result.next())
                        matches.add(UUID.fromString(result.getString(1)));
                }
            }
            if (matches.size() > 1)
                throw new IllegalArgumentException("Multiple matching users; revoke by UUID instead.");
            if (matches.isEmpty())
                return false;

            final UUID playerId = matches.getFirst();
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM `" + type.tableName() + "` WHERE `uuid` = ?"))
            {
                statement.setString(1, playerId.toString());
                final boolean deleted = statement.executeUpdate() > 0;
                if (deleted)
                    punishments.get(type).remove(playerId);
                return deleted;
            }
        });
    }

    @Override
    public Optional<PunishmentRecord> getActive(final PunishmentType type, final UUID playerId)
    {
        final Map<UUID, PunishmentRecord> records = punishments.get(type);
        final PunishmentRecord record = records.get(playerId);
        if (record == null || !record.isExpired(Instant.now()))
            return Optional.ofNullable(record);
        if (records.remove(playerId, record))
            run(() -> deleteExpired(type, record)).whenComplete((ignored, failure) -> {
                if (failure != null)
                    logger.error("Could not remove expired {} for {}.", type, playerId, failure);
            });
        return Optional.empty();
    }

    public CompletableFuture<Optional<PunishmentRecord>> findActiveBan(final UUID playerId)
    {
        return supply(() -> {
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                     "SELECT `uuid`, `name`, `issuer`, `reason`, `issued`, `duration` "
                         + "FROM `bans` WHERE `uuid` = ?"))
            {
                statement.setString(1, playerId.toString());
                try (ResultSet result = statement.executeQuery())
                {
                    if (!result.next())
                        return Optional.empty();
                    final PunishmentRecord ban = fromRow(PunishmentType.BAN, result);
                    if (ban.isExpired(Instant.now()))
                    {
                        deleteExpired(PunishmentType.BAN, ban);
                        return Optional.empty();
                    }
                    return Optional.of(ban);
                }
            }
        });
    }

    private CompletableFuture<Void> loadPunishments(final PunishmentType type)
    {
        return run(() -> {
            final Map<UUID, PunishmentRecord> records = punishments.get(type);
            try (Connection connection = dataSource.getConnection();
                 Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery(
                     "SELECT `uuid`, `name`, `issuer`, `reason`, `issued`, `duration` FROM `"
                         + type.tableName() + "`"))
            {
                while (result.next())
                {
                    final PunishmentRecord record = fromRow(type, result);
                    if (record.isExpired(Instant.now()))
                        deleteExpired(type, record);
                    else
                        records.put(record.playerId(), record);
                }
            }
        });
    }

    private void deleteExpired(final PunishmentType type, final PunishmentRecord record) throws SQLException
    {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                 "DELETE FROM `" + type.tableName() + "` "
                     + "WHERE `uuid` = ? AND `issued` = ? AND `duration` = ?"))
        {
            statement.setString(1, record.playerId().toString());
            statement.setLong(2, record.issuedAtMillis());
            statement.setLong(3, record.durationMillis());
            statement.executeUpdate();
        }
    }

    private static PunishmentRecord fromRow(final PunishmentType type, final ResultSet result) throws SQLException
    {
        return new PunishmentRecord(UUID.fromString(result.getString("uuid")), type,
            result.getString("name"), result.getString("issuer"), result.getString("reason"),
            result.getLong("issued"), result.getLong("duration"));
    }

    private <T> CompletableFuture<T> supply(final SqlSupplier<T> action)
    {
        return CompletableFuture.supplyAsync(() -> {
            try
            {
                return action.get();
            }
            catch (SQLException failure)
            {
                throw new CompletionException("Nexus database operation failed.", failure);
            }
        }, executor);
    }

    private CompletableFuture<Void> run(final SqlRunnable action)
    {
        return supply(() -> {
            action.run();
            return null;
        });
    }

    @Override
    public void close()
    {
        executor.shutdown();
        dataSource.close();
    }

    @FunctionalInterface
    private interface SqlSupplier<T>
    {
        T get() throws SQLException;
    }

    @FunctionalInterface
    private interface SqlRunnable
    {
        void run() throws SQLException;
    }
}
