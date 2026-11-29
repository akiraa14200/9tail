package app.ninetail.music;

import android.app.DownloadManager;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;

import java.util.List;

/** Uses Android's system download service so transfers survive Activity/process recreation. */
public final class MusicDownloadManager {
    private MusicDownloadManager() { }

    public static long enqueue(Context context, MusicTrack track) {
        if (track == null || track.streamUrl == null || track.streamUrl.isEmpty())
            throw new IllegalArgumentException("This track has no downloadable source.");
        Uri uri = Uri.parse(track.streamUrl);
        if (!"https".equalsIgnoreCase(uri.getScheme()) && !"content".equalsIgnoreCase(uri.getScheme()))
            throw new IllegalArgumentException("Only HTTPS or local content sources are supported.");
        DownloadManager.Request request = new DownloadManager.Request(uri)
            .setTitle(track.title)
            .setDescription(track.artist)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false);
        String safeName = (track.title + " - " + track.artist).replaceAll("[^a-zA-Z0-9._ -]", "_");
        request.setDestinationInExternalPublicDir(Environment.DIRECTORY_MUSIC, "9tail/" + safeName + ".audio");
        DownloadManager manager = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
        if (manager == null) throw new IllegalStateException("Android download service is unavailable.");
        return manager.enqueue(request);
    }
}
