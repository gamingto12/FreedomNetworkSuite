package fns.networkdata.api;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface PlayerDataStore
{
    CompletableFuture<Optional<PlayerProfile>> load(UUID playerId);

    CompletableFuture<Void> save(PlayerProfile profile);
}
