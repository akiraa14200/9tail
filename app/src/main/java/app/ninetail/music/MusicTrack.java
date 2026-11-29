package app.ninetail.music;

import android.net.Uri;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;

public final class MusicTrack {
    public final String id;
    public final String title;
    public final String artist;
    public final String album;
    public final String artworkUrl;
    public final String streamUrl;
    public final long durationMs;
    public final boolean local;

    public MusicTrack(String id, String title, String artist, String album,
                      String artworkUrl, String streamUrl, long durationMs, boolean local) {
        this.id = id == null ? streamUrl : id;
        this.title = title == null || title.isEmpty() ? "Unknown track" : title;
        this.artist = artist == null || artist.isEmpty() ? "Unknown artist" : artist;
        this.album = album == null ? "" : album;
        this.artworkUrl = artworkUrl == null ? "" : artworkUrl;
        this.streamUrl = streamUrl == null ? "" : streamUrl;
        this.durationMs = Math.max(0, durationMs);
        this.local = local;
    }

    public MediaItem toMediaItem() {
        MediaMetadata metadata = new MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkUrl.isEmpty() ? null : Uri.parse(artworkUrl))
            .build();
        return new MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(streamUrl))
            .setMediaMetadata(metadata)
            .build();
    }

    public String displayLabel() {
        return title + " — " + artist;
    }
}
