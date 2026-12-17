package fns.patchwork.service;

import java.util.concurrent.Executor;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.ApiStatus;

public final class TaskSubscription<T extends Task>
{
    private final T task;
    private final JavaPlugin plugin;
    private final boolean async;
    private final long delay;
    private final long period;
    private final Executor executor;
    private BukkitTask scheduledTask;

    @ApiStatus.Internal
    public TaskSubscription(final JavaPlugin plugin, final T task, final boolean async)
    {
        this.plugin = plugin;
        this.task = task;
        this.async = async;
        this.delay = Math.max(0L, task.getDelay());
        this.period = task.isRepeating() ? task.getInterval() : 0L;
        this.executor = runnable -> {
            synchronized (this)
            {
                if (scheduledTask != null && isActive())
                    throw new IllegalStateException("This task is already running.");
                scheduledTask = schedule(runnable);
            }
        };
    }

    private BukkitTask schedule(final Runnable runnable)
    {
        if (period > 0L)
        {
            return async
                ? Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, runnable, delay, period)
                : Bukkit.getScheduler().runTaskTimer(plugin, runnable, delay, period);
        }
        if (delay > 0L)
        {
            return async
                ? Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, runnable, delay)
                : Bukkit.getScheduler().runTaskLater(plugin, runnable, delay);
        }
        return async
            ? Bukkit.getScheduler().runTaskAsynchronously(plugin, runnable)
            : Bukkit.getScheduler().runTask(plugin, runnable);
    }

    private BukkitTask scheduleTask()
    {
        if (period > 0L)
        {
            return async
                ? task.runTaskTimerAsynchronously(plugin, delay, period)
                : task.runTaskTimer(plugin, delay, period);
        }
        if (delay > 0L)
        {
            return async
                ? task.runTaskLaterAsynchronously(plugin, delay)
                : task.runTaskLater(plugin, delay);
        }
        return async ? task.runTaskAsynchronously(plugin) : task.runTask(plugin);
    }

    public synchronized void start()
    {
        if (scheduledTask != null)
        {
            if (isActive())
                return;
            throw new IllegalStateException("A TaskSubscription can only be started once.");
        }
        scheduledTask = scheduleTask();
    }

    public synchronized void stop()
    {
        if (scheduledTask != null && !scheduledTask.isCancelled())
            scheduledTask.cancel();
    }

    public int getTaskId()
    {
        return scheduledTask == null ? -1 : scheduledTask.getTaskId();
    }

    public T getTask()
    {
        return task;
    }

    public boolean isAsync()
    {
        return async;
    }

    public Executor getExecutor()
    {
        return executor;
    }

    public synchronized boolean isActive()
    {
        return scheduledTask != null
            && !scheduledTask.isCancelled()
            && (Bukkit.getScheduler().isQueued(scheduledTask.getTaskId())
                || Bukkit.getScheduler().isCurrentlyRunning(scheduledTask.getTaskId()));
    }
}
