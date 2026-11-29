package app.ninetail.music;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Optional second catalogue. Deezer's public API exposes preview clips, not full tracks. */
public final class DeezerPreviewSource implements MusicStreamingSource {
    @Override public String getSourceId() { return "deezer-preview"; }

    @Override public List<MusicTrack> search(String query) throws Exception {
        String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name());
        JSONObject root = MusicSearchRepository.requestJson(
            new URL("https://api.deezer.com/search?q=" + encoded + "&limit=25"));
        JSONArray data = root.optJSONArray("data");
        List<MusicTrack> tracks = new ArrayList<>();
        if (data == null) return tracks;
        for (int i = 0; i < data.length(); i++) {
            JSONObject item = data.optJSONObject(i);
            if (item == null) continue;
            String preview = item.optString("preview", "");
            if (preview.isEmpty()) continue;
            JSONObject artist = item.optJSONObject("artist");
            JSONObject album = item.optJSONObject("album");
            String artistName = artist == null ? "Unknown artist" : artist.optString("name", "Unknown artist");
            String albumName = album == null ? "" : album.optString("title", "");
            String cover = album == null ? "" : album.optString("cover_xl", "");
            String id = "deezer:" + item.optString("id", preview);
            tracks.add(new MusicTrack(id, item.optString("title", "Unknown track"),
                artistName, albumName, cover, preview, item.optLong("duration", 0) * 1000L, false));
        }
        return tracks;
    }
}
