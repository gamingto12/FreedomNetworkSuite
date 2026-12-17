package fns.networkdata.api;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface PunishmentStore
{
    CompletableFuture<Void> initialize();

    CompletableFuture<PunishmentRecord> issue(UUID playerId, String username, String issuer, String reason,
                                              PunishmentType type, long durationMillis);

    CompletableFuture<Boolean> revokeByName(PunishmentType type, String usernameOrUuid);

    Optional<PunishmentRecord> getActive(PunishmentType type, UUID playerId);
}
