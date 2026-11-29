package app.ninetail.music;

import android.content.Context;
import android.net.Uri;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/** Small disk cache for album covers and artist artwork. Call from a worker thread. */
public final class MusicArtworkCache {
    private MusicArtworkCache() { }

    public static InputStream open(Context context, String source) throws Exception {
        if (source == null || source.isEmpty()) return null;
        if (source.startsWith("content://") || source.startsWith("file://"))
            return context.getContentResolver().openInputStream(Uri.parse(source));
        if (!source.startsWith("https://")) return null;

        File directory = new File(context.getCacheDir(), "music-artwork");
        if (!directory.exists() && !directory.mkdirs()) return new URL(source).openStream();
        File cached = new File(directory, hash(source) + ".img");
        if (cached.isFile() && cached.length() > 0) return new FileInputStream(cached);

        HttpURLConnection connection = (HttpURLConnection) new URL(source).openConnection();
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(10000);
        connection.setInstanceFollowRedirects(true);
        try (InputStream input = connection.getInputStream();
             java.io.FileOutputStream output = new java.io.FileOutputStream(cached)) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        } catch (Exception error) {
            // Do not leave a partial file that would poison later cache reads.
            if (cached.exists()) cached.delete();
            throw error;
        } finally {
            connection.disconnect();
        }
        return new FileInputStream(cached);
    }

    public static void clear(Context context) {
        File directory = new File(context.getCacheDir(), "music-artwork");
        File[] files = directory.listFiles();
        if (files != null) for (File file : files) file.delete();
    }

    private static String hash(String value) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes("UTF-8"));
        StringBuilder out = new StringBuilder();
        for (byte b : digest) out.append(String.format("%02x", b));
        return out.toString();
    }
}
