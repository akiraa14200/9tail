package app.ninetail.browser;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Online music search adapter based on the InnerTube WEB_REMIX request
 * conventions used by Velune. This class only searches catalogue metadata:
 * it does not download, cache, or export audio.
 *
 * Velune is maintained by Nikhil Vishwakarma and is licensed under GPL-3.0.
 */
final class VeluneMusicSearch {
    private static final String ENDPOINT =
        "https://music.youtube.com/youtubei/v1/search?prettyPrint=false";
    private static final String CLIENT_VERSION = "1.20260114.01.00";
    private static final String USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36";

    static final class Item {
        final String id;
        final String title;
        final String subtitle;
        final String thumbnail;
        final String kind;

        Item(String id, String title, String subtitle, String thumbnail, String kind) {
            this.id = id;
            this.title = title;
            this.subtitle = subtitle;
            this.thumbnail = thumbnail;
            this.kind = kind;
        }

        String openUrl() {
            if ("SONG".equals(kind)) return "https://music.youtube.com/watch?v=" + id;
            if ("ARTIST".equals(kind)) return "https://music.youtube.com/channel/" + id;
            if ("ALBUM".equals(kind)) return "https://music.youtube.com/browse/" + id;
            return "https://music.youtube.com/playlist?list=" + id;
        }
    }

    private VeluneMusicSearch() {}

    static List<Item> search(String query) throws Exception {
        String clean = query == null ? "" : query.trim();
        if (clean.isEmpty()) return new ArrayList<>();

        HttpURLConnection connection = (HttpURLConnection) new URL(ENDPOINT).openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(15000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("X-Goog-Api-Format-Version", "1");
            connection.setRequestProperty("X-YouTube-Client-Name", "67");
            connection.setRequestProperty("X-YouTube-Client-Version", CLIENT_VERSION);
            connection.setRequestProperty("X-Origin", "https://music.youtube.com");
            connection.setRequestProperty("Referer", "https://music.youtube.com/");
            connection.setRequestProperty("User-Agent", USER_AGENT);

            JSONObject client = new JSONObject();
            client.put("clientName", "WEB_REMIX");
            client.put("clientVersion", CLIENT_VERSION);
            client.put("hl", "en");
            client.put("gl", "IN");
            JSONObject context = new JSONObject();
            context.put("client", client);
            JSONObject body = new JSONObject();
            body.put("context", context);
            body.put("query", clean);

            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(payload);
            }

            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                ? connection.getInputStream() : connection.getErrorStream();
            String response = readAll(stream);
            if (status < 200 || status >= 300) {
                throw new IllegalStateException("Music search returned HTTP " + status);
            }
            return parse(new JSONObject(response));
        } finally {
            connection.disconnect();
        }
    }

    private static String readAll(InputStream input) throws Exception {
        if (input == null) return "";
        try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }

    private static List<Item> parse(JSONObject root) {
        List<Item> items = new ArrayList<>();
        JSONObject tabbed = root.optJSONObject("contents");
        if (tabbed == null) return items;
        JSONArray tabs = tabbed.optJSONObject("tabbedSearchResultsRenderer") == null
            ? null : tabbed.optJSONObject("tabbedSearchResultsRenderer").optJSONArray("tabs");
        if (tabs == null) return items;

        for (int t = 0; t < tabs.length(); t++) {
            JSONObject tabRenderer = objectAt(tabs, t);
            if (tabRenderer == null) continue;
            JSONObject tab = tabRenderer.optJSONObject("tabRenderer");
            JSONObject content = tab == null ? null : tab.optJSONObject("content");
            JSONObject sectionList = content == null ? null : content.optJSONObject("sectionListRenderer");
            JSONArray sections = sectionList == null ? null : sectionList.optJSONArray("contents");
            if (sections == null) continue;

            for (int s = 0; s < sections.length(); s++) {
                JSONObject section = objectAt(sections, s);
                JSONObject shelf = section == null ? null : section.optJSONObject("musicShelfRenderer");
                JSONArray rows = shelf == null ? null : shelf.optJSONArray("contents");
                if (rows == null) continue;

                for (int r = 0; r < rows.length(); r++) {
                    JSONObject row = objectAt(rows, r);
                    JSONObject renderer = row == null ? null :
                        row.optJSONObject("musicResponsiveListItemRenderer");
                    if (renderer == null) continue;
                    Item item = parseItem(renderer);
                    if (item != null && !contains(items, item.id)) items.add(item);
                    if (items.size() >= 30) return items;
                }
            }
            if (!items.isEmpty()) return items;
        }
        return items;
    }

    private static Item parseItem(JSONObject renderer) {
        JSONArray columns = renderer.optJSONArray("flexColumns");
        if (columns == null || columns.length() == 0) return null;
        String title = columnText(objectAt(columns, 0));
        if (title.isEmpty()) return null;
        String subtitle = columns.length() > 1 ? columnText(objectAt(columns, 1)) : "";

        JSONObject endpoint = renderer.optJSONObject("navigationEndpoint");
        JSONObject browse = endpoint == null ? null : endpoint.optJSONObject("browseEndpoint");
        String browseId = browse == null ? "" : browse.optString("browseId", "");
        JSONObject playlistData = renderer.optJSONObject("playlistItemData");
        String videoId = playlistData == null ? "" : playlistData.optString("videoId", "");
        if (videoId.isEmpty()) {
            JSONObject watch = endpoint == null ? null : endpoint.optJSONObject("watchEndpoint");
            if (watch != null) videoId = watch.optString("videoId", "");
        }

        String kind;
        String id;
        if (!videoId.isEmpty()) {
            kind = "SONG";
            id = videoId;
        } else if (browseId.startsWith("UC")) {
            kind = "ARTIST";
            id = browseId;
        } else if (browseId.startsWith("MPRE")) {
            kind = "ALBUM";
            id = browseId;
        } else if (browseId.startsWith("VL")) {
            kind = "PLAYLIST";
            id = browseId.substring(2);
        } else {
            return null;
        }

        String thumbnail = "";
        JSONObject thumb = renderer.optJSONObject("thumbnail");
        JSONObject musicThumb = thumb == null ? null : thumb.optJSONObject("musicThumbnailRenderer");
        JSONObject thumbData = musicThumb == null ? null : musicThumb.optJSONObject("thumbnail");
        JSONArray thumbs = thumbData == null ? null : thumbData.optJSONArray("thumbnails");
        if (thumbs != null && thumbs.length() > 0) {
            JSONObject last = objectAt(thumbs, thumbs.length() - 1);
            if (last != null) thumbnail = last.optString("url", "");
        }
        return new Item(id, title, subtitle, thumbnail, kind);
    }

    private static String columnText(JSONObject column) {
        if (column == null) return "";
        JSONObject renderer = column.optJSONObject("musicResponsiveListItemFlexColumnRenderer");
        JSONObject text = renderer == null ? null : renderer.optJSONObject("text");
        JSONArray runs = text == null ? null : text.optJSONArray("runs");
        if (runs == null) return "";
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < runs.length(); i++) {
            JSONObject run = objectAt(runs, i);
            if (run != null) {
                String part = run.optString("text", "");
                if (!part.isEmpty()) {
                    if (result.length() > 0) result.append(" ");
                    result.append(part);
                }
            }
        }
        return result.toString().trim();
    }

    private static JSONObject objectAt(JSONArray array, int index) {
        if (array == null || index < 0 || index >= array.length()) return null;
        return array.optJSONObject(index);
    }

    private static boolean contains(List<Item> items, String id) {
        for (Item item : items) if (item.id.equals(id)) return true;
        return false;
    }
}
