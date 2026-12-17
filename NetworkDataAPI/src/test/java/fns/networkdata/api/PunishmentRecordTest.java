package fns.networkdata.api;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PunishmentRecordTest
{
    @Test
    void permanentAndExpiredPunishmentsAreDistinct()
    {
        final UUID playerId = UUID.randomUUID();
        final PunishmentRecord permanent = new PunishmentRecord(
            playerId, PunishmentType.BAN, "player", "staff", "reason", 1_000L, PunishmentRecord.PERMANENT);
        final PunishmentRecord expired = new PunishmentRecord(
            playerId, PunishmentType.MUTE, "player", "staff", "reason", 1_000L, 1_000L);

        assertFalse(permanent.isExpired(Instant.ofEpochMilli(Long.MAX_VALUE)));
        assertTrue(expired.isExpired(Instant.ofEpochMilli(2_000L)));
        assertTrue(permanent.message().contains("Banned"));
    }
}
