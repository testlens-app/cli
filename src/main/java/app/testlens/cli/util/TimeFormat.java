// SPDX-License-Identifier: Apache-2.0
package app.testlens.cli.util;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.StringJoiner;
import org.jspecify.annotations.Nullable;

public final class TimeFormat {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss'Z'");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss'Z'");

    private TimeFormat() {}

    /** Formats start and end time in UTC and the duration, e.g. {@code 2026-01-02 03:04:05Z - 03:04:06Z (1s 500ms)}. */
    public static String formatTime(OffsetDateTime startTime, @Nullable Long durationMillis) {
        var start = startTime.atZoneSameInstant(ZoneOffset.UTC);
        if (durationMillis == null) {
            return DATE_TIME.format(start);
        }
        var duration = formatDuration(durationMillis);
        var end = start.plus(Duration.ofMillis(durationMillis));
        return DATE_TIME.format(start) + " - "
            + (end.toLocalDate().equals(start.toLocalDate()) ? TIME : DATE_TIME).format(end)
            + " (" + duration + ")";
    }

    /** Formats an elapsed time in its largest unit, e.g. {@code 2 hours ago}; under a minute is {@code just now}. */
    public static String formatAgo(Duration elapsed) {
        if (elapsed.toMinutes() < 1) {
            return "just now"; // also covers negative durations caused by clock skew
        }
        if (elapsed.toHours() < 1) {
            return ago(elapsed.toMinutes(), "minute");
        }
        if (elapsed.toDays() < 1) {
            return ago(elapsed.toHours(), "hour");
        }
        return ago(elapsed.toDays(), "day");
    }

    private static String ago(long value, String unit) {
        return value + " " + unit + (value == 1 ? "" : "s") + " ago";
    }

    static String formatDuration(long millis) {
        if (millis == 0) {
            return "0ms";
        }
        var parts = new StringJoiner(" ");
        appendIfPositive(parts, millis / 3_600_000, "h");
        appendIfPositive(parts, millis / 60_000 % 60, "m");
        appendIfPositive(parts, millis / 1000 % 60, "s");
        appendIfPositive(parts, millis % 1000, "ms");
        return parts.toString();
    }

    private static void appendIfPositive(StringJoiner parts, long value, String unit) {
        if (value > 0) {
            parts.add(value + unit);
        }
    }
}
