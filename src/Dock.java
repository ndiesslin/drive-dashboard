package local.drive.dashboard;

import android.content.*;
import android.content.pm.*;
import android.widget.*;
import java.util.Objects;

/** Only four strings are needed to draw the dock. Never cache other apps' resources. */
final class Dock {
  private final Home home;
  private final TextView[] tiles = new TextView[4];
  private int generation;
  private final Runnable check = this::resolve;

  Dock(Home home) {
    this.home = home;
  }

  private String identity(ComponentName component) {
    return component == null
        ? ""
        : component.flattenToString()
            + ":"
            + home.getResources().getConfiguration().getLocales().toLanguageTags();
  }

  private String cached(int slot, String identity) {
    if (identity.isEmpty() || !identity.equals(home.p.getString("dockId" + slot, ""))) return "";
    return home.p.getString("dockName" + slot, "");
  }

  void build(LinearLayout row, boolean verify) {
    boolean missing = false;
    for (int i = 0; i < tiles.length; i++) {
      final int slot = i;
      TextView tile = home.label(row, "", 1, 1, () -> home.apps(slot));
      tile.setFocusable(true);
      tile.setMaxLines(1);
      tile.setOnLongClickListener(
          v -> {
            home.apps(slot);
            return true;
          });
      tiles[i] = tile;
      ComponentName c = home.pin(slot);
      String label = cached(slot, identity(c));
      if (c != null && label.isEmpty()) missing = true;
      show(slot, c, label);
    }
    // Never delay a new pin. Cached titles are usable immediately and checked on tap.
    if (verify || missing) refresh(missing ? 0 : 800);
  }

  private void show(int slot, ComponentName component, String label) {
    TextView tile = tiles[slot];
    boolean blank = component == null || label.isEmpty();
    String title = blank ? "Pin" : label;
    home.showText(tile, title);
    home.icon(tile, title);
    tile.setOnClickListener(
        v -> {
          if (blank) home.apps(slot);
          else
            home.launch(component); // Check availability again even if the cached name was valid.
        });
  }

  void stop() {
    generation++;
    home.h.removeCallbacks(check);
  }

  void refresh(long delay) {
    stop();
    if (home.live && tiles[0] != null) home.h.postDelayed(check, delay);
  }

  private void resolve() {
    if (!home.live) return;
    int request = generation;
    ComponentName[] apps = new ComponentName[4];
    String[] identities = new String[4], titles = new String[4];
    long[] times = new long[4];
    for (int i = 0; i < 4; i++) {
      apps[i] = home.pin(i);
      identities[i] = identity(apps[i]);
      titles[i] = cached(i, identities[i]);
      times[i] = home.p.getLong("dockStamp" + i, -1);
    }
    new Thread(
            () -> {
              PackageManager pm = home.getPackageManager();
              for (int i = 0; i < 4; i++) {
                ComponentName c = apps[i];
                try {
                  if (!home.available(c)) {
                    titles[i] = "";
                    continue;
                  }
                  long stamp = pm.getPackageInfo(c.getPackageName(), 0).lastUpdateTime;
                  if (titles[i].isEmpty() || times[i] != stamp) {
                    titles[i] = pm.getActivityInfo(c, 0).loadLabel(pm).toString().trim();
                    times[i] = stamp;
                  }
                } catch (PackageManager.NameNotFoundException | RuntimeException e) {
                  titles[i] = "";
                }
              }
              home.h.post(
                  () -> {
                    if (!home.live || request != generation || home.isDestroyed()) return;
                    SharedPreferences.Editor edit = null;
                    for (int i = 0; i < 4; i++) {
                      if (!Objects.equals(apps[i], home.pin(i))) continue;
                      String id = "dockId" + i, name = "dockName" + i, stamp = "dockStamp" + i;
                      if (titles[i].isEmpty()) {
                        if (!home.p.contains(id)) continue;
                        if (edit == null) edit = home.p.edit();
                        edit.remove(id).remove(name).remove(stamp);
                      } else {
                        if (titles[i].equals(cached(i, identities[i]))
                            && home.p.getLong(stamp, -1) == times[i]) continue;
                        if (edit == null) edit = home.p.edit();
                        edit.putString(id, identities[i])
                            .putString(name, titles[i])
                            .putLong(stamp, times[i]);
                      }
                      show(i, apps[i], titles[i]);
                    }
                    if (edit != null) edit.apply();
                  });
            },
            "Verify dock")
        .start();
  }
}
