package app.ninetail.music;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Retrieves artist portrait/banner artwork from public artist metadata where available. */
public final class MusicArtworkRepository {
    private MusicArtworkRepository() { }

    public static String findArtistArtwork(String artistName) throws Exception {
        String query = URLEncoder.encode(artistName, StandardCharsets.UTF_8.name());
        JSONObject root = MusicSearchRepository.requestJson(
            new URL("https://api.deezer.com/search/artist?q=" + query + "&limit=5"));
        JSONArray data = root.optJSONArray("data");
        if (data == null) return "";
        for (int i = 0; i < data.length(); i++) {
            JSONObject artist = data.optJSONObject(i);
            if (artist == null) continue;
            String image = artist.optString("picture_xl", "");
            if (image.isEmpty()) image = artist.optString("picture_big", "");
            if (!image.isEmpty()) return image;
        }
        return "";
    }
}
