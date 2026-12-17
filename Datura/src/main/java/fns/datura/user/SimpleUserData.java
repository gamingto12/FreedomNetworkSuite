package fns.datura.user;

import fns.datura.Datura;
import fns.datura.event.UserDataUpdateEvent;
import fns.datura.perms.FreedomUser;
import fns.patchwork.base.Patchwork;
import fns.patchwork.base.Registration;
import fns.patchwork.base.Shortcuts;
import fns.patchwork.display.adminchat.AdminChatFormat;
import fns.patchwork.permissible.Group;
import fns.patchwork.sql.SQL;
import fns.patchwork.user.User;
import fns.patchwork.user.UserData;
import fns.patchwork.utils.logging.FNS4J;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class SimpleUserData implements UserData
{
    private final UUID uuid;
    private final String username;
    private final User user;
    private final UserDataUpdateEvent event = new UserDataUpdateEvent(this);
    private final AtomicLong balance;
    private String groupName;
    private Group group;
    private long playtime;
    private boolean canInteract;
    private boolean transactionsFrozen;
    private boolean hasCustomACFormat;
    private String customACFormat;
    private CompletableFuture<Boolean> pendingSave = CompletableFuture.completedFuture(true);

    public SimpleUserData(final Player player)
    {
        this(player, player.getName(), null, 0L, true, 0L, false, AdminChatFormat.DEFAULT.serialize(), null);
    }

    private SimpleUserData(final Player player, final String username, final Group group, final long playtime,
                           final boolean canInteract, final long balance, final boolean transactionsFrozen,
                           final String customACFormat, final String groupName)
    {
        this.uuid = player.getUniqueId();
        this.username = username;
        this.group = group;
        this.groupName = groupName;
        this.playtime = playtime;
        this.canInteract = canInteract;
        this.balance = new AtomicLong(balance);
        this.transactionsFrozen = transactionsFrozen;
        setCustomACFormatValue(customACFormat);
        this.user = new FreedomUser(player, this);

        Shortcuts.provideModule(Patchwork.class).getEventBus().addEvent(event);
        Registration.getUserRegistry().registerUserData(user, this);
    }

    public static CompletableFuture<SimpleUserData> fromSQL(final SQL sql, final Player player)
    {
        final String uuid = player.getUniqueId().toString();
        return sql.executeQuery("SELECT * FROM users WHERE uuid = ?", uuid)
            .thenApplyAsync(result -> {
                if (!player.isOnline())
                    return null;
                if (!result.hasNext())
                {
                    final SimpleUserData data = new SimpleUserData(player);
                    data.save();
                    return data;
                }

                final String storedGroupName = result.getString("player_group");
                final Group group = storedGroupName == null
                    ? null
                    : Registration.getGroupRegistry().getGroup(storedGroupName);
                final Object customFormatValue = result.getValue(1, "custom_ac_format");
                final String customFormat = customFormatValue instanceof String value
                    ? value
                    : AdminChatFormat.DEFAULT.serialize();

                return new SimpleUserData(player,
                                           player.getName(),
                                           group,
                                           result.getLong("playtime"),
                                           result.getBoolean("can_interact"),
                                           result.getLong("balance"),
                                           result.getBoolean("transactions_frozen"),
                                           customFormat,
                                           storedGroupName);
            }, Shortcuts.provideModule(Patchwork.class).getExecutor().getSync());
    }

    public synchronized CompletableFuture<Boolean> save()
    {
        final SQL sql = Shortcuts.provideModule(Datura.class).getSQL();
        final Object[] values = {
            uuid.toString(), username, groupName, playtime, canInteract, balance.get(), transactionsFrozen,
            customACFormat
        };
        pendingSave = pendingSave.handle((ignored, failure) -> true)
            .thenCompose(ignored -> sql.executeUpdate("""
            INSERT INTO users
                (uuid, username, player_group, playtime, can_interact, balance, transactions_frozen, custom_ac_format)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE
                username = VALUES(username),
                player_group = VALUES(player_group),
                playtime = VALUES(playtime),
                can_interact = VALUES(can_interact),
                balance = VALUES(balance),
                transactions_frozen = VALUES(transactions_frozen),
                custom_ac_format = VALUES(custom_ac_format)
            """, values).thenApply(updatedRows -> true))
            .whenComplete((ignored, failure) -> {
                if (failure != null)
                {
                    FNS4J.getLogger("Datura").error("Could not save user data for " + uuid + ".");
                    FNS4J.getLogger("Datura").error(failure);
                }
            });
        return pendingSave;
    }

    public void unregister()
    {
        Shortcuts.provideModule(Patchwork.class).getEventBus().removeEvent(event);
        Registration.getUserRegistry().unregisterUserData(user);
    }

    private void changed()
    {
        event.ping();
        save();
    }

    @Override
    public @NotNull UUID getUniqueId()
    {
        return uuid;
    }

    @Override
    public String getUsername()
    {
        return username;
    }

    @Override
    public User getUser()
    {
        return user;
    }

    @Override
    public @Nullable Group getGroup()
    {
        return group;
    }

    @Override
    public void setGroup(@Nullable final Group group)
    {
        this.group = group;
        this.groupName = group == null
            ? null
            : fns.patchwork.kyori.PlainTextWrapper.toPlainText(group.getName());
        changed();
    }

    @Override
    public long getPlaytime()
    {
        return playtime;
    }

    @Override
    public void setPlaytime(final long playtime)
    {
        this.playtime = playtime;
        changed();
    }

    @Override
    public void addPlaytime(final long playtime)
    {
        this.playtime += playtime;
        changed();
    }

    @Override
    public void resetPlaytime()
    {
        this.playtime = 0L;
        changed();
    }

    @Override
    public boolean canInteract()
    {
        return canInteract;
    }

    @Override
    public void setInteractionState(final boolean canInteract)
    {
        this.canInteract = canInteract;
        changed();
    }

    @Override
    public boolean areTransactionsFrozen()
    {
        return transactionsFrozen;
    }

    @Override
    public long getBalance()
    {
        return balance.get();
    }

    @Override
    public void setBalance(final long newBalance)
    {
        balance.set(newBalance);
        changed();
    }

    @Override
    public long addToBalance(final long amount)
    {
        final long newBalance = balance.addAndGet(amount);
        changed();
        return newBalance;
    }

    @Override
    public long removeFromBalance(final long amount)
    {
        final long newBalance = balance.addAndGet(-amount);
        changed();
        return newBalance;
    }

    @Override
    public boolean hasCustomACFormat()
    {
        return hasCustomACFormat;
    }

    @Override
    public AdminChatFormat getCustomACFormat()
    {
        return AdminChatFormat.deserialize(customACFormat);
    }

    @Override
    public void setCustomACFormat(final String format)
    {
        setCustomACFormatValue(format);
        changed();
    }

    private void setCustomACFormatValue(final String format)
    {
        this.customACFormat = format;
        this.hasCustomACFormat = !format.equals(AdminChatFormat.DEFAULT.serialize());
    }
}
