package app.ninetail.music;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.provider.MediaStore;

import java.util.ArrayList;
import java.util.List;

/** Reads audio already indexed by Android MediaStore; does not request broad file access. */
public final class MusicLocalScanner {
    private MusicLocalScanner() { }

    public static List<MusicTrack> scan(Context context) {
        List<MusicTrack> tracks = new ArrayList<>();
        ContentResolver resolver = context.getContentResolver();
        String[] projection = {
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID
        };
        String selection = MediaStore.Audio.Media.IS_MUSIC + "!=0";
        String sort = MediaStore.Audio.Media.TITLE + " COLLATE NOCASE ASC";
        try (Cursor cursor = resolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection, selection, null, sort)) {
            if (cursor == null) return tracks;
            int idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
            int titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE);
            int artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST);
            int albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM);
            int durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION);
            int albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID);
            while (cursor.moveToNext()) {
                long id = cursor.getLong(idCol);
                android.net.Uri uri = android.content.ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id);
                long albumId = cursor.getLong(albumIdCol);
                String artwork = "content://media/external/audio/albumart/" + albumId;
                tracks.add(new MusicTrack(uri.toString(),
                    cursor.getString(titleCol), cursor.getString(artistCol),
                    cursor.getString(albumCol), artwork, uri.toString(),
                    cursor.getLong(durationCol), true));
            }
        } catch (SecurityException ignored) {
            // MediaStore's own permission model decides which shared audio is visible.
        }
        return tracks;
    }
}
