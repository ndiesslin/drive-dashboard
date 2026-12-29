package local.drive.dashboard;

/** Speed and trips use the same GPS freshness and accuracy thresholds. */
final class FixPolicy {
  static final int SPEED_MS = 5000;

  static boolean accept(long age, float accuracy) {
    return age >= -250 && age <= SPEED_MS && accuracy >= 0 && accuracy <= 60;
  }
}
