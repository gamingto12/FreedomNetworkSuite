package fns.networkdata.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record PunishmentRecord(
    UUID playerId,
    PunishmentType type,
    String username,
    String issuer,
    String reason,
    long issuedAtMillis,
    long durationMillis)
{
    public static final long PERMANENT = -1L;

    public PunishmentRecord
    {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(issuer, "issuer");
        Objects.requireNonNull(reason, "reason");
        if (durationMillis == 0 || durationMillis < PERMANENT)
            throw new IllegalArgumentException("Duration must be positive or permanent.");
    }

    public boolean isPermanent()
    {
        return durationMillis == PERMANENT;
    }

    public boolean isExpired(final Instant now)
    {
        if (isPermanent())
            return false;
        final long expiresAt = issuedAtMillis > Long.MAX_VALUE - durationMillis
            ? Long.MAX_VALUE
            : issuedAtMillis + durationMillis;
        return now.toEpochMilli() >= expiresAt;
    }

    public String message()
    {
        final String prefix;
        if (isPermanent())
            prefix = type.displayName() + ": " + reason;
        else
        {
            final long expiresAt = issuedAtMillis > Long.MAX_VALUE - durationMillis
                ? Long.MAX_VALUE
                : issuedAtMillis + durationMillis;
            prefix = type.displayName() + " until " + Instant.ofEpochMilli(expiresAt) + ": " + reason;
        }
        return prefix + "\nIssued by: " + issuer;
    }
}
