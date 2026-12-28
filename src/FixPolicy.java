package local.drive.dashboard;

/** Keep speed strict, while accepting a recent approximate position for the rounded forecast. */
final class FixPolicy {
  static final int SPEED_MS = 5000;

  static boolean accept(long age, float accuracy, boolean weather) {
    return age >= -250
        && age <= (weather ? 60000 : SPEED_MS)
        && accuracy >= 0
        && accuracy <= (weather ? 2000 : 60);
  }
}
