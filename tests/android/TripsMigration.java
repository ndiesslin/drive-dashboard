package local.drive.dashboard;

import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

/** Count apply() calls separately from Android's asynchronous disk writes. */
public final class TripsMigration {
  static final class File {
    final Map<String, Object> data = new HashMap<>();
    int writes;

    final SharedPreferences prefs =
        (SharedPreferences)
            Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[] {SharedPreferences.class, SharedPreferences.Editor.class},
                (proxy, method, args) -> {
                  String op = method.getName();
                  if (op.equals("edit")) return proxy;
                  if (op.equals("apply")) {
                    writes++;
                    return null;
                  }
                  if (op.equals("contains")) return data.containsKey(args[0]);
                  if (op.startsWith("get")) return data.getOrDefault(args[0], args[1]);
                  if (op.startsWith("put")) {
                    data.put((String) args[0], args[1]);
                    return proxy;
                  }
                  throw new AssertionError(op);
                });
  }

  public static void main(String[] args) {
    File fresh = new File(), legacy = new File();
    int day = new Trips(fresh.prefs, legacy.prefs).date;
    if (day == 0 || fresh.writes != 1) throw new AssertionError("fresh install");
    for (int oldDay : new int[] {day, day - 1}) {
      File target = new File();
      legacy.data.put("date", oldDay);
      legacy.data.put("meters", 14.5f);
      legacy.data.put("dailymeters", 7.5f);
      Trips migrated = new Trips(target.prefs, legacy.prefs);
      double daily = oldDay == day ? 7.5 : 0;
      if (target.writes != 1 || migrated.current.meters != 14.5 || migrated.today.meters != daily)
        throw new AssertionError("legacy migration");
      Trips reloaded = new Trips(target.prefs, fresh.prefs);
      if (target.writes != 1 || reloaded.current.meters != 14.5 || reloaded.today.meters != daily)
        throw new AssertionError("reload");
      target.data.put("date", day - 1);
      Trips tomorrow = new Trips(target.prefs, legacy.prefs);
      if (target.writes != 2 || tomorrow.current.meters != 14.5 || tomorrow.today.meters != 0)
        throw new AssertionError("overnight");
    }
    System.out.println("Fresh install, migration, reload and daily rollover passed");
  }
}
