package local.drive.dashboard;

import android.app.*;
import android.content.*;
import android.location.*;
import android.os.*;
import android.widget.Toast;

/** One explicit recording session. Never starts at boot or after process death. */
public final class Recorder extends Service implements LocationListener {
  static boolean active;
  static final String CHANNEL = "trips";
  private LocationManager manager;
  private final Handler timer = new Handler();

  public IBinder onBind(Intent i) {
    return null;
  }

  public int onStartCommand(Intent i, int flags, int startId) {
    if (i == null || "stop".equals(i.getAction())) {
      stopSelf();
      return START_NOT_STICKY;
    }
    if (active) return START_NOT_STICKY;
    NotificationManager nm = getSystemService(NotificationManager.class);
    nm.createNotificationChannel(
        new NotificationChannel(CHANNEL, "Trip recording", NotificationManager.IMPORTANCE_LOW));
    PendingIntent back =
        PendingIntent.getActivity(
            this, 0, new Intent(this, Home.class), PendingIntent.FLAG_IMMUTABLE);
    PendingIntent stop =
        PendingIntent.getService(
            this,
            1,
            new Intent(this, Recorder.class).setAction("stop"),
            PendingIntent.FLAG_IMMUTABLE);
    startForeground(
        11,
        new Notification.Builder(this, CHANNEL)
            .setOngoing(true)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Drive Dashboard · GPS active")
            .setContentText("Recording trip while other apps are open")
            .setContentIntent(back)
            .addAction(
                new Notification.Action.Builder(
                        android.graphics.drawable.Icon.createWithResource(
                            this, android.R.drawable.ic_delete),
                        "Stop background GPS",
                        stop)
                    .build())
            .build());
    try {
      manager = getSystemService(LocationManager.class);
      if (!manager.isProviderEnabled("gps")
          || !nm.areNotificationsEnabled()
          || nm.getNotificationChannel(CHANNEL).getImportance() == 0)
        throw new IllegalStateException();
      manager.requestLocationUpdates("gps", 1000, 0, this);
      active = true;
      timer.postDelayed(this::stopSelf, 12 * 60 * 60 * 1000L);
    } catch (RuntimeException e) {
      Toast.makeText(this, "Enable GPS, location access and notifications first", Toast.LENGTH_LONG)
          .show();
      stopSelf();
    }
    return START_NOT_STICKY;
  }

  public void onLocationChanged(Location l) {
    if (active) Trips.get(this).record(l);
  }

  public void onProviderDisabled(String s) {
    stopSelf();
  }

  public void onProviderEnabled(String s) {}

  public void onStatusChanged(String s, int state, Bundle b) {}

  public void onDestroy() {
    active = false;
    timer.removeCallbacksAndMessages(null);
    if (manager != null)
      try {
        manager.removeUpdates(this);
      } catch (RuntimeException ignored) {
      }
    Trips.get(this).gap();
    stopForeground(true);
    super.onDestroy();
  }
}
