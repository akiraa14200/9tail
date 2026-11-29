package app.ninetail.music;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parser for LRC timestamped lyrics. */
public final class MusicLyrics {
    public static final class Line {
        public final long timeMs;
        public final String text;
        Line(long timeMs, String text) { this.timeMs = timeMs; this.text = text; }
    }

    private static final Pattern TIMESTAMP = Pattern.compile("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?\\]");
    private MusicLyrics() { }

    public static List<Line> parse(String raw) {
        List<Line> lines = new ArrayList<>();
        if (raw == null) return lines;
        for (String line : raw.split("\\r?\\n")) {
            Matcher matcher = TIMESTAMP.matcher(line);
            List<Long> times = new ArrayList<>();
            int end = 0;
            while (matcher.find()) {
                long minutes = Long.parseLong(matcher.group(1));
                long seconds = Long.parseLong(matcher.group(2));
                String fraction = matcher.group(3);
                long millis = fraction == null ? 0 : Long.parseLong((fraction + "00").substring(0, 3));
                times.add((minutes * 60 + seconds) * 1000 + millis);
                end = matcher.end();
            }
            if (times.isEmpty()) continue;
            String lyric = line.substring(end).trim();
            for (Long time : times) lines.add(new Line(time, lyric));
        }
        Collections.sort(lines, (a, b) -> Long.compare(a.timeMs, b.timeMs));
        return lines;
    }

    public static int activeLine(List<Line> lines, long positionMs) {
        int active = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).timeMs > positionMs) break;
            active = i;
        }
        return active;
    }
}
