package fns.datura.report;

import fns.datura.Datura;
import fns.patchwork.sql.SQLResult;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class ReportManager
{
    private static final long REPORT_COOLDOWN_MILLIS = 30_000L;
    private static final int MAX_REASON_LENGTH = 500;

    private final Datura plugin;
    private final ConcurrentMap<UUID, Long> lastReportTimes = new ConcurrentHashMap<>();

    public ReportManager(final Datura plugin)
    {
        this.plugin = plugin;
    }

    public CompletableFuture<Long> submit(final Player reporter, final Player target, final String reason)
    {
        if (reason == null)
            return CompletableFuture.failedFuture(new IllegalArgumentException("A report reason is required."));
        final String normalizedReason = reason.trim();
        if (reporter.getUniqueId().equals(target.getUniqueId()))
            return CompletableFuture.failedFuture(new IllegalArgumentException("You cannot report yourself."));
        if (normalizedReason.isEmpty())
            return CompletableFuture.failedFuture(new IllegalArgumentException("A report reason is required."));
        if (normalizedReason.length() > MAX_REASON_LENGTH)
            return CompletableFuture.failedFuture(
                new IllegalArgumentException("Report reasons must be 500 characters or fewer."));

        final long now = System.currentTimeMillis();
        synchronized (lastReportTimes)
        {
            final Long previous = lastReportTimes.get(reporter.getUniqueId());
            if (previous != null && now - previous < REPORT_COOLDOWN_MILLIS)
            {
                final long seconds = (REPORT_COOLDOWN_MILLIS - (now - previous) + 999) / 1000;
                return CompletableFuture.failedFuture(
                    new IllegalStateException("Please wait " + seconds + " seconds before reporting again."));
            }
            lastReportTimes.put(reporter.getUniqueId(), now);
        }

        return plugin.getSQL().executeInsert("""
            INSERT INTO reports
                (reporter_uuid, reporter_name, target_uuid, target_name, reason, created, status)
            VALUES (?, ?, ?, ?, ?, ?, 'OPEN')
            """,
            reporter.getUniqueId().toString(), reporter.getName(),
            target.getUniqueId().toString(), target.getName(),
            normalizedReason, now)
            .thenCompose(id -> notifyStaff(id, reporter.getName(), target.getName(), normalizedReason)
                .thenApply(ignored -> id))
            .whenComplete((ignored, failure) -> {
                if (failure != null)
                    lastReportTimes.remove(reporter.getUniqueId(), now);
            });
    }

    public CompletableFuture<List<Report>> listOpen()
    {
        return plugin.getSQL().executeQuery("""
            SELECT id, reporter_name, target_name, reason, created, status, handled_by, resolution, resolved
            FROM reports
            WHERE status = 'OPEN'
            ORDER BY created ASC
            LIMIT 20
            """).thenApply(result -> {
                final List<Report> reports = new ArrayList<>();
                for (int row = 1; row <= result.rowCount(); row++)
                    reports.add(fromRow(result, row));
                return List.copyOf(reports);
            });
    }

    public CompletableFuture<Optional<Report>> get(final long id)
    {
        return plugin.getSQL().executeQuery("""
            SELECT id, reporter_name, target_name, reason, created, status, handled_by, resolution, resolved
            FROM reports
            WHERE id = ?
            """, id).thenApply(result -> result.hasNext()
                ? Optional.of(fromRow(result, 1))
                : Optional.empty());
    }

    public CompletableFuture<Boolean> resolve(final long id, final String staffName, final String note)
    {
        return plugin.getSQL().executeUpdate("""
            UPDATE reports
            SET status = 'RESOLVED', handled_by = ?, resolution = ?, resolved = ?
            WHERE id = ? AND status = 'OPEN'
            """, staffName, note, System.currentTimeMillis(), id).thenApply(updated -> updated > 0);
    }

    private CompletableFuture<Void> notifyStaff(final long id, final String reporter, final String target,
                                                final String reason)
    {
        final CompletableFuture<Void> result = new CompletableFuture<>();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            try
            {
                final Component message = Component.text("[Report #" + id + "] " + reporter + " reported "
                    + target + ": " + reason + " — use /reports view " + id);
                for (final Player player : Bukkit.getOnlinePlayers())
                {
                    if (player.hasPermission("datura.reports.staff"))
                        player.sendMessage(message);
                }
                result.complete(null);
            }
            catch (RuntimeException failure)
            {
                result.completeExceptionally(failure);
            }
        });
        return result;
    }

    private static Report fromRow(final SQLResult result, final int row)
    {
        final Object resolvedValue = result.getValue(row, "resolved");
        return new Report(
            result.getLong(row, "id"),
            result.getString(row, "reporter_name"),
            result.getString(row, "target_name"),
            result.getString(row, "reason"),
            result.getLong(row, "created"),
            result.getString(row, "status"),
            result.getString(row, "handled_by"),
            result.getString(row, "resolution"),
            resolvedValue instanceof Number resolved ? resolved.longValue() : null);
    }

    public record Report(long id, String reporter, String target, String reason, long createdMillis,
                         String status, String handledBy, String resolution, Long resolvedMillis)
    {
        public String summary()
        {
            return "#" + id + " " + reporter + " -> " + target + ": " + reason;
        }

        public String details()
        {
            final String details = summary() + "\nStatus: " + status
                + "\nSubmitted: " + Instant.ofEpochMilli(createdMillis);
            if (handledBy == null)
                return details;
            return details + "\nResolved by: " + handledBy
                + (resolution == null || resolution.isBlank() ? "" : "\nResolution: " + resolution)
                + (resolvedMillis == null ? "" : "\nResolved: " + Instant.ofEpochMilli(resolvedMillis));
        }
    }
}
