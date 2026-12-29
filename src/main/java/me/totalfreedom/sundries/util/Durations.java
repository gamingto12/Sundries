package me.totalfreedom.sundries.util;

import java.time.Duration;
import java.time.Instant;

public final class Durations
{
    private Durations() {}

    /**
     * @return The time since {@code start}, such as {@code 3d 4h 12m}.
     */
    public static String since(Instant start)
    {
        return format(Duration.between(start, Instant.now()));
    }

    public static String format(Duration time)
    {
        if (time.toDays() > 0)
            return String.format("%dd %dh %dm", time.toDays(), time.toHoursPart(), time.toMinutesPart());

        if (time.toHours() > 0)
            return String.format("%dh %dm", time.toHours(), time.toMinutesPart());

        if (time.toMinutes() > 0)
            return String.format("%dm", time.toMinutes());

        return "less than a minute";
    }
}
