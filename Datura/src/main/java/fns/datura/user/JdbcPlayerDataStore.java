package fns.datura.user;

import fns.patchwork.sql.SQL;
import fns.patchwork.sql.SQLResult;
import fns.networkdata.api.PlayerDataStore;
import fns.networkdata.api.PlayerProfile;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class JdbcPlayerDataStore implements PlayerDataStore
{
    private static final String[] COLUMNS = {
        "uuid", "username", "player_group", "playtime", "can_interact", "balance",
        "transactions_frozen", "custom_ac_format"
    };

    private final SQL sql;

    public JdbcPlayerDataStore(final SQL sql)
    {
        this.sql = sql;
    }

    @Override
    public CompletableFuture<Optional<PlayerProfile>> load(final UUID playerId)
    {
        return sql.executeQuery("SELECT * FROM users WHERE uuid = ?", playerId.toString())
            .thenApply(result -> result.hasNext()
                ? Optional.of(fromRow(playerId, result))
                : Optional.empty());
    }

    @Override
    public CompletableFuture<Void> save(final PlayerProfile profile)
    {
        final Object[] values = {
            profile.uniqueId().toString(),
            profile.username(),
            profile.primaryGroup(),
            profile.playtimeSeconds(),
            profile.canInteract(),
            profile.balance(),
            profile.transactionsFrozen(),
            profile.adminChatFormat()
        };
        return sql.executeUpsert("users", "uuid", COLUMNS, values).thenApply(ignored -> null);
    }

    private static PlayerProfile fromRow(final UUID playerId, final SQLResult result)
    {
        final Object groupValue = result.getValue(1, "player_group");
        final Object formatValue = result.getValue(1, "custom_ac_format");
        return new PlayerProfile(
            playerId,
            result.getString(1, "username"),
            groupValue instanceof String group ? group : null,
            result.getLong(1, "playtime"),
            result.getBoolean(1, "can_interact"),
            result.getLong(1, "balance"),
            result.getBoolean(1, "transactions_frozen"),
            formatValue instanceof String format ? format : "");
    }
}
