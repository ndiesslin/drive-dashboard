package local.sample.drive;

import android.app.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.view.KeyEvent;

public class Sample extends Activity {
  static MediaSession session;
  static AudioTrack silence;
  boolean podcast, bridge;

  // Only the test app receives these simulated phone events.
  final BroadcastReceiver report =
      new BroadcastReceiver() {
        public void onReceive(Context context, Intent intent) {
          if (intent.hasExtra("state")) state(intent.getIntExtra("state", 0));
          else
            session.setMetadata(
                new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, "Phone bridge")
                    .build());
        }
      };

  protected void onDestroy() {
    if (bridge) unregisterReceiver(report);
    super.onDestroy();
  }

  long position;
  int currentState;

  public void onCreate(android.os.Bundle b) {
    super.onCreate(b);
    NotificationManager nm = getSystemService(NotificationManager.class);
    nm.createNotificationChannel(new NotificationChannel("sample", "Sample", 2));
    nm.notify(
        1,
        new Notification.Builder(this, "sample")
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setCategory(Notification.CATEGORY_NAVIGATION)
            .setContentTitle("0.4 mi")
            .setContentText("Exit right · Lake Ave")
            .setSubText("8:54 PM arrival · 12 min · 6.8 mi")
            .setOngoing(true)
            .build());
    if (session != null) session.release();
    podcast = getIntent().getBooleanExtra("podcast", false);
    bridge = getIntent().getBooleanExtra("bridge", false);
    if (bridge) registerReceiver(report, new IntentFilter("local.sample.drive.REPORT"));
    position = podcast ? 60000 : 0;
    session = new MediaSession(this, "demo");
    if (!bridge)
      session.setMetadata(
          new MediaMetadata.Builder()
              .putString(
                  MediaMetadata.METADATA_KEY_TITLE, podcast ? "The Morning Drive" : "Westbound")
              .putString(MediaMetadata.METADATA_KEY_GENRE, podcast ? "Podcast" : "Music")
              .putLong(MediaMetadata.METADATA_KEY_DURATION, 1800000)
              .putString(MediaMetadata.METADATA_KEY_ARTIST, "June Harbor")
              .build());
    session.setCallback(
        new MediaSession.Callback() {
          public void onPause() {
            if (!podcast) state(2);
          }

          public boolean onMediaButtonEvent(Intent intent) {
            KeyEvent event = intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
            if (bridge && event != null) {
              // Accept the key but leave the published state frozen until a test report arrives.
              if (event.getAction() == KeyEvent.ACTION_DOWN)
                android.util.Log.i("DashboardFixture", "key=" + event.getKeyCode());
              return true;
            }
            if (podcast && event != null && event.getKeyCode() == KeyEvent.KEYCODE_MEDIA_PAUSE) {
              if (event.getAction() == KeyEvent.ACTION_DOWN) state(2);
              return true;
            }
            return super.onMediaButtonEvent(intent);
          }

          public void onSkipToPrevious() {
            android.util.Log.i("DashboardFixture", "previous");
          }

          public void onSkipToNext() {
            android.util.Log.i("DashboardFixture", "next");
          }

          public void onSeekTo(long pos) {
            position = pos;
            state(currentState);
            android.util.Log.i("DashboardFixture", "seek=" + pos);
          }

          public void onPlay() {
            state(3);
          }
        });
    state(getIntent().getIntExtra("initial", 3));
    session.setActive(true);
    // A MediaSession alone does not make Android select an active audio stream.
    if (silence != null) silence.release();
    silence =
        new AudioTrack.Builder()
            .setAudioAttributes(
                new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build())
            .setAudioFormat(
                new AudioFormat.Builder()
                    .setSampleRate(44100)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(88200)
            .build();
    silence.write(new byte[88200], 0, 88200);
    silence.setLoopPoints(0, 44100, -1);
    silence.play();
  }

  void state(int i) {
    currentState = i;
    session.setPlaybackState(
        new PlaybackState.Builder()
            .setActions(podcast ? 6 | PlaybackState.ACTION_SEEK_TO : 6)
            .setState(i, position, i == 3 ? 1 : 0)
            .build());
  }
}
