package fns.datura.punishment;

import fns.datura.Datura;
import fns.patchwork.sql.SQLResult;
import fns.patchwork.utils.logging.FNS4J;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.OfflinePlayer;

public final class PunishmentManager
{
    private final Datura plugin;
    private final Map<UUID, Punishment> bans = new ConcurrentHashMap<>();
    private final Map<UUID, Punishment> mutes = new ConcurrentHashMap<>();

    public PunishmentManager(final Datura plugin)
    {
        this.plugin = plugin;
    }

    public CompletableFuture<Void> load()
    {
        return CompletableFuture.allOf(loadTable("bans", bans), loadTable("mutes", mutes));
    }

    public CompletableFuture<Void> ban(final OfflinePlayer target, final CommandSender issuer, final String reason,
                                       final Duration duration)
    {
        return issue("bans", bans, target, issuer, reason, duration).thenCompose(ignored ->
            executeOnMainThread(() -> {
                final Punishment current = bans.get(target.getUniqueId());
                final var online = Bukkit.getPlayer(target.getUniqueId());
                if (online != null && current != null)
                    online.kick(Component.text(current.message("Banned")));
            }));
    }

    public CompletableFuture<Void> mute(final OfflinePlayer target, final CommandSender issuer, final String reason,
                                        final Duration duration)
    {
        return issue("mutes", mutes, target, issuer, reason, duration).thenCompose(punishment ->
            executeOnMainThread(() -> {
                final var online = Bukkit.getPlayer(target.getUniqueId());
                if (online != null)
                    online.sendMessage(Component.text(punishment.message("Muted")));
            }));
    }

    public CompletableFuture<Boolean> unban(final String target)
    {
        return remove("bans", bans, target);
    }

    public CompletableFuture<Boolean> unmute(final String target)
    {
        return remove("mutes", mutes, target);
    }

    public Optional<Punishment> getBan(final UUID uuid)
    {
        return getActive("bans", bans, uuid);
    }

    public Optional<Punishment> getMute(final UUID uuid)
    {
        return getActive("mutes", mutes, uuid);
    }

    private CompletableFuture<Void> loadTable(final String table, final Map<UUID, Punishment> cache)
    {
        return plugin.getSQL().executeQuery("SELECT uuid, name, issuer, reason, issued, duration FROM `" + table + "`")
            .thenCompose(result -> {
                final CompletableFuture<?>[] expiredRows = new CompletableFuture<?>[result.rowCount()];
                for (int row = 1; row <= result.rowCount(); row++)
                {
                    final Punishment punishment = fromRow(result, row);
                    if (punishment.isExpired(Instant.now()))
                    {
                        expiredRows[row - 1] = plugin.getSQL().executeUpdate(
                            "DELETE FROM `" + table + "` WHERE uuid = ? AND issued = ? AND duration = ?",
                            punishment.uuid().toString(), punishment.issuedMillis(), punishment.durationMillis());
                    }
                    else
                    {
                        cache.put(punishment.uuid(), punishment);
                        expiredRows[row - 1] = CompletableFuture.completedFuture(null);
                    }
                }
                return CompletableFuture.allOf(expiredRows);
            });
    }

    private CompletableFuture<Punishment> issue(final String table, final Map<UUID, Punishment> cache,
                                                 final OfflinePlayer target, final CommandSender issuer, final String reason,
                                                 final Duration duration)
    {
        final long issued = System.currentTimeMillis();
        final long durationMillis = duration == null ? -1L : duration.toMillis();
        if (durationMillis == 0 || durationMillis < -1)
            throw new IllegalArgumentException("Punishment duration must be positive or permanent.");

        final Punishment punishment = new Punishment(
            target.getUniqueId(),
            target.getName() == null ? "Unknown" : target.getName(),
            issuer.getName(),
            reason == null || reason.isBlank() ? "No reason specified." : reason,
            issued,
            durationMillis);

        return plugin.getSQL().executeUpdate("""
            INSERT INTO %s (uuid, name, issuer, reason, issued, duration)
            VALUES (?, ?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE
                name = VALUES(name),
                issuer = VALUES(issuer),
                reason = VALUES(reason),
                issued = VALUES(issued),
                duration = VALUES(duration)
            """.formatted("`" + table + "`"),
                punishment.uuid().toString(), punishment.username(), punishment.issuer(), punishment.reason(),
                punishment.issuedMillis(), punishment.durationMillis())
            .thenApply(ignored -> {
                cache.put(punishment.uuid(), punishment);
                return punishment;
            });
    }

    private CompletableFuture<Boolean> remove(final String table, final Map<UUID, Punishment> cache,
                                              final String target)
    {
        return plugin.getSQL().executeQuery(
                "SELECT uuid FROM `" + table + "` WHERE uuid = ? OR LOWER(name) = LOWER(?)", target, target)
            .thenCompose(result -> {
                if (!result.hasNext())
                    return CompletableFuture.completedFuture(false);
                if (result.rowCount() > 1)
                    return CompletableFuture.failedFuture(
                        new IllegalArgumentException("Multiple matching users; unpunish by UUID instead."));

                final UUID uuid = UUID.fromString(result.getString("uuid"));
                return plugin.getSQL().executeUpdate("DELETE FROM `" + table + "` WHERE uuid = ?", uuid.toString())
                    .thenApply(deleted -> {
                        cache.remove(uuid);
                        return deleted > 0;
                    });
            });
    }

    private Optional<Punishment> getActive(final String table, final Map<UUID, Punishment> cache, final UUID uuid)
    {
        final Punishment punishment = cache.get(uuid);
        if (punishment == null)
            return Optional.empty();
        if (!punishment.isExpired(Instant.now()))
            return Optional.of(punishment);

        cache.remove(uuid, punishment);
        plugin.getSQL().executeUpdate(
            "DELETE FROM `" + table + "` WHERE uuid = ? AND issued = ? AND duration = ?",
            uuid.toString(), punishment.issuedMillis(), punishment.durationMillis())
            .whenComplete((ignored, failure) -> {
                if (failure != null)
                {
                    FNS4J.getLogger("Datura").error("Could not remove expired punishment for " + uuid + ".");
                    FNS4J.getLogger("Datura").error(failure);
                }
            });
        return Optional.empty();
    }

    private CompletableFuture<Void> executeOnMainThread(final Runnable action)
    {
        final CompletableFuture<Void> result = new CompletableFuture<>();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            try
            {
                action.run();
                result.complete(null);
            }
            catch (RuntimeException failure)
            {
                result.completeExceptionally(failure);
            }
        });
        return result;
    }

    private static Punishment fromRow(final SQLResult result, final int row)
    {
        final Object issuedValue = result.getValue(row, "issued");
        final Object durationValue = result.getValue(row, "duration");
        return new Punishment(
            UUID.fromString(result.getString(row, "uuid")),
            result.getString(row, "name"),
            result.getString(row, "issuer"),
            result.getString(row, "reason"),
            issuedValue instanceof Number issued ? issued.longValue() : 0L,
            durationValue instanceof Number duration ? duration.longValue() : -1L);
    }

    public record Punishment(UUID uuid, String username, String issuer, String reason,
                             long issuedMillis, long durationMillis)
    {
        public boolean isExpired(final Instant now)
        {
            if (durationMillis <= 0)
                return false;
            final long expiresAt = issuedMillis > Long.MAX_VALUE - durationMillis
                ? Long.MAX_VALUE
                : issuedMillis + durationMillis;
            return now.toEpochMilli() >= expiresAt;
        }

        public String message(final String type)
        {
            if (durationMillis <= 0)
                return type + ": " + reason + "\nIssued by: " + issuer;
            final long expiresAt = issuedMillis > Long.MAX_VALUE - durationMillis
                ? Long.MAX_VALUE
                : issuedMillis + durationMillis;
            return type + " until " + Instant.ofEpochMilli(expiresAt)
                + ": " + reason + "\nIssued by: " + issuer;
        }
    }
}
