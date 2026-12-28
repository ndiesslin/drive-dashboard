package local.drive.dashboard;

import java.util.Locale;
import java.util.regex.*;

/** A signed interval is valid only when advertised by the player or explicitly requested. */
final class Skip {
  private static final Pattern INTERVAL =
      Pattern.compile("(?<![0-9.])([1-9][0-9]{0,2})\\s*(?:s|secs?|seconds?)\\b");

  private static final Pattern BACK = Pattern.compile("\\b(rewind|back|backward|backwards)\\b");
  private static final Pattern AHEAD = Pattern.compile("\\b(forward|forwards|ahead)\\b");

  static int advertised(CharSequence label) {
    if (label == null || label.length() > 256) return 0;
    String text = label.toString().toLowerCase(Locale.ROOT);
    Matcher match = INTERVAL.matcher(text);
    if (!match.find()) return 0;
    int seconds = Integer.parseInt(match.group(1));
    if (seconds > 300 || match.find()) return 0;
    boolean back = BACK.matcher(text).find(), ahead = AHEAD.matcher(text).find();
    return back == ahead ? 0 : back ? -seconds : seconds;
  }

  static long target(long position, long ageMs, float rate, long duration, int seconds) {
    if (position < 0) return -1;
    long current = position + Math.round(Math.max(0, ageMs) * (double) rate);
    long target = Math.max(0, current + seconds * 1000L);
    return duration > 0 ? Math.min(target, duration) : target;
  }
}
