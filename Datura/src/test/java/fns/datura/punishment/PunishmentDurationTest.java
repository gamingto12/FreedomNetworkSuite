package fns.datura.punishment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class PunishmentDurationTest
{
    @Test
    void parsesCompoundDurations()
    {
        assertEquals(Duration.ofDays(9).plusHours(2),
                     PunishmentDuration.parse("1w2d2h"));
    }

    @Test
    void rejectsInvalidOrNonPositiveDurations()
    {
        assertThrows(IllegalArgumentException.class, () -> PunishmentDuration.parse("0m"));
        assertThrows(IllegalArgumentException.class, () -> PunishmentDuration.parse("2dxyz"));
    }
}
