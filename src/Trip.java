package local.drive.dashboard;

/** Integrates sequential GPS speeds. No coordinates or journey history. */
final class Trip {
  double meters, seconds, stopped;
  float peak;
  private float previous = -1;
  private long previousTime = -1;

  Trip(double meters, double seconds, double stopped, float peak) {
    this.meters = meters;
    this.seconds = seconds;
    this.stopped = stopped;
    this.peak = peak;
  }

  void gap() {
    previous = -1;
    previousTime = -1;
  }

  void add(long millis, float speed) {
    if (!Float.isFinite(speed) || speed < 0) {
      gap();
      return;
    }
    if (millis <= previousTime) return;
    double dt = (millis - previousTime) / 1000.0;
    if (previous >= 0 && dt <= 5) {
      double mean = 0.5 * (speed + previous);
      seconds += dt;
      if (mean >= 1) meters += mean * dt;
      else stopped += dt;
    }
    peak = Math.max(peak, speed);
    previous = speed;
    previousTime = millis;
  }
}
