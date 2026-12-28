package local.sample.drive;

import android.app.*;
import android.media.*;
import android.media.session.*;

public class Sample extends Activity {
  static MediaSession session;
  static AudioTrack silence;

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
    session = new MediaSession(this, "demo");
    session.setMetadata(
        new MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, "Westbound")
            .putString(MediaMetadata.METADATA_KEY_ARTIST, "June Harbor")
            .build());
    session.setCallback(
        new MediaSession.Callback() {
          public void onPause() {
            state(2);
          }

          public void onPlay() {
            state(3);
          }
        });
    state(3);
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
    session.setPlaybackState(new PlaybackState.Builder().setActions(6).setState(i, 0, 1).build());
  }
}
