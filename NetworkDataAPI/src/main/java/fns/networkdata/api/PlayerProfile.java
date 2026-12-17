package fns.networkdata.api;

import java.util.Objects;
import java.util.UUID;

public record PlayerProfile(
    UUID uniqueId,
    String username,
    String primaryGroup,
    long playtimeSeconds,
    boolean canInteract,
    long balance,
    boolean transactionsFrozen,
    String adminChatFormat)
{
    public PlayerProfile
    {
        Objects.requireNonNull(uniqueId, "uniqueId");
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(adminChatFormat, "adminChatFormat");
    }
}
