package local.drive.dashboard;

public class RpmTest {
  public static void main(String[] args) {
    RpmProtocol p = new RpmProtocol();
    assert p.accept("010C\rSEARCHING...\r41 0") == null;
    assert p.accept("c 1A F") == null;
    assert RpmProtocol.parse(p.accept("8\r>")) == 1726;
    assert RpmProtocol.parse(p.accept("410C0000\r>")) == 0;
    assert RpmProtocol.parse("7E8 04 41 0C 2E E0 00 00 00") == 3000;
    assert RpmProtocol.parse("18 DA F1 10 04 41 0C 0C 80") == 800;
    assert RpmProtocol.parse("NO DATA") == -1;
    assert RpmProtocol.parse("410C01") == -1;
    assert RpmProtocol.parse("41 0D 2E E0") == -1;
    assert RpmProtocol.parse("7F 01 12") == -1;
    assert RpmProtocol.parse("41 0C ZZ 09") == -1;
    System.out.println("RPM decoding and fragmented replies passed");
  }
}
