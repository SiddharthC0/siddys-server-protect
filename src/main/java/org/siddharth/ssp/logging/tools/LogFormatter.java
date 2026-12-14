package org.siddharth.ssp.logging.tools;
import org.siddharth.ssp.logging.LogEntry;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class LogFormatter {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                    .withZone(ZoneId.systemDefault());

    private LogFormatter() {
    }

    public static String format(LogEntry entry) {
        String player = entry.playerName() == null
                ? "Server"
                : entry.playerName();

        String location = entry.world() == null
                ? "Unknown location"
                : entry.world() + " "
                + entry.x() + ", "
                + entry.y() + ", "
                + entry.z();

        return "[" + FORMATTER.format(Instant.ofEpochMilli(entry.timestamp()))
                + "] " + player
                + " | " + entry.type()
                + " | " + entry.action()
                + " | " + location
                + " | " + (entry.details() == null ? "" : entry.details());
    }

    public static String formatTimestamp(long timestamp) {
        return FORMATTER.format(Instant.ofEpochMilli(timestamp));
    }
}
