package local.drive.dashboard;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.location.Location;
import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

final class Weather {
  final Home home;
  final SharedPreferences p;
  long attempt;
  boolean busy, failed;
  int generation;

  Weather(Home a) {
    home = a;
    p = a.p;
  }

  boolean enabled() {
    return p.getBoolean("weather", false);
  }

  long age() {
    return System.currentTimeMillis() - p.getLong("stamp", 0);
  }

  String temp(float c) {
    return Math.round(home.flag("km") ? c : c * 1.8 + 32) + (home.flag("km") ? "°C" : "°F");
  }

  String label() {
    if (!enabled()) return "Weather";
    if (!p.contains("stamp")) return busy ? "Updating…" : failed ? "Offline" : "Weather —";
    return temp(p.getFloat("temp", 0)) + (age() > 3600000 || age() < 0 || failed ? " · old" : "");
  }

  static String condition(int code) {
    if (code < 0) return "";
    if (code == 0) return "Clear";
    if (code < 3) return "Partly cloudy";
    if (code == 3) return "Overcast";
    if (code < 50) return "Fog";
    if (code < 56) return "Drizzle";
    if (code < 60 || code == 66 || code == 67) return "Freezing precipitation";
    if (code < 70) return "Rain";
    if (code < 80 || code == 85 || code == 86) return "Snow";
    if (code < 90) return "Rain showers";
    return "Thunderstorms";
  }

  String details() {
    if (!enabled())
      return "Allow Open-Meteo to receive approximate GPS coordinates rounded to 0.1° for weather?"
                 + " Requires GPS and internet. No route history is sent.";
    if (!p.contains("stamp"))
      return failed
          ? "Weather unavailable. Check internet and GPS."
          : "Waiting for a GPS fix and weather data.";
    StringBuilder b = new StringBuilder(label() + "  " + condition(p.getInt("condition", -1)));
    b.append("\nUpdated ")
        .append(
            java.text.DateFormat.getDateTimeInstance(3, 3).format(new Date(p.getLong("stamp", 0))));
    try {
      JSONArray times = new JSONArray(p.getString("hours", "[]")),
          rain = new JSONArray(p.getString("rain", "[]")),
          temps = new JSONArray(p.getString("temps", "[]"));
      SimpleDateFormat fmt =
          new SimpleDateFormat(home.flag("clock24") ? "HH:mm" : "h a", Locale.getDefault());
      for (int i = 0; i < times.length(); i++) {
        long millis = times.getLong(i) * 1000;
        if (millis + 3600000 < System.currentTimeMillis()) continue;
        b.append("\n")
            .append(fmt.format(new Date(millis)))
            .append("    ")
            .append(temp((float) temps.getDouble(i)));
        if (!rain.isNull(i)) b.append("    ").append(rain.getInt(i)).append("% precipitation");
      }
    } catch (JSONException ignored) {
    }
    if (failed) b.append("\nRefresh failed. Showing saved weather.");
    return b.toString();
  }

  void prompt() {
    AlertDialog.Builder dialog =
        new AlertDialog.Builder(home)
            .setTitle("Weather · Open-Meteo")
            .setMessage(details())
            .setNegativeButton("Close", null);
    if (enabled()) {
      dialog.setPositiveButton(
          "Refresh",
          (d, i) -> {
            attempt = 0;
            p.edit().putBoolean("forceWeather", true).apply();
            if (!home.permitted()) home.locate();
            else home.toast("Refresh on next GPS fix");
          });
      dialog.setNeutralButton(
          "Disable",
          (d, i) -> {
            generation++;
            SharedPreferences.Editor e = p.edit();
            for (String k :
                new String[] {
                  "weather", "temp", "condition", "stamp", "hours", "rain", "temps", "forceWeather"
                }) e.remove(k);
            e.apply();
            attempt = 0;
            failed = false;
            home.update();
          });
    } else
      dialog.setPositiveButton(
          "Enable",
          (d, i) -> {
            p.edit().putBoolean("weather", true).apply();
            attempt = 0;
            if (!home.permitted()) home.locate();
            home.update();
          });
    dialog.show();
  }

  void onFix(Location l) {
    if (!enabled() || busy || (attempt != 0 && home.now() - attempt < 300000)) return;
    if (p.contains("hours")
        && age() >= 0
        && age() < (home.flag("lite") ? 3600000 : 1800000)
        && !home.flag("forceWeather")) return;
    int token = generation;
    busy = true;
    attempt = home.now();
    String url =
        String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.1f&longitude=%.1f&current=temperature_2m,weather_code&hourly=temperature_2m,precipitation_probability&forecast_hours=6&timeformat=unixtime",
            l.getLatitude(),
            l.getLongitude());
    new Thread(
            () -> {
              HttpURLConnection c = null;
              try {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setInstanceFollowRedirects(false);
                try (Scanner sc = new Scanner(c.getInputStream(), "UTF-8")) {
                  JSONObject data = new JSONObject(sc.useDelimiter("\\A").next()),
                      current = data.getJSONObject("current"),
                      hourly = data.getJSONObject("hourly");
                  float t = (float) current.getDouble("temperature_2m");
                  int code = current.getInt("weather_code");
                  String hours = hourly.getJSONArray("time").toString(),
                      rain = hourly.getJSONArray("precipitation_probability").toString(),
                      temps = hourly.getJSONArray("temperature_2m").toString();
                  home.h.post(
                      () -> {
                        if (token == generation && enabled()) {
                          p.edit()
                              .putFloat("temp", t)
                              .putInt("condition", code)
                              .putLong("stamp", System.currentTimeMillis())
                              .putString("hours", hours)
                              .putString("rain", rain)
                              .putString("temps", temps)
                              .remove("forceWeather")
                              .apply();
                          failed = false;
                        }
                      });
                }
              } catch (Exception e) {
                home.h.post(
                    () -> {
                      if (token == generation) failed = true;
                    });
              } finally {
                if (c != null) c.disconnect();
                home.h.post(() -> busy = false);
              }
            },
            "Weather")
        .start();
  }
}
