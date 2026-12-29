package local.drive.dashboard;

import java.util.Locale;

final class Icons {
  // Each level selects one vector in res/drawable/symbols.xml.
  private static final int APPS = 0;
  private static final int EXITRIGHT = 1;
  private static final int FILES = 2;
  private static final int GENERIC = 3;
  private static final int LEFT = 4;
  private static final int MAPS = 5;
  private static final int MUSIC = 6;
  private static final int PHONE = 7;
  private static final int PIN = 8;
  private static final int RADIO = 9;
  private static final int RIGHT = 10;
  private static final int SETTINGS = 11;
  private static final int SLIDERS = 12;
  private static final int TRIP = 13;
  private static final int VIDEO = 14;
  private static final int WAZE = 15;

  static int symbol(String id) {
    switch (id) {
      case "sliders":
        return SLIDERS;
      case "trip":
        return TRIP;
      case "exitright":
        return EXITRIGHT;
      case "right":
        return RIGHT;
      case "left":
        return LEFT;
      case "waze":
        return WAZE;
      default:
        return MAPS;
    }
  }

  static int app(String name) {
    String s = name.toLowerCase(Locale.ROOT);
    if (s.equals("pin")) return PIN;
    if (s.equals("apps")) return APPS;
    if (s.contains("nav") || s.contains("map") || s.contains("waze") || s.contains("igo"))
      return MAPS;
    if (s.contains("radio") || s.equals("fm") || s.startsWith("dab")) return RADIO;
    if (s.contains("music")
        || s.contains("spotify")
        || s.contains("audio")
        || s.contains("podcast")) return MUSIC;
    if (s.contains("phone") || s.contains("bluetooth") || s.contains("dial")) return PHONE;
    if (s.contains("video") || s.contains("youtube") || s.contains("vlc")) return VIDEO;
    if (s.contains("settings")) return SETTINGS;
    if (s.contains("files")) return FILES;
    return GENERIC;
  }
}
