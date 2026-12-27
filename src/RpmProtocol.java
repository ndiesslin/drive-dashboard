package local.drive.dashboard;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** ELM text responses can be divided across any number of GATT notifications. */
final class RpmProtocol {
  static final String REQUEST = "010C";
  // One positive engine-speed response. Permit a CAN ID, length and optional CAN padding.
  private static final Pattern FRAME =
      Pattern.compile(
          "^(?:(?:[0-9A-F]{3}|[0-9A-F]{8})(?:04)?|04)?410C([0-9A-F]{4})(?:[0-9A-F]{2}){0,3}$");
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
    for (String raw : response.toUpperCase(Locale.US).split("[\\r\\n]+")) {
      String line = raw.replace(" ", "").replace("\t", "").replace("SEARCHING...", "");
      Matcher m = FRAME.matcher(line);
      if (m.matches()) return Math.round(Integer.parseInt(m.group(1), 16) / 4f);
    }
    return -1;
  }
}
