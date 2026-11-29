package app.ninetail.music;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.Manifest;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;

import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.google.common.util.concurrent.ListenableFuture;

public final class MusicActivity extends Activity {
    private static final int BG = Color.rgb(12, 16, 25);
    private static final int PANEL = Color.rgb(25, 33, 48);
    private static final int PANEL_ALT = Color.rgb(37, 49, 69);
    private static final int TEXT = Color.rgb(244, 247, 252);
    private static final int MUTED = Color.rgb(155, 172, 195);
    private static final int ACCENT = Color.rgb(133, 179, 245);

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newFixedThreadPool(2);
    private final List<MusicTrack> visibleTracks = new ArrayList<>();
    private MusicLibraryStore library;
    private MediaController controller;
    private ListenableFuture<MediaController> controllerFuture;
    private LinearLayout root;
    private LinearLayout results;
    private TextView nowTitle;
    private TextView nowArtist;
    private TextView status;
    private TextView lyricsText;
    private ImageView artwork;
    private ImageView artistBanner;
    private String bannerArtist = "";
    private SeekBar seek;
    private Button playButton;
    private Button likeButton;
    private MusicTrack currentTrack;
    private boolean seeking;
    private boolean repeatOne;
    private boolean repeatAll;
    private boolean shuffle;
    private final List<MusicLyrics.Line> syncedLyrics = new ArrayList<>();
    private long lastQueueSaveMs;

    private final Player.Listener playerListener = new Player.Listener() {
        @Override public void onMediaItemTransition(MediaItem item, int reason) {
            refreshCurrentTrack();
        }
        @Override public void onIsPlayingChanged(boolean isPlaying) {
            updatePlayButton();
        }
        @Override public void onPlaybackStateChanged(int state) {
            updatePlayButton();
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        library = new MusicLibraryStore(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildUi();
        connectPlayback();
        updateProgress.run();
    }

    private void buildUi() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(12), dp(18), dp(20));
        root.setBackgroundColor(BG);

        LinearLayout header = row();
        Button close = button("‹");
        close.setOnClickListener(v -> finish());
        header.addView(close, new LinearLayout.LayoutParams(dp(46), dp(44)));
        TextView heading = text("9tail Music", 22, TEXT, true);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(0, dp(44), 1);
        hp.leftMargin = dp(10);
        header.addView(heading, hp);
        Button scan = button("Scan");
        scan.setOnClickListener(v -> scanLocalLibrary());
        header.addView(scan);
        Button local = button("＋ File");
        local.setOnClickListener(v -> chooseLocalAudio());
        header.addView(local);
        root.addView(header);

        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setTextSize(15);
        search.setTextColor(TEXT);
        search.setHintTextColor(MUTED);
        search.setHint("Search songs, artists and albums");
        search.setPadding(dp(15), 0, dp(12), 0);
        search.setBackground(round(PANEL, 15));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, dp(50));
        sp.topMargin = dp(15);
        root.addView(search, sp);
        Button searchButton = button("Search music");
        LinearLayout.LayoutParams sbp = new LinearLayout.LayoutParams(-1, dp(43));
        sbp.topMargin = dp(8);
        root.addView(searchButton, sbp);
        searchButton.setOnClickListener(v -> search(search.getText().toString()));
        search.setOnEditorActionListener((v, action, event) -> {
            if (action == 3 || action == 6) { search(search.getText().toString()); return true; }
            return false;
        });

        LinearLayout libraryActions = row();
        Button liked = button("♥ Liked");
        liked.setOnClickListener(v -> showTracks(library.getLiked(), "Liked songs"));
        Button recent = button("◷ Recent");
        recent.setOnClickListener(v -> showTracks(library.getRecent(), "Recently played"));
        Button playlists = button("♫ Playlists");
        playlists.setOnClickListener(v -> showPlaylists());
        libraryActions.addView(liked, new LinearLayout.LayoutParams(0, dp(42), 1));
        libraryActions.addView(recent, new LinearLayout.LayoutParams(0, dp(42), 1));
        libraryActions.addView(playlists, new LinearLayout.LayoutParams(0, dp(42), 1));
        LinearLayout.LayoutParams lap = new LinearLayout.LayoutParams(-1, dp(42));
        lap.topMargin = dp(8);
        root.addView(libraryActions, lap);

        status = text("Search the catalogue or add audio stored on your device.", 12, MUTED, false);
        LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(-1, -2);
        stp.topMargin = dp(12);
        root.addView(status, stp);

        ScrollView scroll = new ScrollView(this);
        results = column();
        scroll.addView(results);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, 0, 1);
        rp.topMargin = dp(8);
        root.addView(scroll, rp);

        LinearLayout player = column();
        player.setPadding(dp(14), dp(12), dp(14), dp(12));
        player.setBackground(round(PANEL, 22));
        artistBanner = new ImageView(this);
        artistBanner.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artistBanner.setBackground(round(PANEL_ALT, 12));
        LinearLayout.LayoutParams bannerParams = new LinearLayout.LayoutParams(-1, dp(66));
        bannerParams.bottomMargin = dp(8);
        player.addView(artistBanner, bannerParams);
        artwork = new ImageView(this);
        artwork.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artwork.setBackground(round(PANEL_ALT, 16));
        LinearLayout.LayoutParams artp = new LinearLayout.LayoutParams(dp(104), dp(104));
        artp.gravity = Gravity.CENTER_HORIZONTAL;
        player.addView(artwork, artp);
        nowTitle = text("Nothing playing", 17, TEXT, true);
        nowTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams ntp = new LinearLayout.LayoutParams(-1, -2);
        ntp.topMargin = dp(10);
        player.addView(nowTitle, ntp);
        nowArtist = text("Choose a track to begin", 12, MUTED, false);
        nowArtist.setGravity(Gravity.CENTER);
        player.addView(nowArtist);
        seek = new SeekBar(this);
        player.addView(seek, new LinearLayout.LayoutParams(-1, dp(32)));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar bar) { seeking = true; }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                seeking = false;
                if (controller != null && controller.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM))
                    controller.seekTo(bar.getProgress() * 1000L);
            }
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) { }
        });

        LinearLayout controls = row();
        controls.setGravity(Gravity.CENTER);
        Button previous = button("|◀");
        previous.setOnClickListener(v -> { if (controller != null) controller.seekToPreviousMediaItem(); });
        Button next = button("▶|");
        next.setOnClickListener(v -> { if (controller != null) controller.seekToNextMediaItem(); });
        playButton = button("▶");
        playButton.setOnClickListener(v -> {
            if (controller == null) return;
            if (controller.isPlaying()) controller.pause(); else controller.play();
        });
        likeButton = button("♡");
        likeButton.setOnClickListener(v -> toggleLike());
        controls.addView(previous); controls.addView(playButton); controls.addView(next); controls.addView(likeButton);
        player.addView(controls);

        LinearLayout modes = row();
        modes.setGravity(Gravity.CENTER);
        Button shuffleButton = button("Shuffle off");
        shuffleButton.setOnClickListener(v -> {
            shuffle = !shuffle;
            if (controller != null) controller.setShuffleModeEnabled(shuffle);
            shuffleButton.setText(shuffle ? "Shuffle on" : "Shuffle off");
        });
        Button repeatButton = button("Repeat off");
        repeatButton.setOnClickListener(v -> {
            if (!repeatOne && !repeatAll) { repeatOne = true; repeatAll = false; }
            else if (repeatOne) { repeatOne = false; repeatAll = true; }
            else { repeatOne = false; repeatAll = false; }
            if (controller != null) controller.setRepeatMode(repeatOne ? Player.REPEAT_MODE_ONE :
                repeatAll ? Player.REPEAT_MODE_ALL : Player.REPEAT_MODE_OFF);
            repeatButton.setText(repeatOne ? "Repeat one" : repeatAll ? "Repeat all" : "Repeat off");
        });
        Button queueButton = button("Queue");
        queueButton.setOnClickListener(v -> showQueue());
        Button lyricsButton = button("Lyrics");
        lyricsButton.setOnClickListener(v -> loadLyrics());
        modes.addView(shuffleButton); modes.addView(repeatButton);
        modes.addView(queueButton); modes.addView(lyricsButton);
        player.addView(modes);
        lyricsText = text("", 11, MUTED, false);
        lyricsText.setMaxLines(5);
        lyricsText.setVisibility(View.GONE);
        player.addView(lyricsText);
        root.addView(player);
        setContentView(root);
    }

    private void connectPlayback() {
        SessionToken token = new SessionToken(this,
            new android.content.ComponentName(this, MusicPlaybackService.class));
        controllerFuture = new MediaController.Builder(this, token).buildAsync();
        controllerFuture.addListener(() -> {
            try {
                controller = controllerFuture.get();
                controller.addListener(playerListener);
                restoreSavedQueue();
                refreshCurrentTrack();
                updatePlayButton();
            } catch (Exception error) {
                status.setText("Playback service could not start: " + error.getMessage());
            }
        }, command -> main.post(command));
    }

    private void search(String query) {
        String value = query == null ? "" : query.trim();
        if (value.isEmpty()) { status.setText("Enter a song, artist or album."); return; }
        status.setText("Searching…");
        results.removeAllViews();
        io.execute(() -> {
            try {
                List<MusicTrack> found = MusicSearchRepository.search(value);
                main.post(() -> showTracks(found, "Search results"));
            } catch (Exception error) {
                main.post(() -> status.setText("Search failed. Check your connection and try again."));
            }
        });
    }

    private void showTracks(List<MusicTrack> tracks, String heading) {
        visibleTracks.clear();
        visibleTracks.addAll(tracks);
        results.removeAllViews();
        status.setText(tracks.size() + " tracks · " + heading);
        if (tracks.isEmpty()) {
            results.addView(text("No tracks found.", 13, MUTED, false));
            return;
        }
        for (MusicTrack track : tracks) {
            LinearLayout card = row();
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(9), dp(8), dp(9), dp(8));
            card.setBackground(round(PANEL, 14));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, dp(68));
            cp.bottomMargin = dp(7);
            ImageView cover = new ImageView(this);
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cover.setBackground(round(PANEL_ALT, 10));
            card.addView(cover, new LinearLayout.LayoutParams(dp(50), dp(50)));
            loadArtwork(track.artworkUrl, cover);
            LinearLayout info = column();
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(0, -2, 1);
            ip.leftMargin = dp(10);
            info.addView(text(track.title, 13, TEXT, true));
            info.addView(text(track.artist, 11, MUTED, false));
            card.addView(info, ip);
            Button more = button("•••");
            more.setOnClickListener(v -> showTrackActions(track));
            card.addView(more);
            card.setOnClickListener(v -> playTracks(tracks, tracks.indexOf(track)));
            results.addView(card, cp);
        }
    }

    private void playTracks(List<MusicTrack> tracks, int start) {
        if (controller == null || tracks.isEmpty()) return;
        List<MediaItem> items = new ArrayList<>();
        for (MusicTrack track : tracks) {
            library.saveTrack(track);
            items.add(track.toMediaItem());
        }
        controller.setMediaItems(items, Math.max(0, start), 0);
        controller.prepare();
        controller.play();
        currentTrack = tracks.get(Math.max(0, start));
        library.addRecent(currentTrack);
        library.saveQueue(tracks, Math.max(0, start), 0);
        refreshCurrentTrack();
    }

    private void refreshCurrentTrack() {
        if (controller == null || controller.getCurrentMediaItem() == null) return;
        MediaItem item = controller.getCurrentMediaItem();
        String id = item.mediaId;
        currentTrack = findTrack(id);
        nowTitle.setText(item.mediaMetadata.title == null ? "Unknown track" : item.mediaMetadata.title);
        nowArtist.setText(item.mediaMetadata.artist == null ? "" : item.mediaMetadata.artist);
        if (currentTrack != null) {
            library.addRecent(currentTrack);
            likeButton.setText(library.isLiked(currentTrack.id) ? "♥" : "♡");
            loadArtwork(currentTrack.artworkUrl, artwork);
            if (!currentTrack.artist.equals(bannerArtist)) {
                bannerArtist = currentTrack.artist;
                artistBanner.setImageDrawable(null);
                String artistName = currentTrack.artist;
                io.execute(() -> {
                    try {
                        String image = MusicArtworkRepository.findArtistArtwork(artistName);
                        if (!image.isEmpty()) loadArtwork(image, artistBanner);
                    } catch (Exception ignored) { }
                });
            }
        }
        updatePlayButton();
    }

    private MusicTrack findTrack(String id) {
        for (MusicTrack track : visibleTracks) if (track.id.equals(id)) return track;
        if (currentTrack != null && currentTrack.id.equals(id)) return currentTrack;
        return null;
    }

    private void updatePlayButton() {
        if (playButton != null) playButton.setText(controller != null && controller.isPlaying() ? "Ⅱ" : "▶");
    }

    private void toggleLike() {
        if (currentTrack == null) return;
        boolean liked = library.toggleLike(currentTrack);
        likeButton.setText(liked ? "♥" : "♡");
        Toast.makeText(this, liked ? "Added to liked songs" : "Removed from liked songs", Toast.LENGTH_SHORT).show();
    }

    private void showQueue() {
        if (controller == null || controller.getMediaItemCount() == 0) {
            new AlertDialog.Builder(this).setMessage("Your queue is empty.").setPositiveButton("OK", null).show();
            return;
        }
        String[] labels = new String[controller.getMediaItemCount()];
        for (int i = 0; i < labels.length; i++) {
            MediaItem item = controller.getMediaItemAt(i);
            labels[i] = (i == controller.getCurrentMediaItemIndex() ? "▶  " : "") +
                (item.mediaMetadata.title == null ? item.mediaId : item.mediaMetadata.title);
        }
        new AlertDialog.Builder(this).setTitle("Playback queue").setItems(labels, (d, which) -> controller.seekTo(which, 0))
            .setPositiveButton("Done", null).show();
    }

    private void showPlaylists() {
        List<String> names = library.getPlaylists();
        String[] options = new String[names.size() + 1];
        options[0] = "＋ Create playlist";
        for (int i = 0; i < names.size(); i++) options[i + 1] = names.get(i);
        new AlertDialog.Builder(this).setTitle("Your playlists").setItems(options, (d, which) -> {
            if (which == 0) {
                EditText input = new EditText(this);
                input.setHint("Playlist name");
                new AlertDialog.Builder(this).setTitle("New playlist").setView(input)
                    .setNegativeButton("Cancel", null).setPositiveButton("Create", (dialog, w) -> {
                        String name = input.getText().toString().trim();
                        if (!name.isEmpty()) {
                            library.createPlaylist(name);
                            showPlaylists();
                        }
                    }).show();
            } else {
                List<MusicTrack> tracks = library.getPlaylistTracks(names.get(which - 1));
                showTracks(tracks, names.get(which - 1));
            }
        }).setNegativeButton("Close", null).show();
    }

    private void addToPlaylistDialog(MusicTrack track) {
        List<String> names = library.getPlaylists();
        if (names.isEmpty()) { showPlaylists(); return; }
        String[] options = names.toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle("Add to playlist").setItems(options, (d, which) -> {
            library.addToPlaylist(options[which], track);
            Toast.makeText(this, "Added to " + options[which], Toast.LENGTH_SHORT).show();
        }).show();
    }

    private void loadLyrics() {
        if (currentTrack == null) return;
        lyricsText.setVisibility(View.VISIBLE);
        lyricsText.setText("Loading lyrics…");
        MusicTrack track = currentTrack;
        io.execute(() -> {
            String lyrics;
            try { lyrics = MusicSearchRepository.fetchLyrics(track.title, track.artist); }
            catch (Exception error) { lyrics = "Lyrics could not be loaded."; }
            String result = lyrics;
            main.post(() -> {
                syncedLyrics.clear();
                syncedLyrics.addAll(MusicLyrics.parse(result));
                lyricsText.setText(result);
                updateSyncedLyrics();
            });
        });
    }

    private void scanLocalLibrary() {
        String permission = android.os.Build.VERSION.SDK_INT >= 33
            ? Manifest.permission.READ_MEDIA_AUDIO : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{permission}, 902);
            return;
        }
        status.setText("Scanning audio indexed on this device…");
        io.execute(() -> {
            List<MusicTrack> tracks = MusicLocalScanner.scan(this);
            main.post(() -> {
                for (MusicTrack track : tracks) library.saveTrack(track);
                showTracks(tracks, "On this device");
            });
        });
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 902) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) scanLocalLibrary();
            else Toast.makeText(this, "Audio permission was not granted. You can still add individual files.", Toast.LENGTH_LONG).show();
        }
    }

    private void restoreSavedQueue() {
        if (controller == null || controller.getMediaItemCount() > 0) return;
        List<MusicTrack> saved = library.getSavedQueue();
        if (saved.isEmpty()) return;
        List<MediaItem> items = new ArrayList<>();
        for (MusicTrack track : saved) items.add(track.toMediaItem());
        int index = Math.min(library.getSavedQueueIndex(), items.size() - 1);
        controller.setMediaItems(items, index, library.getSavedQueuePosition());
        controller.prepare();
        currentTrack = saved.get(index);
        status.setText("Previous queue restored. Press play to resume.");
    }

    private void showTrackActions(MusicTrack track) {
        String[] actions = {"Play next", "Add to queue", "Add to playlist", "Download audio"};
        new AlertDialog.Builder(this).setTitle(track.title).setItems(actions, (dialog, which) -> {
            if (which == 0) enqueueTrack(track, true);
            else if (which == 1) enqueueTrack(track, false);
            else if (which == 2) addToPlaylistDialog(track);
            else downloadTrack(track);
        }).show();
    }

    private void enqueueTrack(MusicTrack track, boolean next) {
        if (controller == null) {
            Toast.makeText(this, "Player is not ready yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        library.saveTrack(track);
        if (next && controller.getMediaItemCount() > 0) {
            int index = Math.max(0, controller.getCurrentMediaItemIndex() + 1);
            controller.addMediaItem(Math.min(index, controller.getMediaItemCount()), track.toMediaItem());
        } else {
            controller.addMediaItem(track.toMediaItem());
        }
        Toast.makeText(this, next ? "Added to play next" : "Added to queue", Toast.LENGTH_SHORT).show();
    }

    private void downloadTrack(MusicTrack track) {
        try {
            long id = MusicDownloadManager.enqueue(this, track);
            Toast.makeText(this, "Download queued · " + id, Toast.LENGTH_SHORT).show();
        } catch (Exception error) {
            Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void updateSyncedLyrics() {
        if (syncedLyrics.isEmpty() || controller == null || lyricsText == null) return;
        int active = MusicLyrics.activeLine(syncedLyrics, controller.getCurrentPosition());
        int from = Math.max(0, active - 2);
        int to = Math.min(syncedLyrics.size(), from + 5);
        StringBuilder visible = new StringBuilder();
        for (int i = from; i < to; i++) {
            if (visible.length() > 0) visible.append("\n");
            visible.append(i == active ? "▶ " : "  ").append(syncedLyrics.get(i).text);
        }
        lyricsText.setText(visible.toString());
    }

    private void chooseLocalAudio() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("audio/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, 901);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != 901 || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); }
        catch (Exception ignored) { }
        String name = uri.getLastPathSegment() == null ? "Local audio" : uri.getLastPathSegment();
        MusicTrack track = new MusicTrack(uri.toString(), name, "On this device", "",
            "", uri.toString(), 0, true);
        library.saveTrack(track);
        playTracks(java.util.Collections.singletonList(track), 0);
    }

    private void loadArtwork(String source, ImageView target) {
        if (source == null || source.isEmpty()) {
            target.setImageDrawable(null);
            target.setBackground(round(PANEL_ALT, 12));
            return;
        }
        io.execute(() -> {
            try (InputStream stream = MusicArtworkCache.open(this, source)) {
                Bitmap bitmap = BitmapFactory.decodeStream(stream);
                if (bitmap != null) main.post(() -> target.setImageBitmap(bitmap));
            } catch (Exception ignored) { }
        });
    }

    private final Runnable updateProgress = new Runnable() {
        @Override public void run() {
            if (controller != null && !seeking && seek != null) {
                long duration = controller.getDuration();
                if (duration > 0 && duration != androidx.media3.common.C.TIME_UNSET) {
                    seek.setMax((int) Math.min(Integer.MAX_VALUE, duration / 1000));
                    seek.setProgress((int) (controller.getCurrentPosition() / 1000));
                }
            }
            updateSyncedLyrics();
            if (controller != null && controller.getMediaItemCount() > 0
                    && System.currentTimeMillis() - lastQueueSaveMs > 5000) {
                List<MusicTrack> queue = new ArrayList<>();
                for (int i = 0; i < controller.getMediaItemCount(); i++) {
                    MediaItem item = controller.getMediaItemAt(i);
                    MusicTrack track = findTrack(item.mediaId);
                    if (track == null) track = new MusicTrack(item.mediaId,
                        item.mediaMetadata.title == null ? "Unknown track" : item.mediaMetadata.title.toString(),
                        item.mediaMetadata.artist == null ? "Unknown artist" : item.mediaMetadata.artist.toString(),
                        item.mediaMetadata.albumTitle == null ? "" : item.mediaMetadata.albumTitle.toString(),
                        item.mediaMetadata.artworkUri == null ? "" : item.mediaMetadata.artworkUri.toString(),
                        item.localConfiguration == null ? "" : item.localConfiguration.uri.toString(),
                        0, item.localConfiguration != null && "content".equals(item.localConfiguration.uri.getScheme()));
                    queue.add(track);
                }
                if (!queue.isEmpty()) {
                    library.saveQueue(queue, Math.max(0, controller.getCurrentMediaItemIndex()),
                        Math.max(0, controller.getCurrentPosition()));
                    lastQueueSaveMs = System.currentTimeMillis();
                }
            }
            main.postDelayed(this, 1000);
        }
    };

    private LinearLayout row() { LinearLayout v = new LinearLayout(this); v.setOrientation(LinearLayout.HORIZONTAL); return v; }
    private LinearLayout column() { LinearLayout v = new LinearLayout(this); v.setOrientation(LinearLayout.VERTICAL); return v; }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView v = new TextView(this); v.setText(value); v.setTextSize(size); v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return v;
    }
    private Button button(String value) {
        Button b = new Button(this); b.setText(value); b.setTextColor(TEXT); b.setTextSize(11);
        b.setAllCaps(false); b.setPadding(dp(5), 0, dp(5), 0); b.setBackground(round(PANEL_ALT, 13)); return b;
    }
    private android.graphics.drawable.GradientDrawable round(int color, int radius) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    @Override protected void onDestroy() {
        main.removeCallbacks(updateProgress);
        if (controller != null) controller.removeListener(playerListener);
        if (controllerFuture != null) MediaController.releaseFuture(controllerFuture);
        io.shutdownNow();
        if (library != null) library.close();
        super.onDestroy();
    }
}
