package local.drive.dashboard;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** ELM text responses can be divided across any number of GATT notifications. */
final class RpmProtocol {
  static final String[] INIT = {"ATE0", "ATL0", "ATH0", "ATSP0"};
  static final String REQUEST = "010C";
  // One positive engine-speed response. Permit a CAN ID, length and optional CAN padding.
  private static final Pattern FRAME =
      Pattern.compile(
          "^(?:(?:[0-9A-F]{3}|[0-9A-F]{8})(?:04)?|04)?410C([0-9A-F]{4})(?:[0-9A-F]{2}){0,3}$");
  static final String SPEED = "010D";
  private static final Pattern VEHICLE_SPEED =
      Pattern.compile(
          "^(?:(?:[0-9A-F]{3}|[0-9A-F]{8})(?:03)?|03)?410D([0-9A-F]{2})(?:[0-9A-F]{2}){0,4}$");
  private static final Pattern LINES = Pattern.compile("[\\r\\n]+");
  private final StringBuilder buffer = new StringBuilder();

  String accept(String chunk) {
    int prompt = chunk.indexOf('>');
    buffer.append(prompt < 0 ? chunk : chunk.substring(0, prompt));
    if (buffer.length() > 2048) throw new IllegalArgumentException("Oversized OBD reply");
    if (prompt < 0) return null;
    String result = buffer.toString();
    buffer.setLength(0);
    return result;
  }

  static int parse(String response) {
    return decode(response, FRAME, 4);
  }

  static int speed(String response) {
    return decode(response, VEHICLE_SPEED, 1);
  }

  private static int decode(String response, Pattern pattern, float divisor) {
    for (String raw : LINES.split(response.toUpperCase(Locale.US))) {
      String line = raw.replace(" ", "").replace("\t", "").replace("SEARCHING...", "");
      Matcher m = pattern.matcher(line);
      if (m.matches()) return Math.round(Integer.parseInt(m.group(1), 16) / divisor);
    }
    return -1;
  }
}
