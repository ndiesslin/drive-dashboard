package local.drive.dashboard;

import android.app.AlertDialog;
import android.media.MediaMetadata;
import android.media.session.*;
import android.view.KeyEvent;
import android.widget.TextView;
import java.util.Locale;

final class Playback {
  final Home home;
  TextView back, forward;
  private final PlaybackStatus status = new PlaybackStatus();
  boolean phone;
  private int generation;
  private String modeKey;
  private MediaSession.Token rendered;
  private Action earlier, later;

  Playback(Home home) {
    this.home = home;
  }

  static class Action {
    final int seconds;
    final String custom;

    Action(int seconds, String custom) {
      this.seconds = seconds;
      this.custom = custom;
    }
  }

  static boolean active(PlaybackState s) {
    if (s == null) return false;
    switch (s.getState()) {
      case PlaybackState.STATE_PLAYING:
      case PlaybackState.STATE_BUFFERING:
      case PlaybackState.STATE_FAST_FORWARDING:
      case PlaybackState.STATE_REWINDING:
      case PlaybackState.STATE_SKIPPING_TO_NEXT:
      case PlaybackState.STATE_SKIPPING_TO_PREVIOUS:
        return true;
      default:
        return false;
    }
  }

  static boolean seekable(PlaybackState st) {
    return st != null
        && (st.getActions() & PlaybackState.ACTION_SEEK_TO) != 0
        && st.getPosition() >= 0;
  }

  void options() {
    String key = modeKey;
    String[] modes = {
      "Automatic",
      "Phone / Zlink · match skip labels",
      "Podcast · −15s / +30s",
      "Podcast · −30s / +30s",
      "Previous / next"
    };
    new AlertDialog.Builder(home)
        .setTitle(
            rendered == null ? "Controls without a media session" : "Controls for this player")
        .setSingleChoiceItems(
            modes,
            home.p.getInt(key, 0),
            (d, i) -> {
              d.dismiss();
              if (i == 1) {
                phoneLabels(key, 0);
                return;
              }
              if ((i == 2 || i == 3) && key.equals("skip.external")) {
                home.toast("Use Phone / Zlink without a media session");
                return;
              }
              cancel();
              home.p.edit().putInt(key, i).apply();
              if (home.page == 0) home.media();
              if ((i == 2 || i == 3) && (earlier == null || later == null))
                home.toast("No timed seek reported. Using player controls.");
            })
        .setNegativeButton("Close", null)
        .show();
  }

  void phoneLabels(String key, int previous) {
    boolean first = previous == 0;
    int[] values = {10, 15, 30, 45, 60};
    new AlertDialog.Builder(home)
        .setTitle(first ? "Back label · match your phone" : "Forward label · match your phone")
        .setItems(
            new String[] {"10 seconds", "15 seconds", "30 seconds", "45 seconds", "60 seconds"},
            (d, i) -> {
              if (first) {
                phoneLabels(key, values[i]);
                return;
              }
              cancel();
              home.p
                  .edit()
                  .putInt(key, 1)
                  .putInt(key + ".back", previous)
                  .putInt(key + ".forward", values[i])
                  .apply();
              if (home.page == 0) home.media();
              home.toast("Labels saved. Your phone controls the skip times.");
            })
        .setNegativeButton("Cancel", null)
        .show();
  }

  private void observe(PlaybackState state, boolean callback) {
    int value = PlaybackStatus.UNKNOWN;
    if (active(state)) value = PlaybackStatus.PLAYING;
    else if (state != null
        && (state.getState() == PlaybackState.STATE_PAUSED
            || state.getState() == PlaybackState.STATE_STOPPED)) value = PlaybackStatus.PAUSED;
    status.observe(value, state == null ? 0 : state.getLastPositionUpdateTime(), callback);
  }

  void changed(MediaSession.Token token, PlaybackState state) {
    if (token.equals(rendered)) observe(state, true);
  }

  private void showStatus() {
    boolean unknown = status.current == PlaybackStatus.UNKNOWN;
    boolean on = status.current == PlaybackStatus.PLAYING;
    String label = unknown ? (phone ? "PHONE" : "MEDIA") : on ? "NOW PLAYING" : "PAUSED";
    home.showText(home.source, status.estimated ? label + " · EST." : label);
    home.showText(home.play, unknown ? "▶Ⅱ" : on ? "Ⅱ" : "▶");
    String action = unknown ? "Play or pause" : on ? "Pause" : "Play";
    if (!android.text.TextUtils.equals(home.play.getContentDescription(), action))
      home.play.setContentDescription(action);
  }

  void render(MediaController c, PlaybackState st, MediaMetadata meta) {
    MediaSession.Token token = c == null ? null : c.getSessionToken();
    if (!java.util.Objects.equals(rendered, token)) {
      cancel();
      status.reset();
      rendered = token;
    }
    String pkg = c == null ? "" : c.getPackageName();
    modeKey = c == null ? "skip.external" : "skip." + pkg;
    earlier = later = null;
    int mode = home.p.getInt(modeKey, 0);
    if (phone != (mode == 1)) status.reset();
    phone = mode == 1;
    observe(st, false);
    showStatus();
    if (phone) {
      // Label only. Leave earlier/later empty to preserve the original skip commands.
      apply(back, new Action(-home.p.getInt(modeKey + ".back", 15), null), true);
      apply(forward, new Action(home.p.getInt(modeKey + ".forward", 30), null), false);
      return;
    }
    if (st != null && mode != 4) {
      if (mode == 0 || !seekable(st)) {
        for (PlaybackState.CustomAction a : st.getCustomActions()) {
          int seconds = a == null ? 0 : Skip.advertised(a.getName());
          if (seconds < 0) earlier = new Action(seconds, a.getAction());
          if (seconds > 0) later = new Action(seconds, a.getAction());
        }
      }
      String genre = meta == null ? null : meta.getString(MediaMetadata.METADATA_KEY_GENRE);
      boolean spoken =
          pkg.contains("podcast")
              || pkg.contains("pocketcasts")
              || pkg.contains("antennapod")
              || (genre != null && genre.toLowerCase(Locale.ROOT).contains("podcast"));
      if (seekable(st) && (mode != 0 || spoken)) {
        if (earlier == null) earlier = new Action(mode == 3 ? -30 : -15, null);
        if (later == null) later = new Action(30, null);
      }
    }
    apply(back, earlier, true);
    apply(forward, later, false);
  }

  void apply(TextView view, Action action, boolean before) {
    String label =
        action == null
            ? (before ? "Ⅰ◀" : "▶Ⅰ")
            : (before ? "−" : "+") + Math.abs(action.seconds) + "s";
    String description =
        action == null
            ? (before ? "Previous" : "Next")
            : (before ? "Back " : "Forward ") + Math.abs(action.seconds) + " seconds";
    home.showText(view, label);
    if (!description.contentEquals(
        view.getContentDescription() == null ? "" : view.getContentDescription()))
      view.setContentDescription(description);
  }

  void skip(MediaController c, int direction) {
    Action a = direction < 0 ? earlier : later;
    MediaController.TransportControls t = c.getTransportControls();
    if (!c.getSessionToken().equals(rendered)) {
      home.media();
      return;
    }
    if (a == null) {
      if (direction < 0) t.skipToPrevious();
      else t.skipToNext();
      return;
    }
    PlaybackState s = c.getPlaybackState();
    if (s != null && a.custom != null) {
      for (PlaybackState.CustomAction ca : s.getCustomActions()) {
        if (ca != null
            && a.custom.equals(ca.getAction())
            && Skip.advertised(ca.getName()) == a.seconds) {
          t.sendCustomAction(ca, ca.getExtras());
          return;
        }
      }
    } else if (seekable(s)) {
      MediaMetadata m = c.getMetadata();
      long duration = m == null ? 0 : m.getLong(MediaMetadata.METADATA_KEY_DURATION);
      long age = s.getLastPositionUpdateTime() > 0 ? home.now() - s.getLastPositionUpdateTime() : 0;
      float speed = s.getState() == PlaybackState.STATE_PLAYING ? s.getPlaybackSpeed() : 0;
      t.seekTo(Skip.target(s.getPosition(), age, speed, duration, a.seconds));
      return;
    }
    home.media();
    home.toast("Timed skip unavailable");
  }

  void cancel() {
    generation++;
  }

  void toggle(MediaController c, boolean forceKey) {
    int request = ++generation;
    try {
      if (c != null && !c.getSessionToken().equals(rendered)) {
        home.media();
        return;
      }
      PlaybackState state = c == null ? null : c.getPlaybackState();
      boolean unknown = status.current == PlaybackStatus.UNKNOWN;
      // With no state, send a single toggle. Audio activity only informs the provisional icon.
      boolean pause =
          unknown ? home.audio.isMusicActive() : status.current == PlaybackStatus.PLAYING;
      long action = pause ? PlaybackState.ACTION_PAUSE : PlaybackState.ACTION_PLAY;
      boolean direct =
          !forceKey && !unknown && !phone && state != null && (state.getActions() & action) != 0;
      long now = home.now();
      if (direct) {
        if (pause) c.getTransportControls().pause();
        else c.getTransportControls().play();
      } else {
        int code =
            !forceKey && phone && !unknown
                ? (pause ? KeyEvent.KEYCODE_MEDIA_PAUSE : KeyEvent.KEYCODE_MEDIA_PLAY)
                : KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
        if (!key(c, code)) return;
      }
      if (c != null || phone) {
        status.requested(pause ? PlaybackStatus.PAUSED : PlaybackStatus.PLAYING, now);
        showStatus();
      }
      if (direct && pause) home.h.postDelayed(() -> retryPause(c, request), 900);
    } catch (RuntimeException e) {
      home.toast("Player unavailable");
    }
  }

  private void retryPause(MediaController c, int request) {
    if (request != generation
        || !home.live
        || home.page != 0
        || home.player == null
        || !home.player.getSessionToken().equals(c.getSessionToken())) return;
    try {
      // Some Android players advertise pause but only consume hardware media keys.
      if (status.estimated && active(c.getPlaybackState())) key(c, KeyEvent.KEYCODE_MEDIA_PAUSE);
      home.media();
    } catch (RuntimeException e) {
      home.toast("Player unavailable");
    }
  }

  private boolean key(MediaController c, int code) {
    KeyEvent down = new KeyEvent(KeyEvent.ACTION_DOWN, code);
    KeyEvent up = new KeyEvent(KeyEvent.ACTION_UP, code);
    if (c == null) {
      home.audio.dispatchMediaKeyEvent(down);
      home.audio.dispatchMediaKeyEvent(up);
      return true;
    }
    boolean accepted = c.dispatchMediaButtonEvent(down);
    c.dispatchMediaButtonEvent(up);
    if (!accepted) home.toast("Player did not accept the media key");
    return accepted;
  }
}
