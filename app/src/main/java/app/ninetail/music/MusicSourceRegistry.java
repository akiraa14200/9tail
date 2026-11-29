package app.ninetail.music;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Provider aggregation and de-duplication. A failed source never blocks other providers. */
public final class MusicSourceRegistry {
    private final List<MusicStreamingSource> sources = new ArrayList<>();

    public MusicSourceRegistry() {
        sources.add(new ITunesPreviewSource());
        sources.add(new DeezerPreviewSource());
    }

    public List<MusicTrack> search(String query) {
        Map<String, MusicTrack> unique = new LinkedHashMap<>();
        for (MusicStreamingSource source : sources) {
            try {
                for (MusicTrack track : source.search(query)) {
                    String key = (track.title + "|" + track.artist).toLowerCase(Locale.ROOT).trim();
                    unique.putIfAbsent(key, track);
                }
            } catch (Exception ignored) {
                // Continue to the next provider when a source is offline or rate limited.
            }
        }
        return new ArrayList<>(unique.values());
    }
}
