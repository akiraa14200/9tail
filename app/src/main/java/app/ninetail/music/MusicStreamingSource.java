package app.ninetail.music;

import java.util.List;

/** Provider contract. Implementations must return playable URLs they are authorized to expose. */
public interface MusicStreamingSource {
    String getSourceId();
    List<MusicTrack> search(String query) throws Exception;
}
