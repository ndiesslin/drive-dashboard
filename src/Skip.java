package local.drive.dashboard;

import java.util.Locale;
import java.util.regex.*;

/** A signed interval is valid only when advertised by the player or explicitly requested. */
final class Skip {
  private static final Pattern INTERVAL =
      Pattern.compile("(?<![0-9.])([1-9][0-9]{0,2})\\s*(?:s|secs?|seconds?)\\b");

  static int advertised(String label) {
    String text = label.toLowerCase(Locale.ROOT);
    Matcher match = INTERVAL.matcher(text);
    if (!match.find()) return 0;
    int seconds = Integer.parseInt(match.group(1));
    if (seconds > 300 || match.find()) return 0;
    if (text.matches(".*\\b(rewind|back|backward|backwards)\\b.*")) return -seconds;
    if (text.matches(".*\\b(forward|forwards|ahead)\\b.*")) return seconds;
    return 0;
  }

  static long target(long position, long ageMs, float rate, long duration, int seconds) {
    if (position < 0) return -1;
    long current = position + Math.round(Math.max(0, ageMs) * (double) rate);
    long target = Math.max(0, current + seconds * 1000L);
    return duration > 0 ? Math.min(target, duration) : target;
  }
}
