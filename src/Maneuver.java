package local.drive.dashboard;

import java.util.Locale;
import java.util.regex.*;

final class Maneuver {
  private static final Pattern DIRECTION =
      Pattern.compile(
          "^(?:(?:in )?[0-9.,]+ *(?:mi|ft|km|m|miles?|feet|meters?)\\b[ ,:·-]*)?(turn left|turn"
              + " right|exit right)\\b");

  static String icon(String title, String detail) {
    for (String part : new String[] {title, detail}) {
      if (part == null) continue;
      Matcher m = DIRECTION.matcher(part.trim().toLowerCase(Locale.ROOT));
      if (m.find()) {
        switch (m.group(1)) {
          case "turn left":
            return "left";
          case "turn right":
            return "right";
          case "exit right":
            return "exitright";
        }
      }
    }
    return "maps";
  }
}
