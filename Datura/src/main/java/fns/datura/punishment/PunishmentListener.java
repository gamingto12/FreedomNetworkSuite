package fns.datura.punishment;

import fns.datura.Datura;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

public final class PunishmentListener implements Listener
{
    private final Datura plugin;
    private final PunishmentManager punishments;

    public PunishmentListener(final Datura plugin, final PunishmentManager punishments)
    {
        this.plugin = plugin;
        this.punishments = punishments;
    }

    @EventHandler
    public void onPlayerLogin(final AsyncPlayerPreLoginEvent event)
    {
        punishments.getBan(event.getPlayerProfile().getId())
            .ifPresent(ban -> event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED,
                                             Component.text(ban.message("Banned"))));
    }

    @EventHandler
    public void onAsyncChat(final AsyncChatEvent event)
    {
        punishments.getMute(event.getPlayer().getUniqueId()).ifPresent(mute -> {
            event.setCancelled(true);
            final var player = event.getPlayer();
            Bukkit.getScheduler().runTask(plugin, () ->
                player.sendMessage(Component.text(mute.message("Muted"))));
        });
    }
}
