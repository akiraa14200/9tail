package app.ninetail.music;

import org.json.JSONArray;
import org.json.JSONObject;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Apple iTunes catalogue adapter; playback is limited to the preview URLs returned by the API. */
public final class ITunesPreviewSource implements MusicStreamingSource {
    @Override public String getSourceId() { return "itunes-preview"; }

    @Override public List<MusicTrack> search(String query) throws Exception {
        String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name());
        URL url = new URL("https://itunes.apple.com/search?term=" + encoded + "&entity=song&limit=30");
        JSONObject root = MusicSearchRepository.requestJson(url);
        JSONArray results = root.optJSONArray("results");
        List<MusicTrack> tracks = new ArrayList<>();
        if (results == null) return tracks;
        for (int i = 0; i < results.length(); i++) {
            JSONObject item = results.optJSONObject(i);
            if (item == null) continue;
            String preview = item.optString("previewUrl", "");
            if (preview.isEmpty()) continue;
            String artwork = item.optString("artworkUrl100", "");
            if (!artwork.isEmpty()) artwork = artwork.replace("100x100bb", "600x600bb");
            tracks.add(new MusicTrack(item.optString("trackId", preview),
                item.optString("trackName", "Unknown track"), item.optString("artistName", "Unknown artist"),
                item.optString("collectionName", ""), artwork, preview,
                item.optLong("trackTimeMillis", 0), false));
        }
        return tracks;
    }
}
