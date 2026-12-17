package fns.datura.punishment;

import fns.datura.Datura;
import fns.networkdata.api.PunishmentRecord;
import fns.networkdata.api.PunishmentStore;
import fns.networkdata.api.PunishmentType;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.OfflinePlayer;

public final class PunishmentManager
{
    private final Datura plugin;
    private final PunishmentStore store;

    public PunishmentManager(final Datura plugin, final PunishmentStore store)
    {
        this.plugin = plugin;
        this.store = store;
    }

    public CompletableFuture<Void> load()
    {
        return store.initialize();
    }

    public CompletableFuture<Void> ban(final OfflinePlayer target, final CommandSender issuer, final String reason,
                                       final Duration duration)
    {
        return store.issue(target.getUniqueId(), username(target), issuer.getName(), reason, PunishmentType.BAN,
                durationMillis(duration))
            .thenCompose(punishment -> executeOnMainThread(() -> {
                final var online = Bukkit.getPlayer(target.getUniqueId());
                if (online != null)
                    online.kick(Component.text(punishment.message()));
            }));
    }

    public CompletableFuture<Void> mute(final OfflinePlayer target, final CommandSender issuer, final String reason,
                                        final Duration duration)
    {
        return store.issue(target.getUniqueId(), username(target), issuer.getName(), reason, PunishmentType.MUTE,
                durationMillis(duration))
            .thenCompose(punishment -> executeOnMainThread(() -> {
                final var online = Bukkit.getPlayer(target.getUniqueId());
                if (online != null)
                    online.sendMessage(Component.text(punishment.message()));
            }));
    }

    public CompletableFuture<Boolean> unban(final String target)
    {
        return store.revokeByName(PunishmentType.BAN, target);
    }

    public CompletableFuture<Boolean> unmute(final String target)
    {
        return store.revokeByName(PunishmentType.MUTE, target);
    }

    public Optional<PunishmentRecord> getBan(final UUID uuid)
    {
        return store.getActive(PunishmentType.BAN, uuid);
    }

    public Optional<PunishmentRecord> getMute(final UUID uuid)
    {
        return store.getActive(PunishmentType.MUTE, uuid);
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

    private static long durationMillis(final Duration duration)
    {
        if (duration == null)
            return PunishmentRecord.PERMANENT;
        final long millis = duration.toMillis();
        if (millis <= 0)
            throw new IllegalArgumentException("Punishment duration must be positive.");
        return millis;
    }

    private static String username(final OfflinePlayer player)
    {
        final String username = player.getName();
        return username == null ? player.getUniqueId().toString() : username;
    }
}
