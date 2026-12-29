package local.drive.dashboard;

/** GPS freshness and accuracy thresholds for the speed display. */
final class FixPolicy {
  static final int SPEED_MS = 5000;

  static boolean accept(long age, float accuracy) {
    return age >= -250 && age <= SPEED_MS && accuracy >= 0 && accuracy <= 60;
  }
}
