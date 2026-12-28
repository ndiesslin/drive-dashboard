package local.drive.dashboard;

import android.content.*;
import android.database.ContentObserver;
import android.media.MediaMetadata;
import android.media.session.*;
import android.provider.Settings;
import java.util.*;

/** Subscriptions live only while Home is in the foreground. All callbacks run on its handler. */
final class Signals {
  final Home home;
  final ContentObserver brightness;
  final MediaSessionManager manager;
  final Map<MediaSession.Token, MediaController> watched = new LinkedHashMap<>();
  private boolean listening, registered, observing;
  private List<MediaController> sessions;
  private final Runnable refreshMedia = this::render;
  private final Runnable refreshRoute = this::route;

  Signals(Home home) {
    this.home = home;
    manager = home.getSystemService(MediaSessionManager.class);
    brightness =
        new ContentObserver(home.h) {
          public void onChange(boolean self) {
            if (home.flag("followDimmer")) home.themeChanged();
          }
        };
  }

  private void route() {
    if (home.live && home.route != null) home.navigation();
  }

  private void render() {
    if (home.live && home.route != null) home.media();
  }

  private void queue() {
    if (!home.live) return;
    home.h.removeCallbacks(refreshMedia);
    home.h.post(refreshMedia);
  }

  private final MediaController.Callback changes =
      new MediaController.Callback() {
        public void onMetadataChanged(MediaMetadata metadata) {
          queue();
        }

        public void onPlaybackStateChanged(PlaybackState state) {
          queue();
        }

        public void onSessionDestroyed() {
          if (home.live) sync();
        }
      };
  private final MediaSessionManager.OnActiveSessionsChangedListener active = this::replace;

  private void replace(List<MediaController> fresh) {
    replace(fresh, true);
  }

  private void replace(List<MediaController> fresh, boolean redraw) {
    if (!home.live) return;
    sessions = fresh;
    Set<MediaSession.Token> tokens = new HashSet<>();
    if (fresh != null)
      for (MediaController c : fresh) {
        if (c == null) continue;
        MediaSession.Token id = c.getSessionToken();
        tokens.add(id);
        if (!watched.containsKey(id))
          try {
            c.registerCallback(changes, home.h);
            watched.put(id, c);
          } catch (RuntimeException ignored) {
          }
      }
    Iterator<Map.Entry<MediaSession.Token, MediaController>> it = watched.entrySet().iterator();
    while (it.hasNext()) {
      Map.Entry<MediaSession.Token, MediaController> e = it.next();
      if (!tokens.contains(e.getKey())) {
        try {
          e.getValue().unregisterCallback(changes);
        } catch (RuntimeException ignored) {
        }
        it.remove();
      }
    }
    if (redraw) render();
  }

  List<MediaController> players() {
    return sessions;
  }

  void sync() {
    sync(true);
  }

  private void sync(boolean redraw) {
    ComponentName listener = new ComponentName(home, Listener.class);
    if (!listening)
      try {
        manager.addOnActiveSessionsChangedListener(active, listener, home.h);
        listening = true;
      } catch (RuntimeException ignored) {
      }
    List<MediaController> fresh = null;
    try {
      fresh = manager.getActiveSessions(listener);
    } catch (RuntimeException ignored) {
    }
    replace(fresh, redraw);
  }

  private final BroadcastReceiver receiver =
      new BroadcastReceiver() {
        public void onReceive(Context context, Intent intent) {
          if (!home.live) return;
          String action = intent.getAction();
          if (action == null) return;
          switch (action) {
            case "android.media.VOLUME_CHANGED_ACTION":
            case "android.media.STREAM_MUTE_CHANGED_ACTION":
              home.h.removeCallbacks(home.refreshVolume);
              home.h.postDelayed(home.refreshVolume, 70);
              break;
            case "android.net.conn.CONNECTIVITY_CHANGE":
              home.forecast.networkChanged();
              break;
            case Intent.ACTION_TIME_TICK:
            case Intent.ACTION_TIME_CHANGED:
            case Intent.ACTION_TIMEZONE_CHANGED:
              if (!Intent.ACTION_TIME_TICK.equals(action)) home.trips().timeChanged();
              if (home.flag("auto")) home.themeChanged();
              home.weatherChanged();
              break;
            default:
              home.packagesChanged();
          }
        }
      };

  void start() {
    Listener.changed = refreshRoute;
    IntentFilter changes = new IntentFilter();
    // Some Android 9 units omit volume broadcasts. Treat them as hints and re-read AudioManager.
    changes.addAction("android.media.VOLUME_CHANGED_ACTION");
    changes.addAction("android.media.STREAM_MUTE_CHANGED_ACTION");
    changes.addAction("android.net.conn.CONNECTIVITY_CHANGE");
    changes.addAction(Intent.ACTION_TIME_CHANGED);
    changes.addAction(Intent.ACTION_TIME_TICK);
    changes.addAction(Intent.ACTION_TIMEZONE_CHANGED);
    IntentFilter packages = new IntentFilter();
    packages.addAction(Intent.ACTION_PACKAGE_ADDED);
    packages.addAction(Intent.ACTION_PACKAGE_REMOVED);
    packages.addAction(Intent.ACTION_PACKAGE_CHANGED);
    packages.addDataScheme("package");
    try {
      home.registerReceiver(receiver, changes);
      registered = true;
      home.registerReceiver(receiver, packages);
    } catch (RuntimeException ignored) {
    }
    try {
      home.getContentResolver()
          .registerContentObserver(
              Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS), false, brightness);
      observing = true;
    } catch (RuntimeException ignored) {
    }
    // Home renders once after start(), with the current theme and fresh sessions.
    sync(false);
  }

  void stop() {
    if (Listener.changed == refreshRoute) Listener.changed = null;
    if (registered)
      try {
        home.unregisterReceiver(receiver);
      } catch (RuntimeException ignored) {
      }
    if (observing)
      try {
        home.getContentResolver().unregisterContentObserver(brightness);
      } catch (RuntimeException ignored) {
      }
    if (listening)
      try {
        manager.removeOnActiveSessionsChangedListener(active);
      } catch (RuntimeException ignored) {
      }
    registered = observing = listening = false;
    for (MediaController c : watched.values())
      try {
        c.unregisterCallback(changes);
      } catch (RuntimeException ignored) {
      }
    watched.clear();
    sessions = null;
    home.h.removeCallbacks(refreshMedia);
  }
}
