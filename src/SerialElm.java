package local.drive.dashboard;

import android.bluetooth.*;
import android.net.*;
import java.io.*;
import java.net.*;
import java.util.UUID;
import java.util.concurrent.*;

/** All blocking operations run off the UI thread. The dashboard owns one request at a time. */
final class SerialElm {
  private final Tachometer tach;
  private final Home home;
  // Closing a blocking socket must never queue behind its read. Reuse idle threads on retry.
  private static final ExecutorService worker = Executors.newCachedThreadPool();
  private volatile Closeable connection;
  private volatile boolean stopped;
  private ElmStream stream;
  private final Runnable timeout = () -> fail("No response");
  private final Runnable next = this::request;
  private int phase;

  SerialElm(Tachometer tach, Home home) {
    this.tach = tach;
    this.home = home;
  }

  private void closeSocket() {
    Closeable c = connection;
    if (c != null)
      try {
        c.close();
      } catch (Exception ignored) {
      }
  }

  void cancel() {
    stopped = true;
    home.h.removeCallbacks(timeout);
    home.h.removeCallbacks(next);
    if (connection != null) worker.execute(this::closeSocket);
  }

  private void fail(String reason) {
    if (!stopped && tach.serial == this) tach.failed(reason);
  }

  private ElmStream connect(String address, BluetoothDevice device) throws IOException {
    if (device != null) {
      BluetoothSocket socket =
          device.createRfcommSocketToServiceRecord(
              UUID.fromString("00001101-0000-1000-8000-00805f9b34fb"));
      connection = socket;
      try {
        if (stopped) throw new InterruptedIOException();
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter != null) adapter.cancelDiscovery();
        if (stopped) throw new InterruptedIOException();
        socket.connect();
        if (stopped) throw new InterruptedIOException();
        return new ElmStream(socket.getInputStream(), socket.getOutputStream());
      } catch (IOException | RuntimeException e) {
        closeSocket();
        throw e;
      }
    }
    ConnectivityManager cm = home.getSystemService(ConnectivityManager.class);
    IOException last = null;
    for (Network network : cm.getAllNetworks()) {
      NetworkCapabilities caps = cm.getNetworkCapabilities(network);
      if (caps == null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) continue;
      Socket socket = null;
      try {
        if (stopped) throw new InterruptedIOException();
        socket = network.getSocketFactory().createSocket();
        connection = socket;
        if (stopped) {
          socket.close();
          throw new InterruptedIOException();
        }
        socket.connect(ElmStream.endpoint(address), 8000);
        socket.setTcpNoDelay(true);
        return new ElmStream(socket.getInputStream(), socket.getOutputStream());
      } catch (IOException e) {
        if (socket != null)
          try {
            socket.close();
          } catch (IOException ignored) {
          }
        if (stopped) throw e;
        last = e;
      }
    }
    if (last != null) throw last;
    throw new UnknownHostException();
  }

  void start(String address, BluetoothDevice device) {
    home.h.postDelayed(timeout, 12000);
    worker.execute(
        () -> {
          try {
            stream = connect(address, device);
            home.h.post(
                () -> {
                  if (stopped) return;
                  home.h.removeCallbacks(timeout);
                  tach.update(-1, "Starting OBD");
                  request();
                });
          } catch (UnknownHostException e) {
            home.h.post(() -> fail("Join Wi-Fi"));
          } catch (IOException | RuntimeException e) {
            home.h.post(() -> fail("Connect failed"));
          }
        });
  }

  private void request() {
    if (stopped) return;
    boolean setup = phase < RpmProtocol.INIT.length;
    String cmd = setup ? RpmProtocol.INIT[phase] : tach.command();
    home.h.postDelayed(timeout, phase == RpmProtocol.INIT.length ? 20000 : 4000);
    worker.execute(
        () -> {
          try {
            if (stopped) return;
            String reply = stream.exchange(cmd);
            home.h.post(
                () -> {
                  if (stopped) return;
                  home.h.removeCallbacks(timeout);
                  phase++;
                  home.h.postDelayed(next, setup ? 40 : tach.reading(cmd, reply));
                });
          } catch (IOException | RuntimeException e) {
            home.h.post(() -> fail("Disconnected"));
          }
        });
  }
}
