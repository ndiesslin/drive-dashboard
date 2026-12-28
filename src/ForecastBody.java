package local.drive.dashboard;

import java.io.*;
import java.nio.charset.StandardCharsets;

final class ForecastBody {
  static String read(InputStream input) throws IOException {
    byte[] block = new byte[4096];
    ByteArrayOutputStream out = new ByteArrayOutputStream(4096);
    int count;
    while ((count = input.read(block)) != -1) {
      if (out.size() + count > 65536) throw new IOException("Forecast response too large");
      out.write(block, 0, count);
    }
    return out.toString(StandardCharsets.UTF_8.name());
  }
}
