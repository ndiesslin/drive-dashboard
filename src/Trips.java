package local.drive.dashboard;

import android.content.*;
import android.location.Location;
import android.os.SystemClock;
import java.util.Calendar;

/** Main-thread state shared by the launcher and optional foreground service. */
final class Trips {
  private static Trips instance;
  final SharedPreferences p;
  Trip current, today;
  int date;
  long saved;
  float unclassified;

  static Trips get(Context c) {
    if (instance == null) instance = new Trips(c.getSharedPreferences("dashboard", 0));
    return instance;
  }

  Trips(SharedPreferences prefs) {
    p = prefs;
    current = load("");
    unclassified = p.getFloat("previousTime", p.contains("stopped") ? 0 : (float) current.seconds);
    date = p.getInt("date", 0);
    today = load("daily");
    rollover();
  }

  Trip load(String k) {
    return new Trip(
        p.getFloat(k + "meters", 0),
        p.getFloat(k + "seconds", 0),
        p.getFloat(k + "stopped", 0),
        p.getFloat(k + "top", 0));
  }

  void rollover() {
    Calendar c = Calendar.getInstance();
    int day = c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR);
    if (day != date) {
      today = new Trip(0, 0, 0, 0);
      date = day;
      save();
    }
  }

  void store(SharedPreferences.Editor e, String k, Trip t) {
    e.putFloat(k + "meters", (float) t.meters)
        .putFloat(k + "seconds", (float) t.seconds)
        .putFloat(k + "stopped", (float) t.stopped)
        .putFloat(k + "top", t.peak);
  }

  void save() {
    SharedPreferences.Editor e =
        p.edit().putInt("date", date).putFloat("previousTime", unclassified);
    store(e, "", current);
    store(e, "daily", today);
    e.apply();
    saved = SystemClock.elapsedRealtime();
  }

  void reset() {
    unclassified = 0;
    current = new Trip(0, 0, 0, 0);
    save();
  }

  void gap() {
    current.gap();
    today.gap();
    save();
  }

  static boolean fresh(Location l) {
    long age = SystemClock.elapsedRealtime() - l.getElapsedRealtimeNanos() / 1000000;
    return age >= 0 && age <= 5000 && l.hasAccuracy() && l.getAccuracy() <= 60;
  }

  void record(Location l) {
    if (!fresh(l)) return;
    rollover();
    long ms = l.getElapsedRealtimeNanos() / 1000000;
    float v = l.hasSpeed() ? l.getSpeed() : -1;
    current.add(ms, v);
    today.add(ms, v);
    if (ms - saved >= 15000) save();
  }
}
