package local.drive.dashboard;

final class Schedule {
  static boolean daytime(int minute, int start, int end) {
    return start < end ? minute >= start && minute < end : minute >= start || minute < end;
  }
}
