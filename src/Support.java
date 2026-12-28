package local.drive.dashboard;

import android.app.*;
import android.content.*;
import android.media.session.MediaSessionManager;
import android.net.Uri;
import android.os.*;
import android.util.DisplayMetrics;
import java.io.*;
import java.util.*;
import org.json.*;

final class Support {
  static final int REPORT = 301, SAVE = 302, LOAD = 303;
  private static final List<String> TOGGLES =
      Arrays.asList("day", "km", "auto", "right", "lite", "clock24");
  private static final List<String> PINS = Arrays.asList("pin0", "pin1", "pin2", "pin3");
  private static final List<String> HOURS = Arrays.asList("sunrise", "sunset");

  static String diagnostics(Home a) {
    ActivityManager am = a.getSystemService(ActivityManager.class);
    ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
    am.getMemoryInfo(memory);
    DisplayMetrics d = a.getResources().getDisplayMetrics();
    int sessions = -1;
    try {
      sessions =
          a.getSystemService(MediaSessionManager.class)
              .getActiveSessions(new ComponentName(a, Listener.class))
              .size();
    } catch (RuntimeException ignored) {
    }
    String gps = "Unavailable";
    try {
      gps = a.gps.isProviderEnabled("gps") ? "On" : "Off";
    } catch (RuntimeException ignored) {
    }
    String version = "?";
    try {
      version = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
    } catch (Exception ignored) {
    }
    return "Drive Dashboard "
        + version
        + "\n"
        + Build.MANUFACTURER
        + " "
        + Build.MODEL
        + "\nAndroid "
        + Build.VERSION.RELEASE
        + " · API "
        + Build.VERSION.SDK_INT
        + "\nDisplay "
        + d.widthPixels
        + " × "
        + d.heightPixels
        + " · "
        + d.densityDpi
        + " dpi"
        + "\nAvailable / total RAM "
        + memory.availMem / 1048576
        + " / "
        + memory.totalMem / 1048576
        + " MiB"
        + "\nApp PSS "
        + Debug.getPss() / 1024
        + " MiB · low RAM flag "
        + am.isLowRamDevice()
        + "\nGPS "
        + gps
        + " · permission "
        + a.permitted()
        + "\nFix "
        + (a.speed < 0
            ? "unavailable"
            : Math.max(0, a.now() - a.fix) / 1000 + " s old · ±" + Math.round(a.accuracy) + " m")
        + "\nAndroid display signal "
        + a.options.signal()
        + " · brightness "
        + a.options.brightnessSignal()
        + "\nWheel mode "
        + a.volumeMode().label
        + "\nMedia volume "
        + a.audio.getStreamVolume(Home.MUSIC)
        + " / "
        + a.volMax
        + " · fixed "
        + a.audio.isVolumeFixed()
        + "\nNotification access "
        + a.getSystemService(NotificationManager.class)
            .isNotificationListenerAccessGranted(new ComponentName(a, Listener.class))
        + "\nMedia sessions "
        + (sessions < 0 ? "unavailable" : sessions)
        + "\nNavigation notification "
        + (!Listener.route.isEmpty())
        + "\nWeather "
        + (!a.flag("weather") ? "off" : a.p.contains("stamp") ? "cached" : "waiting for data");
  }

  static void report(Home a) {
    new AlertDialog.Builder(a)
        .setTitle("Device diagnostics")
        .setMessage(diagnostics(a))
        .setPositiveButton("Export text", (d, i) -> choose(a, REPORT))
        .setNegativeButton("Close", null)
        .show();
  }

  static void choose(Home a, int op) {
    Intent intent =
        new Intent(op == LOAD ? Intent.ACTION_OPEN_DOCUMENT : Intent.ACTION_CREATE_DOCUMENT);
    intent
        .addCategory(Intent.CATEGORY_OPENABLE)
        .setType(op == REPORT ? "text/plain" : op == LOAD ? "*/*" : "application/json");
    if (op != LOAD)
      intent.putExtra(
          Intent.EXTRA_TITLE, op == REPORT ? "dashboard-diagnostics.txt" : "dashboard-backup.json");
    try {
      a.startActivityForResult(intent, op);
    } catch (Exception e) {
      a.toast("No system document picker available");
    }
  }

  static String backup(SharedPreferences p) throws JSONException {
    JSONObject j = new JSONObject().put("driveDashboard", 1);
    for (String key : TOGGLES) j.put(key, p.getBoolean(key, false));
    for (String key : PINS) j.put(key, p.getString(key, ""));
    for (String key : HOURS) j.put(key, p.getInt(key, key.equals("sunrise") ? 420 : 1140));
    j.put("followSystem", p.getBoolean("followSystem", false));
    return j.toString(2);
  }

  static void restore(Home a, String data) {
    try {
      JSONObject j = new JSONObject(data);
      if (!Integer.valueOf(1).equals(j.get("driveDashboard"))) throw new IOException();
      SharedPreferences.Editor edit = a.p.edit();
      for (String key : TOGGLES) {
        if (!(j.get(key) instanceof Boolean)) throw new IOException();
        edit.putBoolean(key, j.getBoolean(key));
      }
      for (String key : HOURS) {
        if (!(j.get(key) instanceof Integer) || j.getInt(key) < 0 || j.getInt(key) >= 1440)
          throw new IOException();
        edit.putInt(key, j.getInt(key));
      }
      if (j.getInt("sunrise") == j.getInt("sunset")) throw new IOException();
      edit.putBoolean("followDimmer", false)
          .putBoolean("followSystem", j.optBoolean("followSystem", false));
      int missing = 0;
      for (String key : PINS) {
        if (!(j.get(key) instanceof String)) throw new IOException();
        String id = j.getString(key);
        if (!id.isEmpty()) {
          ComponentName c = ComponentName.unflattenFromString(id);
          if (c == null) throw new IOException();
          if (!a.available(c)) {
            missing++;
            id = "";
          }
        }
        edit.putString(key, id);
      }
      new AlertDialog.Builder(a)
          .setTitle("Restore display and four pins?")
          .setMessage(
              "Unavailable apps will leave empty slots ("
                  + missing
                  + "). Trip data, startup apps and permissions stay unchanged.")
          .setPositiveButton(
              "Restore",
              (d, i) -> {
                edit.apply();
                a.layout();
                a.toast("Settings restored");
              })
          .setNegativeButton("Cancel", null)
          .show();
    } catch (Exception e) {
      a.toast("Invalid dashboard backup. No changes made.");
    }
  }

  static void complete(Home a, int op, Uri uri) {
    if (op < REPORT || op > LOAD || uri == null || !"content".equals(uri.getScheme())) return;
    String report = op == REPORT ? diagnostics(a) : "";
    new Thread(
            () -> {
              try {
                if (op == LOAD) {
                  try (InputStream in = a.getContentResolver().openInputStream(uri)) {
                    ByteArrayOutputStream data = new ByteArrayOutputStream();
                    byte[] buffer = new byte[2048];
                    int n;
                    while ((n = in.read(buffer)) != -1) {
                      if (data.size() + n > 32768) throw new IOException();
                      data.write(buffer, 0, n);
                    }
                    String json = data.toString("UTF-8");
                    a.runOnUiThread(
                        () -> {
                          if (!a.isFinishing() && !a.isDestroyed()) restore(a, json);
                        });
                  }
                } else {
                  String data = op == REPORT ? report : backup(a.p);
                  try (OutputStream out = a.getContentResolver().openOutputStream(uri, "wt")) {
                    out.write(data.getBytes("UTF-8"));
                  }
                  a.runOnUiThread(() -> a.toast("Export saved"));
                }
              } catch (Exception e) {
                a.runOnUiThread(() -> a.toast("Could not read or write this file"));
              }
            },
            "Dashboard documents")
        .start();
  }
}
