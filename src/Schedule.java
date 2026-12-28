package local.drive.dashboard;

final class Schedule {
  static boolean canCalibrate(int off, int on) {
    return off >= 0 && on >= 0 && Math.abs(off - on) >= 5;
  }

  // Require a clear move past the midpoint to prevent flicker.
  static boolean dimmerDay(int brightness, int off, int on, boolean previous) {
    if (brightness < 0 || !canCalibrate(off, on)) return previous;
    double fraction = (brightness - (double) on) / (off - (double) on);
    return fraction >= 0.6 || (fraction > 0.4 && previous);
  }

  static boolean daytime(int minute, int start, int end) {
    return start < end ? minute >= start && minute < end : minute >= start || minute < end;
  }
}
