package fns.datura.user;

import fns.datura.Datura;
import fns.patchwork.base.Registration;
import fns.patchwork.user.User;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class UserDataListener implements Listener
{
    private final Datura plugin;
    private final Map<UUID, Long> loginTimes = new ConcurrentHashMap<>();

    public UserDataListener(final Datura plugin)
    {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerJoin(final PlayerJoinEvent event)
    {
        loadPlayer(event.getPlayer());
    }

    public void loadPlayer(final Player player)
    {
        if (Registration.getUserRegistry().fromPlayer(player) != null)
            return;
        final UUID uuid = player.getUniqueId();
        loginTimes.putIfAbsent(uuid, System.currentTimeMillis());
        SimpleUserData.load(plugin.getPlayerDataStore(), player).whenComplete((data, failure) -> {
            if (failure != null)
            {
                loginTimes.remove(uuid);
                plugin.getLogger().log(Level.SEVERE, "Could not load user data for " + player.getName(), failure);
            }
            else if (data == null)
            {
                loginTimes.remove(uuid);
            }
        });
    }

    @EventHandler
    public void onPlayerQuit(final PlayerQuitEvent event)
    {
        final UUID uuid = event.getPlayer().getUniqueId();
        final User user = Registration.getUserRegistry().getUser(event.getPlayer());
        if (user instanceof fns.datura.perms.FreedomUser freedomUser
            && freedomUser.getUserData() instanceof SimpleUserData userData)
        {
            final Long loginTime = loginTimes.remove(uuid);
            if (loginTime != null)
                userData.addPlaytime(Math.max(0L, (System.currentTimeMillis() - loginTime) / 1000L));
            userData.save();
            userData.unregister();
        }
    }
}
