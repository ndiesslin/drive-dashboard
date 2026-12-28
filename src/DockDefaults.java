package local.drive.dashboard;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import java.util.*;

/** Suggestions affect only this launcher's four shortcuts. Never change Android defaults. */
final class DockDefaults {
  private static final String SEEDED = "dockInitialized";

  static void initialize(Home home) {
    if (home.p.getBoolean(SEEDED, false)) return;
    for (int i = 0; i < 4; i++) {
      if (!home.p.contains("pin" + i)) {
        new Thread(
                () -> {
                  try {
                    DockDefaults suggestions = new DockDefaults(home);
                    home.h.post(
                        () -> {
                          if (home.isDestroyed() || home.p.getBoolean(SEEDED, false)) return;
                          suggestions.apply(false);
                          if (home.unit > 0) home.layout();
                        });
                  } catch (RuntimeException ignored) {
                  }
                },
                "Suggested apps")
            .start();
        return;
      }
    }
    home.p.edit().putBoolean(SEEDED, true).apply();
  }

  final Home home;
  final PackageManager pm;
  final List<ResolveInfo> apps;
  final Map<String, ComponentName> packages = new LinkedHashMap<>();
  final List<Set<String>> roles = new ArrayList<>();

  DockDefaults(Home home) {
    this.home = home;
    pm = home.getPackageManager();
    apps =
        new ArrayList<>(
            pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0));
    apps.removeIf(
        a -> !a.activityInfo.exported || home.getPackageName().equals(a.activityInfo.packageName));
    apps.sort(new ResolveInfo.DisplayNameComparator(pm));
    for (ResolveInfo r : apps) {
      ActivityInfo a = r.activityInfo;
      packages.putIfAbsent(a.packageName, new ComponentName(a.packageName, a.name));
    }
    for (int i = 0; i < 4; i++) roles.add(new LinkedHashSet<>());
    ComponentName maps = ComponentName.unflattenFromString(home.p.getString("maps", ""));
    if (home.available(maps)) {
      packages.put(maps.getPackageName(), maps);
      roles.get(0).add(maps.getPackageName());
    }
    Collections.addAll(
        roles.get(0),
        "com.google.android.apps.maps",
        "com.waze",
        "com.here.app.maps",
        "net.osmand.plus",
        "net.osmand");
    Collections.addAll(
        roles.get(1),
        "com.spotify.music",
        "com.google.android.apps.youtube.music",
        "com.google.android.music",
        "com.android.music",
        "com.maxmpz.audioplayer");
    Collections.addAll(roles.get(2), "com.google.android.dialer", "com.android.dialer");
    Collections.addAll(
        roles.get(3),
        "com.android.fmradio",
        "com.mediatek.fmradio",
        "com.microntek.radio",
        "com.syu.radio",
        "com.ts.MainUI.radio");
    // Native radio often shares a package with the Bluetooth and player activities.
    for (ResolveInfo r : apps) {
      ActivityInfo a = r.activityInfo;
      String label = r.loadLabel(pm).toString().toLowerCase(Locale.ROOT).trim();
      int role = -1;
      if (label.matches("radio|fm|fm radio|am/fm|am/fm radio|dab\\+?|dab radio")) role = 3;
      else if (label.matches("phone|dialer|bluetooth|bt phone|bluetooth phone|handsfree")) role = 2;
      else if (label.matches("music|music player|bt music|bluetooth music|audio player")) role = 1;
      else if (label.matches("navigation|maps|navigator|navi")) role = 0;
      if (role >= 0) {
        String key = new ComponentName(a.packageName, a.name).flattenToString();
        packages.put(key, new ComponentName(a.packageName, a.name));
        roles.get(role).add(key);
      }
    }
    candidates(0, new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MAPS));
    candidates(1, new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC));
    candidates(2, new Intent(Intent.ACTION_DIAL));
    Collections.addAll(roles.get(3), "tunein.player", "com.clearchannel.iheartradio.controller");
  }

  void candidates(int role, Intent i) {
    for (ResolveInfo r : pm.queryIntentActivities(i, 0))
      roles.get(role).add(r.activityInfo.packageName);
  }

  void apply(boolean replace) {
    SharedPreferences.Editor e = home.p.edit();
    Set<ComponentName> used = new HashSet<>();
    boolean[] blank = new boolean[4];
    for (int i = 0; i < 4; i++) {
      blank[i] = replace || !home.p.contains("pin" + i);
      if (!blank[i]) used.add(home.pin(i));
    }
    // Reserve all first choices before assigning fallbacks.
    for (int pass = 0; pass < 2; pass++) {
      for (int i = 0; i < 4; i++) {
        if (!blank[i]) continue;
        Collection<String> choices =
            pass == 0
                ? roles.get(i)
                : Arrays.asList(
                    "com.android.settings",
                    "com.google.android.contacts",
                    "com.android.contacts",
                    "com.google.android.documentsui",
                    "com.android.documentsui",
                    "com.google.android.deskclock",
                    "com.android.deskclock");
        for (String key : choices) {
          ComponentName c = packages.get(key);
          if (c == null || !used.add(c)) continue;
          e.putString("pin" + i, c.flattenToString());
          blank[i] = false;
          break;
        }
      }
    }
    for (int i = 0; i < 4; i++) if (blank[i]) e.putString("pin" + i, "");
    e.putBoolean(SEEDED, true).apply();
  }

  static void confirm(Home home) {
    new AlertDialog.Builder(home)
        .setTitle("Restore suggested pins?")
        .setMessage(
            "Replace all four shortcuts with available navigation, music, phone and radio apps."
                + " Missing apps use utilities such as Settings.")
        .setNegativeButton("Cancel", null)
        .setPositiveButton(
            "Restore",
            (d, i) -> {
              new DockDefaults(home).apply(true);
              home.layout();
            })
        .show();
  }
}
