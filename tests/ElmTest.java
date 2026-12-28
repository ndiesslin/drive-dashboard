package local.drive.dashboard;

import java.io.*;
import java.nio.charset.StandardCharsets;

final class ElmTest {
  public static void main(String[] args) throws IOException {
    assert RpmProtocol.speed("010D\rSEARCHING...\r41 0D 50\r") == 80;
    assert RpmProtocol.speed("7E8 03 41 0D 00 00 00 00 00") == 0;
    assert RpmProtocol.speed("18 DA F1 10 03 41 0D 64") == 100;
    assert RpmProtocol.speed("410dff") == 255;
    assert RpmProtocol.speed("41 0C 01 02") == -1;
    assert RpmProtocol.speed("NO DATA") == -1;
    assert RpmProtocol.speed("41 0D") == -1;
    assert RpmProtocol.speed("41 0D 5Z") == -1;
    assert ElmStream.endpoint("192.168.0.10:35000").getPort() == 35000;
    assert ElmStream.endpoint("10.0.2.2:23").getPort() == 23;
    for (String invalid :
        new String[] {
          "192.168.1.2:0",
          "192.168.1.2:65536",
          "127.0.0.1:123",
          "8.8.8.8:80",
          "10.300.1.2:35000",
          "example.com:23"
        }) {
      try {
        ElmStream.endpoint(invalid);
        throw new AssertionError(invalid);
      } catch (IllegalArgumentException good) {
      }
    }
    ByteArrayInputStream fragments =
        new ByteArrayInputStream(
            "010C\r41 0C 26 48\r>41 0D 50\r>".getBytes(StandardCharsets.US_ASCII)) {
          public int read(byte[] b, int off, int n) {
            return super.read(b, off, 1);
          }
        };
    ByteArrayOutputStream sent = new ByteArrayOutputStream();
    ElmStream stream = new ElmStream(fragments, sent);
    assert RpmProtocol.parse(stream.exchange(RpmProtocol.REQUEST)) == 2450;
    assert RpmProtocol.speed(stream.exchange(RpmProtocol.SPEED)) == 80;
    assert sent.toString("US-ASCII").equals("010C\r010D\r");
    try {
      stream.exchange("010D");
      throw new AssertionError();
    } catch (EOFException good) {
    }
    System.out.println("OBD speed, endpoint and stream tests passed");
  }
}
