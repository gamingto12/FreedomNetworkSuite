package fns.datura.punishment;

import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PunishmentDuration
{
    private static final Pattern PART = Pattern.compile("(\\d+)([smhdw])", Pattern.CASE_INSENSITIVE);

    private PunishmentDuration()
    {
        throw new AssertionError();
    }

    public static Duration parse(final String input)
    {
        final Matcher matcher = PART.matcher(input);
        Duration duration = Duration.ZERO;
        int cursor = 0;
        while (matcher.find())
        {
            if (matcher.start() != cursor)
                throw new IllegalArgumentException("Invalid duration: " + input);

            final long amount;
            try
            {
                amount = Long.parseLong(matcher.group(1));
            }
            catch (NumberFormatException exception)
            {
                throw new IllegalArgumentException("Invalid duration: " + input, exception);
            }
            final long secondsPerUnit = switch (matcher.group(2).toLowerCase(Locale.ROOT))
            {
                case "s" -> 1L;
                case "m" -> 60L;
                case "h" -> 3_600L;
                case "d" -> 86_400L;
                case "w" -> 604_800L;
                default -> throw new IllegalArgumentException("Invalid duration unit.");
            };
            try
            {
                duration = duration.plusSeconds(Math.multiplyExact(amount, secondsPerUnit));
            }
            catch (ArithmeticException exception)
            {
                throw new IllegalArgumentException("Duration is too large.", exception);
            }
            cursor = matcher.end();
        }

        if (cursor != input.length() || duration.isZero() || duration.isNegative())
            throw new IllegalArgumentException("Invalid duration: " + input);
        try
        {
            duration.toMillis();
        }
        catch (ArithmeticException exception)
        {
            throw new IllegalArgumentException("Duration is too large.", exception);
        }
        return duration;
    }
}
