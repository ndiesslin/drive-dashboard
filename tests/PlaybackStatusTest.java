package local.drive.dashboard;

import static local.drive.dashboard.PlaybackStatus.*;

public class PlaybackStatusTest {
  public static void main(String[] args) {
    PlaybackStatus s = new PlaybackStatus();
    assert s.current == UNKNOWN;
    s.requested(PLAYING, 1000);
    s.observe(UNKNOWN, 0, false);
    assert s.estimated && s.current == PLAYING;
    s.observe(PLAYING, 1100, true);
    assert !s.estimated && s.current == PLAYING;
    s.requested(PAUSED, 1200);
    s.observe(PLAYING, 1100, true);
    s.observe(PLAYING, 1300, true);
    s.observe(PLAYING, 20000, false);
    assert s.estimated && s.current == PAUSED;
    s.observe(PAUSED, 21500, true);
    assert !s.estimated && s.current == PAUSED;
    s.observe(PLAYING, 22500, true);
    assert !s.estimated && s.current == PLAYING;
    s.requested(PAUSED, 23000);
    s.observe(PLAYING, 25000, true);
    assert !s.estimated && s.current == PLAYING;
    s.requested(PAUSED, 26000);
    s.requested(PLAYING, 26100);
    s.observe(PAUSED, 26080, true);
    assert s.estimated && s.current == PLAYING;
    s.reset();
    assert !s.estimated && s.current == UNKNOWN;
    s.observe(PAUSED, 0, true);
    assert !s.estimated && s.current == PAUSED;
    System.out.println(
        "Playback estimates, stale reports, external changes and session reset passed");
  }
}
