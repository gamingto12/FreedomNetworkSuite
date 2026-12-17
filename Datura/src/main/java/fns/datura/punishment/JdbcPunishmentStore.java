package fns.datura.punishment;

import fns.networkdata.api.PunishmentRecord;
import fns.networkdata.api.PunishmentStore;
import fns.networkdata.api.PunishmentType;
import fns.patchwork.sql.SQL;
import fns.patchwork.sql.SQLResult;
import fns.patchwork.utils.logging.FNS4J;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public final class JdbcPunishmentStore implements PunishmentStore
{
    private final SQL sql;
    private final Map<PunishmentType, Map<UUID, PunishmentRecord>> punishments =
        new EnumMap<>(PunishmentType.class);

    public JdbcPunishmentStore(final SQL sql)
    {
        this.sql = sql;
        for (final PunishmentType type : PunishmentType.values())
            punishments.put(type, new ConcurrentHashMap<>());
    }

    @Override
    public CompletableFuture<Void> initialize()
    {
        final CompletableFuture<?>[] loads = new CompletableFuture<?>[PunishmentType.values().length];
        int index = 0;
        for (final PunishmentType type : PunishmentType.values())
            loads[index++] = load(type);
        return CompletableFuture.allOf(loads);
    }

    @Override
    public CompletableFuture<PunishmentRecord> issue(final UUID playerId, final String username,
                                                      final String issuer, final String reason,
                                                      final PunishmentType type, final long durationMillis)
    {
        final long issuedAt = System.currentTimeMillis();
        final PunishmentRecord punishment = new PunishmentRecord(
            playerId, type, username, issuer,
            reason == null || reason.isBlank() ? "No reason specified." : reason,
            issuedAt, durationMillis);
        return sql.executeUpsert(type.tableName(), "uuid",
                new String[] {"uuid", "name", "issuer", "reason", "issued", "duration"},
                playerId.toString(), username, issuer, punishment.reason(), issuedAt, durationMillis)
            .thenApply(ignored -> {
                punishments.get(type).put(playerId, punishment);
                return punishment;
            });
    }

    @Override
    public CompletableFuture<Boolean> revokeByName(final PunishmentType type, final String usernameOrUuid)
    {
        return sql.executeQuery(
                "SELECT uuid FROM `" + type.tableName() + "` WHERE uuid = ? OR LOWER(name) = LOWER(?)",
                usernameOrUuid, usernameOrUuid)
            .thenCompose(result -> {
                if (!result.hasNext())
                    return CompletableFuture.completedFuture(false);
                if (result.rowCount() > 1)
                    return CompletableFuture.failedFuture(
                        new IllegalArgumentException("Multiple matching users; revoke by UUID instead."));

                final UUID playerId = UUID.fromString(result.getString(1, "uuid"));
                return sql.executeUpdate("DELETE FROM `" + type.tableName() + "` WHERE uuid = ?",
                    playerId.toString()).thenApply(deleted -> {
                        punishments.get(type).remove(playerId);
                        return deleted > 0;
                    });
            });
    }

    @Override
    public Optional<PunishmentRecord> getActive(final PunishmentType type, final UUID playerId)
    {
        final Map<UUID, PunishmentRecord> cache = punishments.get(type);
        final PunishmentRecord record = cache.get(playerId);
        if (record == null)
            return Optional.empty();
        if (!record.isExpired(Instant.now()))
            return Optional.of(record);

        cache.remove(playerId, record);
        sql.executeUpdate("DELETE FROM `" + type.tableName() + "` WHERE uuid = ? AND issued = ? AND duration = ?",
            playerId.toString(), record.issuedAtMillis(), record.durationMillis())
            .whenComplete((ignored, failure) -> {
                if (failure != null)
                {
                    FNS4J.getLogger("Datura").error("Could not remove expired punishment for " + playerId + ".");
                    FNS4J.getLogger("Datura").error(failure);
                }
            });
        return Optional.empty();
    }

    private CompletableFuture<Void> load(final PunishmentType type)
    {
        return sql.executeQuery("SELECT uuid, name, issuer, reason, issued, duration FROM `" + type.tableName() + "`")
            .thenCompose(result -> {
                final CompletableFuture<?>[] expired = new CompletableFuture<?>[result.rowCount()];
                final Map<UUID, PunishmentRecord> cache = punishments.get(type);
                for (int row = 1; row <= result.rowCount(); row++)
                {
                    final PunishmentRecord record = fromRow(type, result, row);
                    if (record.isExpired(Instant.now()))
                    {
                        expired[row - 1] = sql.executeUpdate(
                            "DELETE FROM `" + type.tableName() + "` WHERE uuid = ? AND issued = ? AND duration = ?",
                            record.playerId().toString(), record.issuedAtMillis(), record.durationMillis());
                    }
                    else
                    {
                        cache.put(record.playerId(), record);
                        expired[row - 1] = CompletableFuture.completedFuture(null);
                    }
                }
                return CompletableFuture.allOf(expired);
            });
    }

    private static PunishmentRecord fromRow(final PunishmentType type, final SQLResult result, final int row)
    {
        return new PunishmentRecord(
            UUID.fromString(result.getString(row, "uuid")),
            type,
            result.getString(row, "name"),
            result.getString(row, "issuer"),
            result.getString(row, "reason"),
            number(result.getValue(row, "issued"), 0L),
            number(result.getValue(row, "duration"), PunishmentRecord.PERMANENT));
    }

    private static long number(final Object value, final long fallback)
    {
        return value instanceof Number number ? number.longValue() : fallback;
    }
}
