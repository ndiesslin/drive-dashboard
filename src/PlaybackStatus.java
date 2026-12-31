package local.drive.dashboard;

/** In-memory state of one media session. A key delivery is not a playback confirmation. */
final class PlaybackStatus {
  static final int UNKNOWN = 0, PLAYING = 1, PAUSED = 2;
  int current;
  boolean estimated;
  private int reported;
  private long sent;

  void reset() {
    current = reported = UNKNOWN;
    estimated = false;
    sent = 0;
  }

  void requested(int target, long now) {
    current = target;
    sent = now;
    estimated = true;
  }

  void observe(int state, long updated, boolean callback) {
    if (state == UNKNOWN) {
      if (!estimated) current = UNKNOWN;
      return;
    }
    // A late report from before a rapid second tap cannot confirm that second command.
    if (updated > 0 && updated < sent) return;
    if (estimated && state != current && state == reported) {
      // A poll can return the old state with an extrapolated position and timestamp.
      // Accept a fresh external event, but give the bridge time to process the key.
      if (!callback || updated < sent + 900) return;
    }
    current = reported = state;
    estimated = false;
  }
}
