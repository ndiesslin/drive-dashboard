package local.drive.dashboard;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** Prompt-delimited ASCII over a selected Bluetooth SPP or Wi-Fi socket. */
final class ElmStream {
  private final InputStream input;
  private final OutputStream output;
  private final RpmProtocol parser = new RpmProtocol();
  private final byte[] packet = new byte[256];

  ElmStream(InputStream input, OutputStream output) {
    this.input = input;
    this.output = output;
  }

  String exchange(String command) throws IOException {
    output.write((command + "\r").getBytes(StandardCharsets.US_ASCII));
    output.flush();
    for (; ; ) {
      int n = input.read(packet);
      if (n < 0) throw new EOFException();
      String result = parser.accept(new String(packet, 0, n, StandardCharsets.US_ASCII));
      if (result != null) return result;
    }
  }

  // Only numeric, private IPv4 destinations. No DNS lookup or network scanning.
  static InetSocketAddress endpoint(String text) {
    if (!text.matches("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}:[0-9]{1,5}"))
      throw new IllegalArgumentException();
    String[] parts = text.split("[.:]");
    byte[] ip = new byte[4];
    for (int i = 0; i < 4; i++) {
      int value = Integer.parseInt(parts[i]);
      if (value > 255) throw new IllegalArgumentException();
      ip[i] = (byte) value;
    }
    int port = Integer.parseInt(parts[4]);
    try {
      InetAddress address = InetAddress.getByAddress(ip);
      if (!address.isSiteLocalAddress() || port < 1 || port > 65535)
        throw new IllegalArgumentException();
      return new InetSocketAddress(address, port);
    } catch (UnknownHostException e) {
      throw new IllegalArgumentException(e);
    }
  }
}
