package local.drive.dashboard;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.Configuration;
import android.provider.Settings;
import android.widget.*;
import java.util.*;

final class Options {
  final Home home;
  final SharedPreferences p;

  Options(Home a) {
    home = a;
    p = a.p;
  }

  int systemMode() {
    return home.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
  }

  String signal() {
    switch (systemMode()) {
      case Configuration.UI_MODE_NIGHT_YES:
        return "Night";
      case Configuration.UI_MODE_NIGHT_NO:
        return "Day";
      default:
        return "Unknown";
    }
  }

  int brightnessSignal() {
    try {
      return Settings.System.getInt(
          home.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, -1);
    } catch (RuntimeException e) {
      return -1;
    }
  }

  private Boolean lastDay;

  boolean day() {
    if (home.flag("followDimmer")) {
      int off = p.getInt("lightsOff", -1), on = p.getInt("lightsOn", -1);
      lastDay =
          Schedule.dimmerDay(
              brightnessSignal(), off, on, lastDay != null ? lastDay : home.flag("day"));
      return lastDay;
    }
    if (home.flag("followSystem")) {
      int mode = systemMode();
      if (mode == Configuration.UI_MODE_NIGHT_YES) return false;
      if (mode == Configuration.UI_MODE_NIGHT_NO) return true;
    }
    if (!home.flag("auto")) return home.flag("day");
    Calendar c = Calendar.getInstance();
    return Schedule.daytime(
        c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE),
        p.getInt("sunrise", 420),
        p.getInt("sunset", 1140));
  }

  void manual() {
    p.edit()
        .putBoolean("day", !day())
        .putBoolean("followDimmer", false)
        .putBoolean("followSystem", false)
        .putBoolean("auto", false)
        .apply();
    home.themeChanged();
  }

  String time(int m) {
    return String.format(Locale.US, "%02d:%02d", m / 60, m % 60);
  }

  void chooseTime(boolean start, int day) {
    int m = start ? p.getInt("sunrise", 420) : p.getInt("sunset", 1140);
    TimePickerDialog dialog =
        new TimePickerDialog(
            home,
            (v, h, min) -> {
              int t = h * 60 + min;
              if (start) chooseTime(false, t);
              else if (t == day) home.toast("Pick different times for light and dark");
              else {
                p.edit()
                    .putInt("sunrise", day)
                    .putInt("sunset", t)
                    .putBoolean("followDimmer", false)
                    .putBoolean("followSystem", false)
                    .putBoolean("auto", true)
                    .apply();
                home.themeChanged();
              }
            },
            m / 60,
            m % 60,
            true);
    dialog.setTitle(start ? "Light mode starts" : "Dark mode starts");
    dialog.show();
  }

  void display() {
    String[] entries = {
      "Light",
      "Dark",
      "Schedule · " + time(p.getInt("sunrise", 420)) + " – " + time(p.getInt("sunset", 1140)),
      "Follow Android · " + signal(),
      "Headlights · calibrate"
    };
    new AlertDialog.Builder(home)
        .setTitle("Display mode")
        .setSingleChoiceItems(
            entries,
            home.flag("followDimmer")
                ? 4
                : home.flag("followSystem") ? 3 : home.flag("auto") ? 2 : day() ? 0 : 1,
            (d, i) -> {
              d.dismiss();
              if (i == 4) calibrate();
              else if (i == 2) chooseTime(true, 0);
              else if (i == 3) {
                p.edit().putBoolean("followDimmer", false).putBoolean("followSystem", true).apply();
                home.themeChanged();
                home.toast("Follows Android night mode when available");
              } else {
                p.edit()
                    .putBoolean("day", i == 0)
                    .putBoolean("followDimmer", false)
                    .putBoolean("followSystem", false)
                    .putBoolean("auto", false)
                    .apply();
                home.themeChanged();
              }
            })
        .show();
  }

  void calibrate() {
    new AlertDialog.Builder(home)
        .setTitle("Headlights off · 1 of 2")
        .setMessage(
            "While parked, switch the headlights off. Wait for the display to settle. Leave the"
                + " brightness controls alone during both steps.")
        .setNegativeButton("Cancel", null)
        .setPositiveButton(
            "Record off",
            (d, i) -> {
              int off = brightnessSignal(), mode = systemMode();
              new AlertDialog.Builder(home)
                  .setTitle("Headlights on · 2 of 2")
                  .setMessage(
                      "Off reading · "
                          + signal()
                          + " · brightness "
                          + off
                          + "\n\nSwitch the headlights on and wait for the screen to settle.")
                  .setNegativeButton("Cancel", null)
                  .setPositiveButton("Record on", (di, j) -> calibrationResult(mode, off))
                  .show();
            })
        .show();
  }

  void calibrationResult(int mode, int off) {
    int on = brightnessSignal();
    boolean androidNight =
        mode == Configuration.UI_MODE_NIGHT_NO && systemMode() == Configuration.UI_MODE_NIGHT_YES;
    boolean dim = Schedule.canCalibrate(off, on);
    AlertDialog.Builder dialog = new AlertDialog.Builder(home);
    if (!androidNight && !dim) {
      dialog
          .setTitle("No clear headlight signal")
          .setMessage(
              "Android did not switch from day to night. Brightness went from "
                  + off
                  + " to "
                  + on
                  + ". Your display mode is unchanged. Try again or use a schedule.")
          .setNegativeButton("Close", null)
          .setPositiveButton("Retry", (d, i) -> calibrate())
          .show();
      return;
    }
    dialog
        .setTitle(androidNight ? "Android night mode detected" : "Brightness change detected")
        .setMessage(
            androidNight
                ? "Use Android day and night mode to follow your lights?"
                : "Lights off · "
                    + off
                    + "\nLights on · "
                    + on
                    + "\n\n"
                    + "Use Android brightness to switch themes? Manual or automatic brightness"
                    + " changes can also switch the theme.")
        .setNegativeButton("Cancel", null)
        .setPositiveButton(
            "Use signal",
            (d, i) -> {
              lastDay = false;
              p.edit()
                  .putBoolean("followDimmer", !androidNight)
                  .putBoolean("followSystem", androidNight)
                  .putBoolean("auto", false)
                  .putBoolean("day", false)
                  .putInt("lightsOff", off)
                  .putInt("lightsOn", on)
                  .apply();
              home.themeChanged();
            })
        .show();
  }

  void brightness() {
    SeekBar bar = new SeekBar(home);
    bar.setMax(100);
    bar.setProgress(p.getInt("brightness", 100));
    bar.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onProgressChanged(SeekBar b, int x, boolean user) {
            applyBrightness(x);
          }

          public void onStartTrackingTouch(SeekBar b) {}

          public void onStopTrackingTouch(SeekBar b) {}
        });
    new AlertDialog.Builder(home)
        .setTitle("Dashboard brightness")
        .setView(bar)
        .setPositiveButton(
            "Save", (d, i) -> p.edit().putInt("brightness", bar.getProgress()).apply())
        .setNeutralButton("Use system", (d, i) -> p.edit().remove("brightness").apply())
        .setNegativeButton("Cancel", null)
        .setOnDismissListener(d -> applyBrightness(p.getInt("brightness", -1)))
        .show();
  }

  void applyBrightness(int value) {
    android.view.WindowManager.LayoutParams lp = home.getWindow().getAttributes();
    lp.screenBrightness = value < 0 ? -1 : Math.max(.08f, value / 100f);
    home.getWindow().setAttributes(lp);
  }

  void volumeMode() {
    Home.VolumeMode[] modes = Home.VolumeMode.values();
    String[] labels = new String[modes.length];
    for (int i = 0; i < modes.length; i++) labels[i] = modes[i].label;
    new AlertDialog.Builder(home)
        .setTitle("Volume control")
        .setSingleChoiceItems(
            labels,
            home.volumeMode().ordinal(),
            (dialog, i) -> {
              p.edit().putString("volumeMode", modes[i].name()).apply();
              dialog.dismiss();
              if (home.audio.isVolumeFixed())
                home.toast("Android reports fixed volume. Use the physical controls.");
            })
        .show();
  }

  void menu() {
    String[] items = {
      "Device diagnostics",
      "Display mode · "
          + (home.flag("followDimmer")
              ? "headlights"
              : home.flag("followSystem")
                  ? "Android · " + signal()
                  : home.flag("auto") ? "scheduled" : day() ? "light" : "dark"),
      "Volume control · " + home.volumeMode().label,
      "OBD-II speed & RPM",
      "Startup app · " + startName(),
      "Navigation app · " + appName("maps", "System"),
      "Restore suggested pins",
      "Back up settings",
      "Restore settings",
      "Driver side · " + (home.flag("right") ? "right" : "left"),
      "Clock · " + (home.flag("clock24") ? "24 hour" : "12 hour"),
      "Low memory mode · " + (home.flag("lite") ? "on" : "off"),
      "Android settings"
    };
    new AlertDialog.Builder(home)
        .setTitle("Preferences")
        .setItems(
            items,
            (d, i) -> {
              switch (i) {
                case 0:
                  Support.report(home);
                  break;
                case 1:
                  display();
                  break;
                case 2:
                  volumeMode();
                  break;
                case 3:
                  home.tach.settings();
                  break;
                case 4:
                  home.apps(-2);
                  break;
                case 5:
                  home.apps(-3);
                  break;
                case 6:
                  DockDefaults.confirm(home);
                  break;
                case 7:
                  Support.choose(home, Support.SAVE);
                  break;
                case 8:
                  Support.choose(home, Support.LOAD);
                  break;
                case 9:
                  home.flip("right");
                  break;
                case 10:
                  home.flip("clock24");
                  break;
                case 11:
                  home.flip("lite");
                  home.toast(
                      home.flag("lite")
                          ? "Slower updates and hourly weather"
                          : "Standard refresh rates");
                  break;
                case 12:
                  home.start(new Intent(Settings.ACTION_SETTINGS));
                  break;
              }
            })
        .show();
  }

  String appName(String key, String fallback) {
    ComponentName c = ComponentName.unflattenFromString(p.getString(key, ""));
    if (c != null)
      try {
        return home.getPackageManager()
            .getActivityInfo(c, 0)
            .loadLabel(home.getPackageManager())
            .toString();
      } catch (Exception ignored) {
      }
    return fallback;
  }

  String startName() {
    return appName("startup", "None");
  }

  int boot() {
    return Settings.Global.getInt(home.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
  }

  void startup() {
    if (!p.contains("startup") || !home.getIntent().hasCategory(Intent.CATEGORY_HOME)) return;
    int current = boot();
    if (current < 0 || current == p.getInt("started", -1)) return;
    ComponentName c = ComponentName.unflattenFromString(p.getString("startup", ""));
    if (c == null || !home.available(c)) return;
    p.edit().putInt("started", current).apply();
    home.toast("Opening " + startName() + " in 5 seconds. Touch to cancel.");
    home.h.postDelayed(launch, 5000);
  }

  final Runnable launch = this::open;

  void open() {
    if (!home.live || !home.hasWindowFocus()) return;
    ComponentName c = ComponentName.unflattenFromString(p.getString("startup", ""));
    if (home.available(c)) home.launch(c);
  }

  static final class Entry {
    final String label;
    final int icon;
    final ComponentName component;

    Entry(ResolveInfo app, PackageManager pm) {
      component = new ComponentName(app.activityInfo.packageName, app.activityInfo.name);
      label = app.loadLabel(pm).toString();
      icon = Icons.app(label);
    }
  }

  private List<Entry> drawerCache;
  // One owner from the initial tap through loading, display and dismissal.
  private AlertDialog drawerWindow;
  private GridView drawerGrid;

  private boolean canDisplay() {
    return home.live && !home.isFinishing() && !home.isDestroyed();
  }

  void invalidateApps() {
    drawerCache = null;
    AlertDialog previous = drawerWindow;
    drawerWindow = null;
    drawerGrid = null;
    if (previous != null && !home.isDestroyed() && previous.isShowing()) previous.dismiss();
  }

  void refreshDrawerTheme() {
    if (drawerGrid == null) return;
    drawerGrid.setBackgroundColor(home.bg);
    drawerGrid.invalidateViews();
  }

  void drawer(int slot) {
    if (!canDisplay() || drawerWindow != null) return;
    if (drawerCache != null) {
      displayDrawer(slot, drawerCache);
      return;
    }
    PackageManager pm = home.getPackageManager();
    AlertDialog loading = new AlertDialog.Builder(home).setMessage("Loading apps…").create();
    drawerWindow = loading;
    Runnable wait =
        () -> {
          if (drawerWindow == loading && canDisplay()) loading.show();
        };
    home.h.postDelayed(wait, 180);
    loading.setOnCancelListener(
        d -> {
          if (drawerWindow == loading) drawerWindow = null;
        });
    new Thread(
            () -> {
              List<Entry> entries = new ArrayList<>();
              try {
                for (ResolveInfo r :
                    pm.queryIntentActivities(
                        new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
                  if (r.activityInfo.exported
                      && !r.activityInfo.packageName.equals(home.getPackageName()))
                    try {
                      entries.add(new Entry(r, pm));
                    } catch (RuntimeException ignored) {
                    }
                }
                java.text.Collator order = java.text.Collator.getInstance();
                entries.sort((a, b) -> order.compare(a.label, b.label));
              } catch (RuntimeException ignored) {
              }
              home.h.post(
                  () -> {
                    home.h.removeCallbacks(wait);
                    if (drawerWindow != loading) return;
                    drawerWindow = null;
                    if (!canDisplay()) return;
                    if (loading.isShowing()) loading.dismiss();
                    if (entries.isEmpty()) {
                      home.toast("No apps available");
                      return;
                    }
                    drawerCache = entries;
                    displayDrawer(slot, entries);
                  });
            },
            "Read app labels")
        .start();
  }

  private void displayDrawer(int slot, List<Entry> list) {
    AlertDialog dialog =
        new AlertDialog.Builder(home)
            .setTitle(
                slot >= 0
                    ? "Pin an app"
                    : slot == -2 ? "Open after boot" : slot == -3 ? "Navigation app" : "Apps")
            .setNegativeButton("Close", null)
            .create();
    GridView grid = new GridView(home);
    drawerWindow = dialog;
    drawerGrid = grid;
    dialog.setOnDismissListener(
        d -> {
          if (drawerWindow == dialog) {
            drawerWindow = null;
            drawerGrid = null;
          }
        });
    grid.setNumColumns(4);
    grid.setBackgroundColor(home.bg);
    grid.setAdapter(
        new BaseAdapter() {
          public int getCount() {
            return list.size();
          }

          public Object getItem(int i) {
            return i < list.size() ? list.get(i) : null;
          }

          public long getItemId(int i) {
            return i;
          }

          public android.view.View getView(
              int i, android.view.View recycled, android.view.ViewGroup group) {
            TextView t = recycled == null ? new TextView(home) : (TextView) recycled;
            if (recycled == null) {
              t.setGravity(17);
              t.setMaxLines(2);
              t.setEllipsize(android.text.TextUtils.TruncateAt.END);
              t.setLayoutParams(new AbsListView.LayoutParams(-1, home.unit * 5));
            }
            if (recycled == null || t.getCurrentTextColor() != home.fg) {
              t.setTextColor(home.fg);
              home.plain(t);
            }
            Entry app = list.get(i);
            t.setText(app.label);
            home.icon(t, app.icon);
            return t;
          }
        });
    grid.setOnItemClickListener(
        (parent, v, i, id) -> {
          ComponentName c = null;
          if (i < list.size()) {
            c = list.get(i).component;
          }
          dialog.dismiss();
          if (slot == -1) {
            home.launch(c);
            return;
          }
          String key = slot >= 0 ? "pin" + slot : slot == -2 ? "startup" : "maps";
          SharedPreferences.Editor e =
              p.edit().putString(key, c == null ? "" : c.flattenToString());
          if (slot == -2) {
            e.putInt("started", boot());
            home.toast(c == null ? "Startup disabled" : "Opens once after reboot when set as Home");
          }
          e.apply();
          home.layout();
        });
    if (slot != -1)
      dialog.setButton(
          AlertDialog.BUTTON_NEUTRAL,
          slot >= 0 ? "Clear slot" : slot == -2 ? "Disable" : "Use system",
          (d, i) -> {
            String key = slot >= 0 ? "pin" + slot : slot == -2 ? "startup" : "maps";
            if (slot >= 0) p.edit().putString(key, "").apply();
            else p.edit().remove(key).apply();
            home.layout();
          });
    dialog.setView(grid);
    dialog.show();
    dialog
        .getWindow()
        .setLayout((int) (home.base.getWidth() * .91), (int) (home.base.getHeight() * .94));
  }
}
