package local.drive.dashboard;

import java.util.Locale;

final class Maneuver {
  // Unknown instructions must not look like a confident directional arrow.
  static String icon(String title, String detail) {
    for (String part : new String[] {title, detail}) {
      String instruction =
          part.toLowerCase(Locale.ROOT)
              .trim()
              .replaceFirst("^(?:in )?[0-9.,]+ *(?:mi|ft|km|m|miles?|feet|meters?)\\b[ ,:·-]*", "");
      if (instruction.matches("^turn left\\b.*")) return "left";
      if (instruction.matches("^turn right\\b.*")) return "right";
      if (instruction.matches("^exit right\\b.*")) return "exitright";
    }
    return "maps";
  }
}
