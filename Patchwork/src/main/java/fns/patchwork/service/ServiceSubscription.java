package fns.patchwork.service;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

public final class ServiceSubscription<T extends Service>
{
    private final T service;
    private final JavaPlugin plugin;
    private final boolean async;
    private final long interval;
    private BukkitTask scheduledTask;

    @ApiStatus.Internal
    public ServiceSubscription(@NotNull final JavaPlugin plugin, @NotNull final T service)
    {
        this(plugin, service, 1L, false);
    }

    @ApiStatus.Internal
    public ServiceSubscription(@NotNull final JavaPlugin plugin, @NotNull final T service, final boolean async)
    {
        this(plugin, service, 1L, async);
    }

    @ApiStatus.Internal
    public ServiceSubscription(@NotNull final JavaPlugin plugin, @NotNull final T service, final long interval)
    {
        this(plugin, service, interval, false);
    }

    @ApiStatus.Internal
    public ServiceSubscription(@NotNull final JavaPlugin plugin, @NotNull final T service,
                               final long interval, final boolean async)
    {
        if (interval < 1L)
            throw new IllegalArgumentException("Service interval must be at least one tick.");
        this.plugin = plugin;
        this.service = service;
        this.interval = interval;
        this.async = async;
    }

    public synchronized void start()
    {
        if (isActive())
            return;

        final Runnable task = service::tick;
        scheduledTask = async
            ? Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, task, 0L, interval)
            : Bukkit.getScheduler().runTaskTimer(plugin, task, 0L, interval);
    }

    public synchronized void stop()
    {
        if (scheduledTask != null && !scheduledTask.isCancelled())
            scheduledTask.cancel();
    }

    public int getServiceId()
    {
        return scheduledTask == null ? -1 : scheduledTask.getTaskId();
    }

    @NotNull
    public T getService()
    {
        return service;
    }

    public boolean isAsync()
    {
        return async;
    }

    public synchronized boolean isActive()
    {
        return scheduledTask != null
            && !scheduledTask.isCancelled()
            && (Bukkit.getScheduler().isQueued(scheduledTask.getTaskId())
                || Bukkit.getScheduler().isCurrentlyRunning(scheduledTask.getTaskId()));
    }
}
