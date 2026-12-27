package local.drive.dashboard;

public class TripTest {
  public static void main(String[] args) {
    Trip t = new Trip(0, 0, 0, 0);
    t.add(0, 10);
    t.add(1000, 20);
    t.add(1000, 20);
    assert t.meters == 15 && t.seconds == 1 && t.peak == 20;
    t.add(10100, 0);
    t.add(11100, 0);
    assert t.seconds == 2 && t.stopped == 1 && t.meters == 15;
    t.add(12100, Float.NaN);
    t.add(13100, 12);
    assert t.seconds == 2;
    t.gap();
    t.add(14100, 5);
    assert t.meters == 15;
    System.out.println("Trip tests passed");
  }
}
