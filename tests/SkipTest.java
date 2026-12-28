package local.drive.dashboard;

public class SkipTest {
  public static void main(String[] args) {
    assert Skip.advertised("Rewind 10 seconds") == -10;
    assert Skip.advertised("Forward 45s") == 45;
    assert Skip.advertised("Next track") == 0;
    assert Skip.advertised("Skip back 1.5 seconds") == 0;
    assert Skip.target(60000, 2000, 1.5f, 120000, -15) == 48000;
    assert Skip.target(5000, 0, 0, 120000, -15) == 0;
    assert Skip.target(110000, 0, 0, 120000, 30) == 120000;
    assert Skip.target(-1, 0, 0, 120000, 30) == -1;
    System.out.println("Podcast seek and action tests passed");
  }
}
