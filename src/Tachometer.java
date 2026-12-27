package local.drive.dashboard;

import android.app.AlertDialog;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.Intent;
import android.os.*;
import android.provider.Settings;
import android.widget.ArrayAdapter;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Android 9 BLE client for explicitly selected text-based ELM adapters. */
final class Tachometer {
  private static final String ADDRESS = "rpmDevice";
  private final Home home;
  private final Handler handler = new Handler(Looper.getMainLooper());
  boolean visible;
  int rpm = -1;
  String status = "Tap to set up";
  private Session current;
  private Runnable stopScan;

  Tachometer(Home home) {
    this.home = home;
  }

  void show(boolean show) {
    visible = show;
    refresh();
  }

  void refresh() {
    disconnect();
    if (home.dial != null) {
      home.dial.setContentDescription(
          visible
              ? "RPM. Tap for OBD settings or swipe right for speed."
              : "Speed. Swipe left for RPM or tap for GPS.");
      home.dial.invalidate();
    }
    if (!visible || !home.live) return;
    String id = home.p.getString(ADDRESS, "");
    if (id.isEmpty()) {
      update(-1, "Tap to set up");
      return;
    }
    BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
    try {
      if (bt == null || !bt.isEnabled()) {
        update(-1, "Bluetooth off");
        return;
      }
      current = new Session();
      current.start(bt.getRemoteDevice(id));
    } catch (RuntimeException e) {
      disconnect();
      update(-1, "Check adapter");
    }
  }

  void update(int reading, String state) {
    rpm = reading;
    status = state;
    if (home.dial != null) home.dial.invalidate();
  }

  void disconnect() {
    if (current != null) {
      current.close();
      current = null;
    }
    rpm = -1;
  }

  void pause() {
    if (stopScan != null) stopScan.run();
    disconnect();
  }

  void settings() {
    String saved = home.p.getString(ADDRESS, "");
    AlertDialog.Builder dialog =
        new AlertDialog.Builder(home)
            .setTitle("OBD-II tachometer")
            .setMessage(
                (saved.isEmpty()
                        ? "No adapter selected."
                        : "Saved adapter · " + saved.substring(Math.max(0, saved.length() - 5)))
                    + "\n\n"
                    + "Select a Bluetooth LE OBD adapter that accepts ELM327 commands. Swipe left"
                    + " across the speed digits for RPM and right to return. Only the RPM screen"
                    + " connects.")
            .setPositiveButton("Find adapter", (d, i) -> scan())
            .setNegativeButton("Close", null);
    if (!saved.isEmpty())
      dialog.setNeutralButton(
          "Forget",
          (d, i) -> {
            home.p.edit().remove(ADDRESS).apply();
            show(false);
          });
    dialog.show();
  }

  void scan() {
    BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
    if (bt == null || !home.getPackageManager().hasSystemFeature("android.hardware.bluetooth_le")) {
      home.toast("Android does not expose Bluetooth LE on this device");
      return;
    }
    if (!bt.isEnabled()) {
      home.start(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
      return;
    }
    if (!home.permitted()) {
      home.requestPermissions(new String[] {android.Manifest.permission.ACCESS_FINE_LOCATION}, 73);
      return;
    }
    if (home.gps == null || !home.gps.isLocationEnabled()) {
      home.toast("Enable location for Bluetooth LE scans");
      home.start(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
      return;
    }
    BluetoothLeScanner scanner = bt.getBluetoothLeScanner();
    if (scanner == null) {
      home.toast("Bluetooth LE scanner unavailable");
      return;
    }
    if (stopScan != null) stopScan.run();
    disconnect();
    update(-1, "Scanning");
    List<BluetoothDevice> found = new ArrayList<>();
    ArrayAdapter<String> labels = new ArrayAdapter<>(home, android.R.layout.simple_list_item_1);
    AlertDialog dialog =
        new AlertDialog.Builder(home)
            .setTitle("Scanning for BLE adapters…")
            .setAdapter(
                labels,
                (d, index) -> {
                  BluetoothDevice picked = found.get(index);
                  home.p.edit().putString(ADDRESS, picked.getAddress()).apply();
                  home.panel(0);
                  show(true);
                })
            .setNegativeButton("Cancel", null)
            .create();
    ScanCallback callback =
        new ScanCallback() {
          public void onScanResult(int type, ScanResult result) {
            if (!dialog.isShowing() || found.size() >= 60) return;
            BluetoothDevice device = result.getDevice();
            if (found.contains(device)) return;
            String name =
                result.getScanRecord() == null ? null : result.getScanRecord().getDeviceName();
            if (name == null) name = device.getName();
            found.add(device);
            labels.add((name == null ? "Unnamed BLE device" : name) + " · " + device.getAddress());
          }

          public void onScanFailed(int code) {
            if (dialog.isShowing()) dialog.setTitle("BLE scan failed · " + code);
          }
        };
    stopScan =
        () -> {
          handler.removeCallbacks(stopScan);
          try {
            scanner.stopScan(callback);
          } catch (RuntimeException ignored) {
          }
          stopScan = null;
          if (dialog.isShowing())
            dialog.setTitle(found.isEmpty() ? "No BLE devices found" : "Select your OBD adapter");
        };
    dialog.setOnDismissListener(
        d -> {
          if (stopScan != null) stopScan.run();
          if (visible && home.live && current == null) refresh();
        });
    dialog.show();
    try {
      scanner.startScan(callback);
      handler.postDelayed(stopScan, 12000);
    } catch (RuntimeException e) {
      stopScan.run();
      dialog.setTitle("BLE scan unavailable");
    }
  }

  static UUID shortId(String id) {
    return UUID.fromString("0000" + id + "-0000-1000-8000-00805f9b34fb");
  }

  final class Session extends BluetoothGattCallback {
    BluetoothGatt gatt;
    BluetoothGattCharacteristic tx, rx;
    final RpmProtocol parser = new RpmProtocol();
    final String[] init = {"ATE0", "ATL0", "ATH0", "ATSP0"};
    int phase, failures;
    boolean awaiting, writing, received, closed;
    final Runnable timeout = () -> fail("No response");
    final Runnable stale =
        () -> {
          if (valid()) update(-1, "Waiting");
        };
    final Runnable next = this::request;

    boolean valid() {
      return !closed && this == current && home.live && visible;
    }

    void start(BluetoothDevice device) {
      update(-1, "Connecting");
      gatt = device.connectGatt(home, false, this, BluetoothDevice.TRANSPORT_LE);
      if (gatt == null) fail("Unavailable");
      else arm(12000);
    }

    void arm(long ms) {
      handler.removeCallbacks(timeout);
      handler.postDelayed(timeout, ms);
    }

    void close() {
      closed = true;
      handler.removeCallbacks(timeout);
      handler.removeCallbacks(next);
      handler.removeCallbacks(stale);
      if (gatt != null) {
        try {
          gatt.disconnect();
        } catch (RuntimeException ignored) {
        }
        try {
          gatt.close();
        } catch (RuntimeException ignored) {
        }
      }
    }

    void fail(String reason) {
      if (!valid()) return;
      close();
      current = null;
      update(-1, reason);
    }

    void post(Runnable task) {
      handler.post(
          () -> {
            if (valid())
              try {
                task.run();
              } catch (RuntimeException e) {
                fail("BLE error");
              }
          });
    }

    public void onConnectionStateChange(BluetoothGatt g, int code, int state) {
      post(
          () -> {
            if (code != 0 || state != BluetoothProfile.STATE_CONNECTED) {
              fail("Disconnected");
              return;
            }
            update(-1, "Finding service");
            arm(10000);
            if (!g.discoverServices()) fail("No services");
          });
    }

    boolean pair(BluetoothGatt g, UUID service, UUID notify, UUID write) {
      BluetoothGattService s = g.getService(service);
      if (s == null) return false;
      BluetoothGattCharacteristic a = s.getCharacteristic(notify), b = s.getCharacteristic(write);
      if (a == null
          || b == null
          || (a.getProperties() & 0x30) == 0
          || (b.getProperties() & 0x0c) == 0) return false;
      rx = a;
      tx = b;
      return true;
    }

    public void onServicesDiscovered(BluetoothGatt g, int code) {
      post(
          () -> {
            if (code != 0) {
              fail("No services");
              return;
            }
            boolean supported =
                pair(g, shortId("fff0"), shortId("fff1"), shortId("fff2"))
                    || pair(g, shortId("fff0"), shortId("fff2"), shortId("fff1"))
                    || pair(g, shortId("ffe0"), shortId("ffe1"), shortId("ffe1"))
                    || pair(g, shortId("ffe0"), shortId("ffe1"), shortId("ffe2"))
                    || pair(
                        g,
                        UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e"),
                        UUID.fromString("6e400003-b5a3-f393-e0a9-e50e24dcca9e"),
                        UUID.fromString("6e400002-b5a3-f393-e0a9-e50e24dcca9e"));
            if (!supported) {
              fail("Unsupported");
              return;
            }
            BluetoothGattDescriptor c = rx.getDescriptor(shortId("2902"));
            if (c == null || !g.setCharacteristicNotification(rx, true)) {
              fail("No BLE data");
              return;
            }
            c.setValue(
                (rx.getProperties() & BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
                    ? BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    : BluetoothGattDescriptor.ENABLE_INDICATION_VALUE);
            if (!g.writeDescriptor(c)) fail("No BLE data");
          });
    }

    public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int code) {
      post(
          () -> {
            if (code != 0) fail("No BLE data");
            else {
              update(-1, "Starting OBD");
              request();
            }
          });
    }

    void request() {
      if (!valid()) return;
      String cmd = phase < init.length ? init[phase] : RpmProtocol.REQUEST;
      awaiting = true;
      writing = true;
      received = false;
      arm(phase == init.length ? 20000 : 4000);
      tx.setWriteType(
          (tx.getProperties() & BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
              ? BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
              : BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE);
      tx.setValue((cmd + "\r").getBytes(StandardCharsets.US_ASCII));
      try {
        if (!gatt.writeCharacteristic(tx)) fail("Write failed");
      } catch (RuntimeException e) {
        fail("BLE error");
      }
    }

    public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic c, int code) {
      post(
          () -> {
            if (code != 0) {
              fail("Write failed");
              return;
            }
            writing = false;
            advance();
          });
    }

    public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c) {
      byte[] bytes = c.getValue();
      if (bytes == null) return;
      String part = new String(bytes, StandardCharsets.US_ASCII);
      post(
          () -> {
            if (c != rx || !awaiting || received) return;
            String result = parser.accept(part);
            if (result == null) return;
            received = true;
            if (phase >= init.length) {
              int rpm = RpmProtocol.parse(result);
              if (rpm < 0) {
                update(-1, "No RPM data");
                if (++failures >= 5) {
                  fail("No RPM data");
                  return;
                }
              } else {
                failures = 0;
                update(rpm, "");
                handler.removeCallbacks(stale);
                handler.postDelayed(stale, 2000);
              }
            }
            advance();
          });
    }

    void advance() {
      if (!awaiting || writing || !received) return;
      awaiting = false;
      handler.removeCallbacks(timeout);
      phase++;
      handler.postDelayed(
          next, phase <= init.length ? 40 : failures > 0 ? 1000 : home.flag("lite") ? 500 : 180);
    }
  }
}
