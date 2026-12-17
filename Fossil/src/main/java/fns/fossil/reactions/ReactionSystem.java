package fns.fossil.reactions;

import fns.fossil.Fossil;
import fns.patchwork.base.Registration;
import fns.patchwork.user.User;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.scheduler.BukkitTask;

public final class ReactionSystem implements Listener
{
    private static final long START_INTERVAL_TICKS = Duration.ofMinutes(15).toSeconds() * 20L;

    private final Fossil plugin;
    private volatile CopyCatReaction activeReaction;
    private volatile AtomicBoolean reactionClaimed;
    private BukkitTask timerTask;

    private ReactionSystem(final Fossil plugin)
    {
        this.plugin = plugin;
    }

    public static void start(final Fossil plugin)
    {
        final ReactionSystem system = new ReactionSystem(plugin);
        Bukkit.getPluginManager().registerEvents(system, plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, system::startCopyCat, 0L, START_INTERVAL_TICKS);
    }

    private void startCopyCat()
    {
        stopActiveReaction();

        final CopyCatReaction reaction = new CopyCatReaction(25L);
        reactionClaimed = new AtomicBoolean();
        activeReaction = reaction;
        Bukkit.getOnlinePlayers().forEach(reaction::display);
        Bukkit.broadcast(Component.text("Copy the code shown in the boss bar to earn "
            + reaction.getReward() + " coins.", NamedTextColor.YELLOW));

        timerTask = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (activeReaction != reaction)
                return;
            if (reaction.isComplete())
            {
                stopActiveReaction();
                Bukkit.broadcast(Component.text("The chat reaction has expired.", NamedTextColor.RED));
                return;
            }
            reaction.runTimer();
            if (reaction.isComplete())
            {
                stopActiveReaction();
                Bukkit.broadcast(Component.text("The chat reaction has expired.", NamedTextColor.RED));
            }
        }, 0L, 20L);
    }

    @EventHandler
    public void onPlayerChat(final AsyncChatEvent event)
    {
        final CopyCatReaction reaction = activeReaction;
        final AtomicBoolean claimed = reactionClaimed;
        if (reaction == null || claimed == null || claimed.get()
            || !PlainTextComponentSerializer.plainText().serialize(event.message())
                .equals(PlainTextComponentSerializer.plainText().serialize(reaction.getReactionMessage())))
            return;

        if (!claimed.compareAndSet(false, true))
            return;

        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (activeReaction != reaction)
                return;
            final User user = Registration.getUserRegistry().getUser(event.getPlayer());
            if (user == null)
            {
                claimed.set(false);
                return;
            }

            reaction.onReact(user);
            Bukkit.broadcast(Component.text(event.getPlayer().getName() + " won the chat reaction and earned "
                + reaction.getReward() + " coins.", NamedTextColor.GREEN));
            stopActiveReaction();
        });
    }

    private void stopActiveReaction()
    {
        if (timerTask != null)
        {
            timerTask.cancel();
            timerTask = null;
        }
        if (activeReaction != null)
        {
            Bukkit.getOnlinePlayers().forEach(activeReaction::hide);
            activeReaction = null;
        }
    }
}
