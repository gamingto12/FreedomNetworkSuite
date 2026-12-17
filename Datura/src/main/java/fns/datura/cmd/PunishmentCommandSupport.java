package fns.datura.cmd;

import fns.datura.Datura;
import fns.datura.punishment.PunishmentDuration;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.logging.Level;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;

final class PunishmentCommandSupport
{
    private PunishmentCommandSupport()
    {
        throw new AssertionError();
    }

    static <T> void respond(final Datura plugin, final CommandSender sender, final CompletableFuture<T> operation,
                            final Function<T, String> response)
    {
        operation.whenComplete((result, failure) ->
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (failure != null)
                {
                    plugin.getLogger().log(Level.SEVERE, "Punishment command database operation failed.", failure);
                    sender.sendPlainMessage("The punishment could not be saved. Check the server log.");
                    return;
                }

                sender.sendPlainMessage(response.apply(result));
            }));
    }

    static ParsedDurationAndReason parseDurationAndReason(final String input)
    {
        final String[] parts = input.trim().split("\\s+", 2);
        final Duration duration = PunishmentDuration.parse(parts[0]);
        final String reason = parts.length == 1 ? "No reason specified." : parts[1];
        return new ParsedDurationAndReason(duration, reason);
    }

    static String nameOf(final OfflinePlayer player)
    {
        return player.getName() == null ? player.getUniqueId().toString() : player.getName();
    }

    record ParsedDurationAndReason(Duration duration, String reason)
    {
    }
}
