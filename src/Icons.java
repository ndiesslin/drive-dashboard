package local.drive.dashboard;

import java.util.Locale;

final class Icons {
  static int symbol(String id) {
    switch (id) {
      case "cloud":
        return R.drawable.cloud;
      case "sliders":
        return R.drawable.sliders;
      case "trip":
        return R.drawable.trip;
      case "exitright":
        return R.drawable.exitright;
      case "right":
        return R.drawable.right;
      case "left":
        return R.drawable.left;
      case "waze":
        return R.drawable.waze;
      default:
        return R.drawable.maps;
    }
  }

  static int app(String name) {
    String s = name.toLowerCase(Locale.ROOT);
    if (s.equals("pin")) return R.drawable.pin;
    if (s.equals("apps")) return R.drawable.apps;
    if (s.contains("nav") || s.contains("map") || s.contains("waze") || s.contains("igo"))
      return R.drawable.maps;
    if (s.contains("radio") || s.equals("fm") || s.startsWith("dab")) return R.drawable.radio;
    if (s.contains("music")
        || s.contains("spotify")
        || s.contains("audio")
        || s.contains("podcast")) return R.drawable.music;
    if (s.contains("phone") || s.contains("bluetooth") || s.contains("dial"))
      return R.drawable.phone;
    if (s.contains("video") || s.contains("youtube") || s.contains("vlc")) return R.drawable.video;
    if (s.contains("settings")) return R.drawable.settings;
    if (s.contains("files")) return R.drawable.files;
    return R.drawable.generic;
  }
}
