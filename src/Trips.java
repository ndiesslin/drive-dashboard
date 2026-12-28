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
    if (instance == null) {
      SharedPreferences file = c.getSharedPreferences("trips", 0);
      instance = new Trips(file, c.getSharedPreferences("dashboard", 0));
    }
    return instance;
  }

  Trips(SharedPreferences prefs, SharedPreferences legacy) {
    boolean migrate = !prefs.contains("date");
    SharedPreferences from = migrate ? legacy : prefs;
    p = prefs;
    current = load(from, "");
    unclassified =
        from.getFloat("previousTime", from.contains("stopped") ? 0 : (float) current.seconds);
    date = from.getInt("date", 0);
    today = load(from, "daily");
    // A new day (including first install) already saves the migrated counters.
    if (!rollover() && migrate) save();
  }

  static double value(SharedPreferences from, String key) {
    if (from.contains(key + ".bits"))
      return Double.longBitsToDouble(from.getLong(key + ".bits", 0));
    return from.getFloat(key, 0);
  }

  Trip load(SharedPreferences from, String k) {
    return new Trip(
        value(from, k + "meters"),
        value(from, k + "seconds"),
        value(from, k + "stopped"),
        from.getFloat(k + "top", 0));
  }

  private Calendar calendar = Calendar.getInstance();

  void timeChanged() {
    calendar = Calendar.getInstance();
    rollover();
  }

  boolean rollover() {
    Calendar c = calendar;
    c.setTimeInMillis(System.currentTimeMillis());
    int day = c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR);
    if (day == date) return false;
    today = new Trip(0, 0, 0, 0);
    date = day;
    save();
    return true;
  }

  void store(SharedPreferences.Editor e, String k, Trip t) {
    e.putLong(k + "meters.bits", Double.doubleToLongBits(t.meters))
        .putLong(k + "seconds.bits", Double.doubleToLongBits(t.seconds))
        .putLong(k + "stopped.bits", Double.doubleToLongBits(t.stopped))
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
    return l.hasAccuracy() && FixPolicy.accept(age, l.getAccuracy(), false);
  }

  void record(Location l) {
    if (!fresh(l)) return;
    rollover();
    long ms = l.getElapsedRealtimeNanos() / 1000000;
    float v = l.hasSpeed() ? l.getSpeed() : -1;
    current.add(ms, v);
    today.add(ms, v);
    if (ms - saved >= 30000) save();
  }
}
