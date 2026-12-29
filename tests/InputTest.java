package local.drive.dashboard;

public class InputTest {
  public static void main(String[] args) {
    assert FixPolicy.accept(-250, 60);
    assert !FixPolicy.accept(-251, 10);
    assert FixPolicy.accept(5000, 60);
    assert !FixPolicy.accept(5001, 30);
    assert !FixPolicy.accept(0, 61);
    assert !FixPolicy.accept(0, -1);
    assert !FixPolicy.accept(0, Float.NaN);
    assert Skip.advertised(null) == 0;
    assert Skip.advertised("BACK 15 SECONDS") == -15;
    assert Skip.advertised("back or forward 30s") == 0;
    assert Skip.advertised("back 15s forward 30s") == 0;
    assert Maneuver.icon("", "").equals("maps");
    assert Maneuver.icon("Turn right\nLake Ave", "").equals("right");
    System.out.println("GPS, media and navigation boundaries passed");
  }
}
