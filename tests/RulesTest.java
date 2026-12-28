package local.drive.dashboard;

public class RulesTest {
  public static void main(String[] args) {
    assert !Schedule.canCalibrate(100, 100);
    assert !Schedule.canCalibrate(-1, 50);
    assert Schedule.dimmerDay(210, 210, 60, false);
    assert !Schedule.dimmerDay(60, 210, 60, true);
    assert Schedule.dimmerDay(135, 210, 60, true);
    assert !Schedule.dimmerDay(135, 210, 60, false);
    assert !Schedule.dimmerDay(-1, 210, 60, false);
    assert Schedule.dimmerDay(40, 40, 200, false);
    assert !Schedule.daytime(419, 420, 1140);
    assert Schedule.daytime(420, 420, 1140);
    assert !Schedule.daytime(1140, 420, 1140);
    assert Schedule.daytime(10, 1200, 300);
    assert !Schedule.daytime(900, 1200, 300);
    assert Maneuver.icon("Exit 12", "Main St").equals("maps");
    assert Maneuver.icon("0.4 mi", "Exit right · Lake Ave").equals("exitright");
    assert Maneuver.icon("In 300 m turn left", "").equals("left");
    assert Maneuver.icon("Don't turn right", "").equals("maps");
    assert Maneuver.icon("Turn right onto Pine", "").equals("right");
    System.out.println("Schedule and maneuver tests passed");
  }
}
