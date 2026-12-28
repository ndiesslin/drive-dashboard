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

/** Android 9 OBD client for explicitly selected text-based ELM adapters. */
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

  SerialElm serial;
  private static final String TYPE = "obdTransport";
  private final Runnable retry = this::refresh;
  private final Runnable staleRpm = () -> update(-1, "Waiting");
  private final Runnable staleSpeed = () -> speed(-1);
  private long nextSpeed;
  private boolean preferSpeed;
  private float vehicleSpeed = -1;
  private long lastSpeed;

  float speed() {
    return home.now() - lastSpeed < 2000 ? vehicleSpeed : -1;
  }

  private void speed(int kmh) {
    handler.removeCallbacks(staleSpeed);
    float previous = vehicleSpeed;
    lastSpeed = home.now();
    vehicleSpeed = kmh < 0 ? -1 : kmh / 3.6f;
    if (kmh >= 0) handler.postDelayed(staleSpeed, 2000);
    if (previous != vehicleSpeed && home.dial != null) home.dial.invalidate();
  }

  String command() {
    return !visible || (preferSpeed && home.now() >= nextSpeed)
        ? RpmProtocol.SPEED
        : RpmProtocol.REQUEST;
  }

  int reading(String command, String response) {
    boolean road = command.equals(RpmProtocol.SPEED);
    int reading = road ? RpmProtocol.speed(response) : RpmProtocol.parse(response);
    if (road) {
      speed(reading);
      nextSpeed = home.now() + (reading < 0 ? 8000 : 650);
    } else {
      handler.removeCallbacks(staleRpm);
      update(reading, reading < 0 ? "No RPM data" : "");
      if (reading >= 0) handler.postDelayed(staleRpm, 2000);
    }
    if (reading < 0 && (!visible || !road)) return 1000;
    return home.flag("lite") ? 500 : 180;
  }

  void show(boolean show) {
    visible = show;
    if (home.dial != null) {
      home.dial.setContentDescription(
          visible
              ? "RPM. Tap for OBD settings or swipe right for speed."
              : "Speed. Swipe left for RPM or tap for GPS.");
      home.dial.invalidate();
    }
    if ((current == null && serial == null) || (!visible && !preferSpeed)) refresh();
    else if (!visible) {
      handler.removeCallbacks(staleRpm);
      update(-1, "Waiting");
    }
  }

  void refresh() {
    disconnect();
    preferSpeed = home.p.getBoolean("preferObd", true);
    if ((!visible && !preferSpeed) || !home.live || stopScan != null) return;
    String id = home.p.getString(ADDRESS, "");
    if (id.isEmpty()) {
      update(-1, "Tap to set up");
      return;
    }
    String type = home.p.getString(TYPE, "BLE");
    update(-1, "Connecting");
    try {
      if (type.equals("Wi-Fi")) {
        serial = new SerialElm(this, home);
        serial.start(id, null);
        return;
      }
      BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
      if (bt == null || !bt.isEnabled()) {
        failed("Bluetooth off");
        return;
      }
      BluetoothDevice device = bt.getRemoteDevice(id);
      if (type.equals("Classic")) {
        serial = new SerialElm(this, home);
        serial.start(id, device);
      } else {
        current = new Session();
        current.start(device);
      }
    } catch (RuntimeException e) {
      failed("Check adapter");
    }
  }

  void failed(String state) {
    disconnect();
    update(-1, state);
    if (home.live && (visible || preferSpeed) && !state.equals("Unsupported"))
      handler.postDelayed(retry, 15000);
  }

  void update(int reading, String state) {
    if (rpm == reading && status.equals(state)) return;
    rpm = reading;
    status = state;
    if (home.dial != null) home.dial.invalidate();
  }

  void disconnect() {
    handler.removeCallbacks(retry);
    handler.removeCallbacks(staleRpm);
    if (current != null) {
      current.close();
      current = null;
    }
    if (serial != null) {
      serial.cancel();
      serial = null;
    }
    speed(-1);
    nextSpeed = 0;
    rpm = -1;
  }

  void pause() {
    if (stopScan != null) stopScan.run();
    disconnect();
  }

  void select(String type, String address) {
    home.p.edit().putString(TYPE, type).putString(ADDRESS, address).apply();
    home.panel(0);
    disconnect();
    show(true);
  }

  void settings() {
    String saved = home.p.getString(ADDRESS, "");
    String type = home.p.getString(TYPE, "BLE");
    boolean enabled = home.p.getBoolean("preferObd", true);
    List<String> menu =
        new ArrayList<>(
            Arrays.asList(
                "Bluetooth Classic · paired / VP11",
                "Bluetooth LE · scan",
                "Wi-Fi · IP address and port",
                "Speed · " + (enabled ? "OBD-II then GPS" : "GPS only"),
                "Android Bluetooth settings"));
    if (!saved.isEmpty()) {
      menu.add("Reconnect");
      menu.add("Forget adapter");
    }
    new AlertDialog.Builder(home)
        .setTitle(
            "OBD-II"
                + (saved.isEmpty()
                    ? " · Choose adapter"
                    : " · "
                        + type
                        + " · "
                        + (type.equals("Wi-Fi")
                            ? saved
                            : saved.substring(Math.max(0, saved.length() - 5)))))
        .setItems(
            menu.toArray(new String[0]),
            (d, i) -> {
              switch (i) {
                case 0:
                  paired();
                  break;
                case 1:
                  scan();
                  break;
                case 2:
                  wifi();
                  break;
                case 3:
                  home.p.edit().putBoolean("preferObd", !enabled).apply();
                  home.toast(enabled ? "Speed from GPS only" : "OBD-II speed with GPS fallback");
                  refresh();
                  break;
                case 4:
                  home.start(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
                  break;
                case 5:
                  refresh();
                  break;
                case 6:
                  home.p.edit().remove(ADDRESS).remove(TYPE).apply();
                  disconnect();
                  show(false);
                  break;
              }
            })
        .setNegativeButton("Close", null)
        .show();
  }

  void paired() {
    try {
      BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
      List<BluetoothDevice> devices = new ArrayList<>();
      if (bt != null && bt.isEnabled()) devices.addAll(bt.getBondedDevices());
      AlertDialog.Builder dialog =
          new AlertDialog.Builder(home)
              .setTitle("Paired Bluetooth Classic")
              .setPositiveButton(
                  "Bluetooth settings",
                  (d, i) -> home.start(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)))
              .setNegativeButton("Cancel", null);
      if (devices.isEmpty())
        dialog.setMessage(
            "No paired devices visible to Android. Pair the VP11 as OBDII with PIN 1234, then"
                + " return here. Some factory radios hide Bluetooth from apps.");
      else {
        String[] labels = new String[devices.size()];
        for (int i = 0; i < devices.size(); i++) {
          BluetoothDevice dev = devices.get(i);
          labels[i] =
              (dev.getName() == null ? "Unknown" : dev.getName()) + " · " + dev.getAddress();
        }
        dialog.setItems(labels, (d, i) -> select("Classic", devices.get(i).getAddress()));
      }
      dialog.show();
    } catch (RuntimeException e) {
      home.toast("Paired devices unavailable");
    }
  }

  void wifi() {
    android.widget.EditText input = new android.widget.EditText(home);
    input.setSingleLine();
    input.setText(
        "Wi-Fi".equals(home.p.getString(TYPE, ""))
            ? home.p.getString(ADDRESS, "")
            : "192.168.0.10:35000");
    input.setSelectAllOnFocus(true);
    AlertDialog dialog =
        new AlertDialog.Builder(home)
            .setTitle("ELM327 over Wi-Fi")
            .setMessage(
                "Join your adapter’s Wi-Fi first. Enter its private IPv4 address and TCP port. This"
                    + " network may interrupt internet or wireless projection.")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setNeutralButton(
                "Wi-Fi settings", (d, i) -> home.start(new Intent(Settings.ACTION_WIFI_SETTINGS)))
            .setPositiveButton("Connect", null)
            .show();
    dialog
        .getButton(AlertDialog.BUTTON_POSITIVE)
        .setOnClickListener(
            v -> {
              String value = input.getText().toString().trim();
              try {
                ElmStream.endpoint(value);
              } catch (IllegalArgumentException e) {
                input.setError("Use a private IPv4 address and port");
                return;
              }
              dialog.dismiss();
              select("Wi-Fi", value);
            });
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
                  if (stopScan != null) stopScan.run();
                  select("BLE", picked.getAddress());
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
          if (home.live && current == null && serial == null) refresh();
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
    final String[] init = RpmProtocol.INIT;
    String cmd;
    int phase, delay;
    boolean awaiting, writing, received, closed;
    final Runnable timeout = () -> fail("No response");
    final Runnable next = this::request;

    boolean valid() {
      return !closed && this == current && home.live && (visible || preferSpeed);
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
      failed(reason);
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
      cmd = phase < init.length ? init[phase] : command();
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
            delay = phase >= init.length ? reading(cmd, result) : 40;
            advance();
          });
    }

    void advance() {
      if (!awaiting || writing || !received) return;
      awaiting = false;
      handler.removeCallbacks(timeout);
      phase++;
      handler.postDelayed(next, delay);
    }
  }
}
