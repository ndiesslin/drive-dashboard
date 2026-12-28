package local.drive.dashboard;

import java.io.*;

public class InputTest {
  public static void main(String[] args) throws Exception {
    assert FixPolicy.accept(-5, 60, false);
    assert !FixPolicy.accept(-1000, 10, false);
    assert !FixPolicy.accept(5001, 30, false);
    assert !FixPolicy.accept(0, 100, false);
    assert FixPolicy.accept(0, 100, true);
    assert !FixPolicy.accept(61000, 100, true);
    assert !FixPolicy.accept(0, 2001, true);
    assert !FixPolicy.accept(0, Float.NaN, false);
    assert ForecastBody.read(new ByteArrayInputStream(new byte[65536])).length() == 65536;
    try {
      ForecastBody.read(new ByteArrayInputStream(new byte[65537]));
      throw new AssertionError();
    } catch (IOException good) {
    }
    assert Skip.advertised(null) == 0;
    assert Skip.advertised("BACK 15 SECONDS") == -15;
    assert Skip.advertised("back or forward 30s") == 0;
    assert Skip.advertised("back 15s forward 30s") == 0;
    assert Maneuver.icon("", "").equals("maps");
    assert Maneuver.icon("Turn right\nLake Ave", "").equals("right");
    RpmProtocol protocol = new RpmProtocol();
    assert protocol.accept("41 0D 00>41 0D FF>").equals("41 0D 00");
    assert protocol.accept("41 0D 01>").equals("41 0D 01");
    try {
      protocol.accept(new String(new char[2049]));
      throw new AssertionError();
    } catch (IllegalArgumentException good) {
    }
    System.out.println("GPS, weather, media and parser boundary tests passed");
  }
}
