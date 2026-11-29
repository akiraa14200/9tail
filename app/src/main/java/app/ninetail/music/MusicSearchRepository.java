package app.ninetail.music;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class MusicSearchRepository {
    private MusicSearchRepository() { }

    public static List<MusicTrack> search(String query) throws Exception {
        String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name());
        URL url = new URL("https://itunes.apple.com/search?term=" + encoded + "&entity=song&limit=30");
        JSONObject root = requestJson(url);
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
            tracks.add(new MusicTrack(
                item.optString("trackId", preview),
                item.optString("trackName", "Unknown track"),
                item.optString("artistName", "Unknown artist"),
                item.optString("collectionName", ""),
                artwork,
                preview,
                item.optLong("trackTimeMillis", 0),
                false
            ));
        }
        return tracks;
    }

    public static String fetchLyrics(String title, String artist) throws Exception {
        String t = URLEncoder.encode(title, StandardCharsets.UTF_8.name());
        String a = URLEncoder.encode(artist, StandardCharsets.UTF_8.name());
        URL url = new URL("https://lrclib.net/api/search?track_name=" + t + "&artist_name=" + a);
        JSONArray results = requestArray(url);
        for (int i = 0; i < results.length(); i++) {
            JSONObject item = results.optJSONObject(i);
            if (item == null) continue;
            String synced = item.optString("syncedLyrics", "");
            if (!synced.isEmpty()) return synced;
            String plain = item.optString("plainLyrics", "");
            if (!plain.isEmpty()) return plain;
        }
        return "Lyrics are not available for this track.";
    }

    private static JSONObject requestJson(URL url) throws Exception {
        String body = request(url);
        return new JSONObject(body);
    }

    private static JSONArray requestArray(URL url) throws Exception {
        return new JSONArray(request(url));
    }

    private static String request(URL url) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(12000);
        connection.setRequestMethod("GET");
        connection.setRequestProperty("User-Agent", "9tail-Music/1.0 (Android)");
        try {
            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                ? connection.getInputStream() : connection.getErrorStream();
            if (stream == null) throw new IllegalStateException("HTTP " + status);
            StringBuilder result = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) result.append(line);
            }
            if (status < 200 || status >= 300) throw new IllegalStateException("HTTP " + status);
            return result.toString();
        } finally {
            connection.disconnect();
        }
    }
}
