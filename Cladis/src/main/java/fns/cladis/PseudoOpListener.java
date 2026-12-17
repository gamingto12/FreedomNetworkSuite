package fns.cladis;

import java.util.UUID;
import java.util.logging.Level;

import fns.patchwork.utils.logging.FNS4J;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public final class PseudoOpListener implements Listener
{
    private final Cladis plugin;
    private final LuckPermsLink luckPermsLink;

    public PseudoOpListener(final Cladis plugin, final LuckPermsLink luckPermsLink)
    {
        this.plugin = plugin;
        this.luckPermsLink = luckPermsLink;
    }

    @EventHandler
    public void onPlayerJoin(final PlayerJoinEvent event)
    {
        ensurePseudoOp(event.getPlayer().getUniqueId());
    }

    public void ensurePseudoOp(final UUID uuid)
    {
        luckPermsLink.ensurePseudoOp(uuid).whenComplete((ignored, failure) -> {
            if (failure != null)
                FNS4J.getLogger("Cladis").error("Could not grant psuedo-op permissions to " + uuid);
        });
    }
}
