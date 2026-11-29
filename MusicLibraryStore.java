package app.ninetail.music;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public final class MusicLibraryStore extends SQLiteOpenHelper {
    public MusicLibraryStore(Context context) {
        super(context, "nine_tail_music.db", null, 2);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE tracks (id TEXT PRIMARY KEY, title TEXT, artist TEXT, album TEXT, artwork TEXT, stream_url TEXT, duration INTEGER, local INTEGER)");
        db.execSQL("CREATE TABLE likes (track_id TEXT PRIMARY KEY REFERENCES tracks(id) ON DELETE CASCADE)");
        db.execSQL("CREATE TABLE playlists (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT UNIQUE NOT NULL)");
        db.execSQL("CREATE TABLE playlist_tracks (playlist_id INTEGER NOT NULL, track_id TEXT NOT NULL, position INTEGER NOT NULL, PRIMARY KEY(playlist_id, track_id))");
        db.execSQL("CREATE TABLE recent_tracks (track_id TEXT PRIMARY KEY, played_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE playback_queue (position INTEGER PRIMARY KEY, track_id TEXT NOT NULL)");
        db.execSQL("CREATE TABLE playback_state (key TEXT PRIMARY KEY, value TEXT NOT NULL)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("CREATE TABLE IF NOT EXISTS playback_queue (position INTEGER PRIMARY KEY, track_id TEXT NOT NULL)");
            db.execSQL("CREATE TABLE IF NOT EXISTS playback_state (key TEXT PRIMARY KEY, value TEXT NOT NULL)");
        }
    }

    public void saveTrack(MusicTrack track) {
        ContentValues v = new ContentValues();
        v.put("id", track.id); v.put("title", track.title); v.put("artist", track.artist);
        v.put("album", track.album); v.put("artwork", track.artworkUrl);
        v.put("stream_url", track.streamUrl); v.put("duration", track.durationMs);
        v.put("local", track.local ? 1 : 0);
        getWritableDatabase().insertWithOnConflict("tracks", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public boolean isLiked(String id) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT 1 FROM likes WHERE track_id=?", new String[]{id})) {
            return c.moveToFirst();
        }
    }

    public boolean toggleLike(MusicTrack track) {
        saveTrack(track);
        SQLiteDatabase db = getWritableDatabase();
        if (isLiked(track.id)) {
            db.delete("likes", "track_id=?", new String[]{track.id});
            return false;
        }
        ContentValues v = new ContentValues(); v.put("track_id", track.id);
        db.insertWithOnConflict("likes", null, v, SQLiteDatabase.CONFLICT_REPLACE);
        return true;
    }

    public void addRecent(MusicTrack track) {
        saveTrack(track);
        ContentValues v = new ContentValues(); v.put("track_id", track.id); v.put("played_at", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict("recent_tracks", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public List<MusicTrack> getLiked() { return queryTracks(
        "SELECT t.id,t.title,t.artist,t.album,t.artwork,t.stream_url,t.duration,t.local FROM tracks t JOIN likes l ON l.track_id=t.id ORDER BY t.title"); }

    public List<MusicTrack> getRecent() { return queryTracks(
        "SELECT t.id,t.title,t.artist,t.album,t.artwork,t.stream_url,t.duration,t.local FROM tracks t JOIN recent_tracks r ON r.track_id=t.id ORDER BY r.played_at DESC LIMIT 50"); }

    public long createPlaylist(String name) {
        ContentValues v = new ContentValues(); v.put("name", name.trim());
        return getWritableDatabase().insertWithOnConflict("playlists", null, v, SQLiteDatabase.CONFLICT_IGNORE);
    }

    public List<String> getPlaylists() {
        List<String> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT name FROM playlists ORDER BY name COLLATE NOCASE", null)) {
            while (c.moveToNext()) result.add(c.getString(0));
        }
        return result;
    }

    public void addToPlaylist(String name, MusicTrack track) {
        saveTrack(track);
        SQLiteDatabase db = getWritableDatabase();
        long playlistId = -1;
        try (Cursor c = db.rawQuery("SELECT id FROM playlists WHERE name=?", new String[]{name})) {
            if (c.moveToFirst()) playlistId = c.getLong(0);
        }
        if (playlistId < 0) return;
        ContentValues v = new ContentValues(); v.put("playlist_id", playlistId);
        v.put("track_id", track.id); v.put("position", System.currentTimeMillis());
        db.insertWithOnConflict("playlist_tracks", null, v, SQLiteDatabase.CONFLICT_IGNORE);
    }

    public List<MusicTrack> getPlaylistTracks(String name) {
        long playlistId = -1;
        try (Cursor c = getReadableDatabase().rawQuery("SELECT id FROM playlists WHERE name=?", new String[]{name})) {
            if (c.moveToFirst()) playlistId = c.getLong(0);
        }
        if (playlistId < 0) return new ArrayList<>();
        return queryTracks("SELECT t.id,t.title,t.artist,t.album,t.artwork,t.stream_url,t.duration,t.local FROM tracks t JOIN playlist_tracks p ON p.track_id=t.id WHERE p.playlist_id=" + playlistId + " ORDER BY p.position");
    }


    public void saveQueue(List<MusicTrack> tracks, int currentIndex, long positionMs) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("playback_queue", null, null);
            for (int i = 0; i < tracks.size(); i++) {
                MusicTrack track = tracks.get(i);
                saveTrack(track);
                ContentValues row = new ContentValues();
                row.put("position", i);
                row.put("track_id", track.id);
                db.insertWithOnConflict("playback_queue", null, row, SQLiteDatabase.CONFLICT_REPLACE);
            }
            putState(db, "current_index", String.valueOf(Math.max(0, currentIndex)));
            putState(db, "position_ms", String.valueOf(Math.max(0, positionMs)));
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    private void putState(SQLiteDatabase db, String key, String value) {
        ContentValues row = new ContentValues();
        row.put("key", key); row.put("value", value);
        db.insertWithOnConflict("playback_state", null, row, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public List<MusicTrack> getSavedQueue() {
        return queryTracks("SELECT t.id,t.title,t.artist,t.album,t.artwork,t.stream_url,t.duration,t.local " +
            "FROM tracks t JOIN playback_queue q ON q.track_id=t.id ORDER BY q.position");
    }

    public int getSavedQueueIndex() { return getStateInt("current_index", 0); }
    public long getSavedQueuePosition() { return getStateLong("position_ms", 0); }

    private int getStateInt(String key, int fallback) {
        try { return Integer.parseInt(getState(key, String.valueOf(fallback))); }
        catch (Exception ignored) { return fallback; }
    }
    private long getStateLong(String key, long fallback) {
        try { return Long.parseLong(getState(key, String.valueOf(fallback))); }
        catch (Exception ignored) { return fallback; }
    }
    private String getState(String key, String fallback) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT value FROM playback_state WHERE key=?", new String[]{key})) {
            return c.moveToFirst() ? c.getString(0) : fallback;
        }
    }

    private List<MusicTrack> queryTracks(String sql) {
        List<MusicTrack> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(sql, null)) {
            while (c.moveToNext()) result.add(new MusicTrack(
                c.getString(0), c.getString(1), c.getString(2), c.getString(3),
                c.getString(4), c.getString(5), c.getLong(6), c.getInt(7) != 0
            ));
        }
        return result;
    }
}
