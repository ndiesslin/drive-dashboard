package local.drive.dashboard;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.location.*;
import android.media.*;
import android.media.session.*;
import android.media.session.MediaController;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

public class Home extends Activity implements LocationListener {
  Tachometer tach;
  Weather forecast;
  Options options;
  Signals signals;
  boolean hasGpsPermission, metric;
  private final Dock dock = new Dock(this);

  void packagesChanged() {
    options.invalidateApps();
    dock.refresh(300);
  }

  SharedPreferences p;
  AudioManager audio;
  LocationManager gps;
  Handler h = new Handler();
  LinearLayout base, side;
  TextView weather, route, song, level, play;
  Dial dial;
  int fg, bg, page, unit, volMax;
  boolean live, tracking;
  MediaController player;
  final Playback playback = new Playback(this);
  private Trips trips;

  Trips trips() {
    if (trips == null) trips = Trips.get(this);
    return trips;
  }

  boolean daily;
  TextView record;
  long fix;
  float accuracy, speed = -1;
  static final int MUSIC = AudioManager.STREAM_MUSIC;

  public void onCreate(Bundle saved) {
    super.onCreate(saved);
    // Skip the entry animation for this launcher window only.
    if (saved == null) overridePendingTransition(0, 0);
    p = getSharedPreferences("dashboard", 0);
    // Begin the asynchronous preferences load before the view hierarchy is created.
    getSharedPreferences("trips", 0);
    tach = new Tachometer(this);
    forecast = new Weather(this);
    options = new Options(this);
    if (p.contains("brightness")) options.applyBrightness(p.getInt("brightness", -1));
    audio = getSystemService(AudioManager.class);
    setVolumeControlStream(MUSIC);
    base = new LinearLayout(this);
    setContentView(base);
    base.addOnLayoutChangeListener(
        (v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
          if (r - l != oldR - oldL || b - t != oldB - oldT) {
            v.removeCallbacks(resize);
            v.post(resize);
          }
        });
  }

  private final Runnable resize =
      () -> {
        if (!live || isDestroyed() || base.getWidth() == 0 || base.getHeight() == 0) return;
        unit = Math.max(8, Math.min(base.getWidth() / 52, base.getHeight() / 29));
        if (live && !this.started) startDashboard();
        layout();
      };

  protected void onDestroy() {
    base.removeCallbacks(resize);
    super.onDestroy();
  }

  boolean flag(String k) {
    return p.getBoolean(k, false);
  }

  void flip(String k) {
    p.edit().putBoolean(k, !flag(k)).apply();
    if (k.equals("lite")) return;
    if (k.equals("km")) {
      metric = flag(k);
      dial.invalidate();
      panel(page);
      return;
    }
    layout();
  }

  void toast(String t) {
    Toast.makeText(this, t, Toast.LENGTH_SHORT).show();
  }

  void start(Intent i) {
    try {
      startActivity(i);
    } catch (Exception e) {
      toast("Unavailable on this unit");
    }
  }

  LinearLayout row(LinearLayout parent, float weight, boolean vertical) {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(vertical ? 1 : 0);
    add(parent, l, weight);
    return l;
  }

  void add(LinearLayout parent, View v, float weight) {
    boolean col = parent.getOrientation() == 1;
    LinearLayout.LayoutParams lp =
        new LinearLayout.LayoutParams(col ? -1 : 0, col ? 0 : -1, weight);
    int m = Math.max(2, unit / 5);
    lp.setMargins(m, m, m, m);
    parent.addView(v, lp);
  }

  TextView label(LinearLayout parent, String text, float weight, float size, Runnable click) {
    TextView t = new TextView(this);
    t.setGravity(Gravity.CENTER);
    t.setTextColor(fg);
    t.setText(text);
    t.setTextSize(0, size * unit);
    t.setIncludeFontPadding(false);
    t.setMaxLines(2);
    t.setEllipsize(android.text.TextUtils.TruncateAt.END);
    if (click != null) {
      GradientDrawable g = new GradientDrawable();
      g.setStroke(Math.max(1, unit / 12), fg);
      g.setCornerRadius(unit * .75f);
      g.setColor(bg);
      t.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(fg), g, null));
      t.setOnClickListener(v -> click.run());
      t.setFocusable(true);
    }
    add(parent, t, weight);
    return t;
  }

  TextView eta, source;
  TextView[] values = new TextView[6];

  Drawable symbol(String id, int size) {
    Drawable d = getDrawable(Icons.symbol(id)).mutate();
    d.setTint(fg);
    d.setBounds(0, 0, size, size);
    return d;
  }

  void plain(TextView t) {
    t.setBackground(
        new RippleDrawable(
            android.content.res.ColorStateList.valueOf((fg & 0xffffff) | 0x44000000),
            null,
            new ColorDrawable(fg)));
  }

  void header(LinearLayout top, String icon, String name, Runnable click) {
    LinearLayout group = row(top, 1, false);
    group.setGravity(Gravity.CENTER);
    group.setOnClickListener(v -> click.run());
    group.setFocusable(true);
    TextView t = new TextView(this);
    t.setText(name);
    t.setTextColor(fg);
    t.setTextSize(0, unit * 1.2f);
    t.setCompoundDrawables(symbol(icon, (int) (unit * 1.7)), null, null, null);
    t.setCompoundDrawablePadding(unit / 2);
    group.addView(t);
    if (icon.equals("cloud")) weather = t;
  }

  void line(LinearLayout parent) {
    View l = new View(this);
    l.setBackgroundColor(fg);
    parent.addView(l, -1, 1);
  }

  void round(LinearLayout r, String sign, int step) {
    TextView t = label(r, sign, 1, 2, () -> change(step));
    t.setContentDescription(step < 0 ? "Volume down" : "Volume up");
    GradientDrawable circle = new GradientDrawable();
    circle.setShape(GradientDrawable.OVAL);
    circle.setStroke(2, fg);
    circle.setColor(bg);
    t.setBackground(
        new RippleDrawable(android.content.res.ColorStateList.valueOf(fg), circle, null));
    t.setLayoutParams(new LinearLayout.LayoutParams(r.getMinimumHeight(), r.getMinimumHeight()));
  }

  void layout() {
    layout(true);
  }

  private void layout(boolean verifyDock) {
    if (unit == 0) return;
    metric = flag("km");
    fg = options.day() ? Color.BLACK : Color.WHITE;
    bg = ~fg | 0xff000000;
    base.removeAllViews();
    base.setBackgroundColor(bg);
    base.setOrientation(1);
    LinearLayout top = row(base, 2.8f, false);
    header(top, "cloud", "Weather", forecast::prompt);
    TextClock clock = new TextClock(this);
    clock.setTextColor(fg);
    clock.setGravity(17);
    clock.setTextSize(0, unit * 1.25f);
    clock.setFormat12Hour(flag("clock24") ? "HH:mm" : "h:mm a");
    clock.setFormat24Hour(clock.getFormat12Hour());
    add(top, clock, 1);
    header(top, "sliders", "Settings", () -> panel(page == 1 ? 0 : 1));
    header(top, "trip", "Trip", () -> panel(page == 2 ? 0 : 2));
    line(base);
    LinearLayout main = row(base, 21, false), left = row(main, 1, true);
    dial = new Dial();
    add(left, dial, 5);
    LinearLayout r = row(left, 1.14f, false);
    r.setGravity(Gravity.CENTER);
    r.setMinimumHeight((int) (unit * 3.25f));
    int pad = (int) (base.getWidth() * .1);
    r.setPadding(pad, 0, pad, 0);
    round(r, "−", -1);
    level = label(r, "", 1, 1.25f, this::mute);
    level.setMaxLines(1);
    plain(level);
    level.setTypeface(Typeface.DEFAULT_BOLD);
    round(r, "+", 1);
    side = row(main, 1, true);
    if (flag("right")) {
      main.removeView(left);
      main.addView(left);
    }
    side.setPadding(unit / 2, unit / 2, unit * 2, unit / 2);
    panel(page);
    LinearLayout dock = row(base, 5.45f, false);
    dock.setPadding(unit, unit / 3, unit, unit / 2);
    this.dock.build(dock, verifyDock);
    options.refreshDrawerTheme();
    icon(label(dock, "Apps", 1, 1.1f, () -> apps(-1)), "Apps");
  }

  ComponentName pin(int i) {
    return ComponentName.unflattenFromString(p.getString("pin" + i, ""));
  }

  void icon(TextView t, String name) {
    icon(t, Icons.app(name));
  }

  void icon(TextView t, int id) {
    long key = ((long) id << 32) | (fg & 0xffffffffL);
    if (Long.valueOf(key).equals(t.getTag())) return;
    t.setTag(key);
    Drawable d = getDrawable(id).mutate();
    int size = (int) (unit * 1.95f);
    d.setBounds(0, 0, size, size);
    d.setTint(fg);
    t.setCompoundDrawables(null, d, null, null);
    t.setPadding(0, unit / 2, 0, 0);
    t.setCompoundDrawablePadding(unit / 4);
    t.setTextSize(0, unit * 1.09f);
  }

  boolean available(ComponentName c) {
    if (c == null || c.getPackageName().equals(getPackageName())) return false;
    Intent i =
        new Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setPackage(c.getPackageName());
    for (ResolveInfo r : getPackageManager().queryIntentActivities(i, 0)) {
      if (r.activityInfo.exported && r.activityInfo.name.equals(c.getClassName())) return true;
    }
    return false;
  }

  void launch(ComponentName c) {
    if (available(c)) start(Intent.makeMainActivity(c));
    else {
      dock.refresh(0);
      toast("App unavailable. Hold a slot to replace it.");
    }
  }

  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (result == RESULT_OK && data != null) Support.complete(this, request, data.getData());
  }

  void apps(int slot) {
    options.drawer(slot);
  }

  float downY;
  boolean fromHeader;

  public boolean dispatchTouchEvent(MotionEvent e) {
    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
      h.removeCallbacks(options.launch);
      downY = e.getY();
      fromHeader = unit > 0 && downY < unit * 3.5f && side != null;
    }
    if (fromHeader
        && e.getActionMasked() == MotionEvent.ACTION_MOVE
        && e.getY() - downY > unit * 2) {
      fromHeader = false;
      MotionEvent cancel = MotionEvent.obtain(e);
      cancel.setAction(MotionEvent.ACTION_CANCEL);
      super.dispatchTouchEvent(cancel);
      cancel.recycle();
      panel(1);
      return true;
    }
    return super.dispatchTouchEvent(e);
  }

  void button(LinearLayout l, String t, Runnable action) {
    label(l, t, 1, 1, action);
  }

  boolean permitted() {
    return checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == 0;
  }

  void locate() {
    if (!permitted())
      requestPermissions(new String[] {android.Manifest.permission.ACCESS_FINE_LOCATION}, 42);
    else start(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
  }

  boolean scanWhenResumed;

  public void onRequestPermissionsResult(int n, String[] a, int[] r) {
    if (n == 73 && permitted()) {
      if (live) tach.scan();
      else scanWhenResumed = true;
    }
    hasGpsPermission = permitted();
    listen();
    layout();
  }

  void panel(int n) {
    shownRoute = null;
    page = n;
    side.removeAllViews();
    route = song = play = null;
    Arrays.fill(values, null);
    if (n == 1) {
      label(side, "Quick settings", .7f, 1.25f, null).setTypeface(Typeface.DEFAULT_BOLD);
      LinearLayout r = row(side, 1, false);
      button(r, options.day() ? "Dark mode" : "Light mode", options::manual);
      button(r, "Mute / restore", this::mute);
      r = row(side, 1, false);
      button(r, "Wi-Fi", () -> start(new Intent(Settings.ACTION_WIFI_SETTINGS)));
      button(r, "Bluetooth", () -> start(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
      r = row(side, 1, false);
      button(r, "GPS", this::locate);
      button(r, "Media & route", this::access);
      r = row(side, 1, false);
      button(r, metric ? "Use mph" : "Use km/h", () -> flip("km"));
      button(r, "Home app", () -> start(new Intent(Settings.ACTION_HOME_SETTINGS)));
      r = row(side, 1, false);
      button(r, "Brightness", options::brightness);
      button(r, "Preferences", options::menu);
    } else if (n == 2) {
      LinearLayout tabs = row(side, 1.2f, false);
      button(
          tabs,
          daily ? "Current trip" : "✓ Current trip",
          () -> {
            daily = false;
            panel(2);
          });
      button(
          tabs,
          daily ? "✓ Today" : "Today",
          () -> {
            daily = true;
            panel(2);
          });
      String[] titles = {"Distance", "Elapsed", "Average speed", "Top speed", "Moving", "Stopped"};
      for (int i = 0; i < 6; i += 2) {
        LinearLayout pair = row(side, 1.55f, false);
        for (int j = i; j < i + 2; j++) {
          LinearLayout cell = row(pair, 1, true);
          line(cell);
          label(cell, titles[j], 1, .94f, null);
          values[j] = label(cell, "", 1.45f, 1.22f, null);
          values[j].setTypeface(Typeface.DEFAULT_BOLD);
        }
      }

      LinearLayout bar = row(side, 1.2f, false);
      record = label(bar, "Background GPS", 1.6f, .96f, this::recordToggle);
      if (!daily)
        button(
            bar,
            "Reset trip",
            () ->
                new AlertDialog.Builder(this)
                    .setMessage("Clear this trip?")
                    .setPositiveButton(
                        "Reset",
                        (d, i) -> {
                          trips().reset();
                          update();
                        })
                    .setNegativeButton("Cancel", null)
                    .show());
    } else {
      route =
          label(
              side,
              "",
              1.6f,
              1.38f,
              () -> {
                if (Listener.open != null)
                  try {
                    Listener.open.send();
                    return;
                  } catch (Exception ignored) {
                  }
                ComponentName chosen = ComponentName.unflattenFromString(p.getString("maps", ""));
                if (available(chosen)) {
                  launch(chosen);
                  return;
                }
                Intent maps = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MAPS);
                if (maps.resolveActivity(getPackageManager()) != null) start(maps);
                else apps(-1);
              });
      plain(route);
      route.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
      route.setCompoundDrawablePadding(unit);
      eta = label(side, "", .62f, 1.05f, route::performClick);
      plain(eta);
      eta.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
      eta.setMaxLines(1);
      line(side);
      source = label(side, "MUSIC", .65f, .9f, null);
      source.setGravity(Gravity.START | Gravity.BOTTOM);
      source.setLetterSpacing(.14f);
      source.setTypeface(Typeface.DEFAULT_BOLD);
      song =
          label(
              side,
              "",
              1.4f,
              1.14f,
              () -> {
                if (player == null) {
                  if (song.getText().toString().startsWith("No active")) apps(-1);
                  else access();
                } else
                  try {
                    player.getSessionActivity().send();
                  } catch (Exception e) {
                    apps(-1);
                  }
              });
      plain(song);
      song.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
      LinearLayout controls = row(side, 1.08f, false);
      playback.back = label(controls, "Ⅰ◀", 1, 1.3f, () -> control(-1));
      play = label(controls, "▶", 1, 1.55f, () -> control(0));
      playback.pause =
          label(controls, "Ⅱ", 1, 1.55f, () -> playback.phoneKey(KeyEvent.KEYCODE_MEDIA_PAUSE));
      playback.pause.setContentDescription("Pause");
      play.setOnLongClickListener(
          v -> {
            playback.phoneKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
            return true;
          });
      for (TextView center : new TextView[] {play, playback.pause}) {
        center.setTextColor(bg);
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(fg);
        fill.setCornerRadius(unit * .75f);
        center.setBackground(
            new RippleDrawable(
                android.content.res.ColorStateList.valueOf((bg & 0xffffff) | 0x55000000),
                fill,
                null));
      }
      playback.forward = label(controls, "▶Ⅰ", 1, 1.3f, () -> control(1));
      for (TextView button : new TextView[] {playback.back, playback.forward, song}) {
        button.setOnLongClickListener(
            v -> {
              playback.options();
              return true;
            });
      }
    }
    if (n != 0) button(side, "Back to dashboard", () -> panel(0));
    update();
    scheduleTrip();
  }

  void headline(TextView view, String title, String detail, float size) {
    String display = title + (detail.isEmpty() ? "" : "\n" + detail);
    if (display.contentEquals(view.getText())) return;
    if (title.isEmpty()) {
      view.setText(detail);
      return;
    }
    android.text.SpannableString text = new android.text.SpannableString(display);
    text.setSpan(
        new android.text.style.AbsoluteSizeSpan((int) (size * unit)), 0, title.length(), 33);
    text.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, title.length(), 33);
    view.setText(text);
  }

  String shownRoute;

  void navigation() {
    String raw = Listener.route;
    if (raw.equals(shownRoute) && eta.getText().toString().equals(Listener.summary)) return;
    shownRoute = raw;
    String[] parts = raw.split("\n", 2);
    String title = parts[0], detail = parts.length > 1 ? parts[1] : "";
    String arrow = raw.isEmpty() ? "waze" : Maneuver.icon(title, detail);
    route.setCompoundDrawables(symbol(arrow, unit * 4), null, null, null);
    if (raw.isEmpty()) headline(route, "Open navigation", "", 1.84f);
    else headline(route, title, detail, title.length() > 12 ? 1.45f : 2.38f);
    eta.setText(Listener.summary);
    eta.setVisibility(Listener.summary.isEmpty() ? View.GONE : View.VISIBLE);
  }

  void access() {
    new AlertDialog.Builder(this)
        .setMessage(
            "Android notification access allows reading all notifications. This app uses active"
                + " media sessions and navigation notifications locally. Some players and"
                + " navigation apps may not share details.")
        .setPositiveButton(
            "Open settings",
            (d, i) -> start(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)))
        .setNegativeButton("Cancel", null)
        .show();
  }

  boolean playing(MediaController c) {
    PlaybackState st = c.getPlaybackState();
    return Playback.active(st);
  }

  void media() {
    if (!live || route == null) return;
    try {
      renderPlayer();
    } catch (RuntimeException badPlayer) {
      player = null;
      playback.render(null, null, null);
      showText(source, "MEDIA");
      showText(song, "Player unavailable");
      showText(play, "▶");
      play.setContentDescription("Play");
    }
  }

  private void renderPlayer() {
    player = null;
    String info = "Connect media";
    boolean on = false;
    MediaMetadata m = null;
    PlaybackState st = null;
    try {
      List<MediaController> sessions = signals.players();
      if (sessions != null)
        for (MediaController c : sessions) {
          if (c == null) continue;
          if (player == null) player = c;
          if (playing(c)) {
            player = c;
            break;
          }
        }
      if (sessions != null) info = "No active media";
      if (player != null) {
        st = player.getPlaybackState();
        on = Playback.active(st);
        m = player.getMetadata();
        info = player.getPackageName();
        if (m != null) {
          MediaDescription d = m.getDescription();
          if (d.getTitle() != null)
            info = d.getTitle() + (d.getSubtitle() == null ? "" : "\n" + d.getSubtitle());
        }
      }
    } catch (RuntimeException ignored) {
    }
    playback.render(player, st, m);
    if (player == null && playback.phone) info = "Phone controls\nHold an arrow to change labels";
    if (info == null || info.trim().isEmpty()) info = "Media";
    String[] parts = info.split("\n", 2);
    showText(
        source,
        playback.phone && st == null
            ? "PHONE"
            : player == null ? "MEDIA" : on ? "NOW PLAYING" : "PAUSED");
    headline(song, parts[0], parts.length > 1 ? parts[1] : "", 1.72f);
    if (playback.phone) on = false;
    if (!android.text.TextUtils.equals(play.getContentDescription(), on ? "Pause" : "Play"))
      play.setContentDescription(on ? "Pause" : "Play");
    showText(play, on ? "Ⅱ" : "▶");
  }

  void control(int i) {
    if (i == 0 && playback.phone) {
      playback.phoneKey(KeyEvent.KEYCODE_MEDIA_PLAY);
      return;
    }
    if (player == null) {
      int key =
          i < 0
              ? KeyEvent.KEYCODE_MEDIA_PREVIOUS
              : i > 0 ? KeyEvent.KEYCODE_MEDIA_NEXT : KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
      try {
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
      } catch (Exception e) {
        toast("No compatible player");
      }
      return;
    }
    try {
      if (i == 0) playback.toggle(player);
      else playback.skip(player, i);
    } catch (Exception e) {
      toast("Player unavailable");
    }
  }

  enum VolumeMode {
    ACTIVE("Android active stream"),
    MEDIA_STEPS("Media steps"),
    DIRECT("Direct media level");

    final String label;

    VolumeMode(String label) {
      this.label = label;
    }
  }

  VolumeMode volumeMode() {
    // RC5 tries Android's selected stream on upgrade, even for RC4 Media steps users.
    String name = p.getString("volumeMode", VolumeMode.ACTIVE.name());
    try {
      return VolumeMode.valueOf(name);
    } catch (IllegalArgumentException e) {
      return VolumeMode.ACTIVE;
    }
  }

  void change(int delta) {
    VolumeMode mode = volumeMode();
    if (mode == VolumeMode.DIRECT) {
      set(audio.getStreamVolume(MUSIC) + delta);
      return;
    }
    int direction = delta > 0 ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER;
    try {
      if (mode == VolumeMode.ACTIVE) {
        // Let Android route each step. Do not also write the media level.
        // FLAG_SHOW_UI swallowed the first step on the API 28 emulator.
        audio.adjustVolume(direction, 0);
        // AudioService can apply the change after this method returns.
        h.removeCallbacks(refreshVolume);
        h.postDelayed(refreshVolume, 100);
      } else if (audio.isVolumeFixed()) {
        toast("Use the head unit volume controls");
        return;
      } else {
        audio.adjustStreamVolume(MUSIC, direction, AudioManager.FLAG_SHOW_UI);
      }
    } catch (RuntimeException error) {
      toast("Volume unavailable");
    }
    volume();
  }

  void set(int value) {
    if (audio.isVolumeFixed()) {
      toast("Use the head unit volume controls");
      return;
    }
    try {
      audio.setStreamVolume(MUSIC, Math.min(volMax, Math.max(0, value)), 0);
    } catch (Exception e) {
      toast("Volume unavailable");
    }
    volume();
  }

  void mute() {
    try {
      audio.adjustStreamVolume(MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, 0);
    } catch (Exception e) {
      toast("Mute unavailable");
    }
    volume();
  }

  void showText(TextView t, String value) {
    if (!value.contentEquals(t.getText())) t.setText(value);
  }

  final Runnable refreshVolume =
      () -> {
        if (live && dial != null) volume();
      };
  int shownVolume = -1;

  void volume() {
    int v = audio.getStreamVolume(MUSIC);
    showText(
        level, audio.isVolumeFixed() ? "Fixed" : audio.isStreamMute(MUSIC) ? "Muted" : "VOL  " + v);
    if (shownVolume != v) {
      shownVolume = v;

      dial.invalidate();
    }
  }

  class Dial extends View {
    Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    float angle, value;
    final float[] ticks = new float[55 * 4];
    final int slop;

    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
      float r = Math.min(w * .44f, h * .5f);
      for (int i = 0; i < 55; i++) {
        double a = Math.toRadians(135 + i * 5);
        float x = (float) Math.cos(a) * r, y = (float) Math.sin(a) * r;
        int at = i * 4;
        ticks[at] = x * .985f;
        ticks[at + 1] = y * .985f;
        ticks[at + 2] = x * 1.015f;
        ticks[at + 3] = y * 1.015f;
      }
    }

    boolean steps;

    Dial() {
      super(Home.this);
      slop = ViewConfiguration.get(Home.this).getScaledTouchSlop();
      setContentDescription(
          tach.visible ? "RPM. Swipe right for speed." : "Speed. Swipe left for RPM.");
      setOnClickListener(
          v -> {
            if (tach.visible) tach.settings();
            else locate();
          });
    }

    protected void onDraw(Canvas c) {
      float r = Math.min(getWidth() * .44f, getHeight() * .5f);
      c.translate(getWidth() / 2f, getHeight() * .565f);
      ink.setColor(fg);
      ink.setStyle(Paint.Style.STROKE);
      ink.setStrokeCap(Paint.Cap.ROUND);
      ink.setStrokeWidth(r * .022f);
      c.drawLines(ticks, ink);
      ink.setStrokeWidth(r * .12f);
      c.drawArc(-r, -r, r, r, 135, 270f * shownVolume / volMax, false, ink);
      ink.setStyle(Paint.Style.FILL);
      ink.setTextAlign(Paint.Align.CENTER);
      ink.setTextSize(r * .12f);
      ink.setLetterSpacing(.16f);
      float obd = tach.speed();
      float speed = obd >= 0 ? obd : now() - fix <= 5000 ? Home.this.speed : -1;
      String source = obd >= 0 ? "OBD-II" : "GPS";
      if (tach.visible) {
        c.drawText("RPM", 0, -r * .43f, ink);
        ink.setLetterSpacing(-.04f);
        ink.setTextSize(r * (tach.rpm >= 10000 ? .53f : .66f));
        ink.setFakeBoldText(true);
        c.drawText(tach.rpm < 0 ? "—" : Integer.toString(tach.rpm), 0, r * .21f, ink);
        ink.setFakeBoldText(false);
        ink.setLetterSpacing(0);
        ink.setTextSize(r * .12f);
        c.drawText(tach.rpm < 0 ? tach.status : "ENGINE SPEED", 0, r * .49f, ink);
        if (speed >= 0)
          c.drawText(
              convert(speed) + (metric ? " km/h" : " mph") + " · " + source, 0, r * .72f, ink);
        return;
      }
      c.drawText(metric ? "KM/H" : "MPH", 0, -r * .43f, ink);
      ink.setLetterSpacing(-.04f);
      ink.setTextSize(r * (speed >= 0 && convert(speed) >= 100 ? .78f : .87f));
      ink.setFakeBoldText(true);
      c.drawText(speed < 0 ? "—" : "" + convert(speed), 0, r * .355f, ink);
      ink.setFakeBoldText(false);
      ink.setLetterSpacing(.08f);
      if (speed >= 0) {
        ink.setTextSize(r * .11f);
        c.drawText(source, 0, r * .61f, ink);
      } else {
        ink.setLetterSpacing(0);
        ink.setTextSize(r * .13f);
        c.drawText(hasGpsPermission ? "Waiting for GPS" : "Enable GPS", 0, r * .61f, ink);
      }
    }

    boolean ring, cancelled;
    float beginX, beginY;

    public boolean onTouchEvent(MotionEvent e) {
      float x = e.getX() - getWidth() / 2f,
          y = e.getY() - getHeight() * .565f,
          t = (float) Math.atan2(y, x);
      if (e.getAction() == 0) {
        double radius = Math.hypot(x, y) / Math.min(getWidth() * .44, getHeight() * .5);
        if (radius > 1.24) return false;
        cancelled = false;
        beginX = x;
        beginY = y;
        ring = radius > .7;
        angle = t;
        VolumeMode mode = volumeMode();
        steps = mode != VolumeMode.DIRECT;
        value = steps ? 0 : audio.getStreamVolume(MUSIC);
        if (ring && mode != VolumeMode.ACTIVE && audio.isVolumeFixed()) {
          toast("Use the head unit volume controls");
          return false;
        }
      }
      if (e.getPointerCount() > 1 || e.getActionMasked() == MotionEvent.ACTION_CANCEL)
        cancelled = true;
      if (cancelled) return true;
      if (!ring) {
        if (e.getActionMasked() == MotionEvent.ACTION_UP) {
          float dx = x - beginX, dy = y - beginY;

          if (Math.abs(dx) > Math.max(2 * slop, getHeight() * .16f)
              && Math.abs(dx) > 1.4f * Math.abs(dy)) {
            if (dx < 0 && !tach.visible) tach.show(true);
            else if (dx > 0 && tach.visible) tach.show(false);
          } else if (Math.hypot(dx, dy) <= slop) performClick();
        }
        return true;
      }
      if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
        if (e.getPointerCount() != 1) {
          ring = false;
          return true;
        }
        if (Math.hypot(x, y) < getHeight() * .26) {
          angle = t;
          return true;
        }
        float d = t - angle;
        angle = t;
        float delta = (float) Math.atan2(Math.sin(d), Math.cos(d));
        // Reject discontinuities when a finger skips across the center.
        if (Math.abs(delta) > 1.1f) return true;
        if (steps) {
          value += delta;
          if (Math.abs(value) >= 0.18f) {
            change(value > 0 ? 1 : -1);
            value = 0;
          }
          return true;
        }
        value = Math.max(0, Math.min(volMax, value + delta * volMax / 4.712f));
        if (Math.round(value) != shownVolume) set(Math.round(value));
      }
      return true;
    }
  }

  long now() {
    return SystemClock.elapsedRealtime();
  }

  int convert(float ms) {
    return Math.round(ms * (metric ? 3.6f : 2.236936f));
  }

  void listen() {
    if (live && started && hasGpsPermission && !tracking)
      try {
        gps.requestLocationUpdates("gps", 1000, 0, this);
        tracking = true;
      } catch (Exception e) {
        toast("No GPS provider");
      }
  }

  void recordToggle() {
    Intent i = new Intent(this, Recorder.class);
    if (Recorder.active) {
      stopService(i);
      return;
    }
    if (!permitted()) {
      locate();
      return;
    }
    new AlertDialog.Builder(this)
        .setTitle("Record with other apps open?")
        .setMessage(
            "GPS stays active for up to 12 hours. Only totals are saved on this device. Stop from"
                + " Trip or the notification. The dashboard always counts valid fixes while"
                + " visible.")
        .setPositiveButton(
            "Start",
            (d, n) -> {
              try {
                startForegroundService(i);
              } catch (Exception e) {
                toast("Recording unavailable");
              }
            })
        .setNegativeButton("Cancel", null)
        .show();
  }

  final Runnable expireSpeed =
      () -> {
        speed = -1;
        if (dial != null) dial.invalidate();
      };

  public void onLocationChanged(Location l) {
    if (!live || !l.hasAccuracy()) return;
    long stamp = l.getElapsedRealtimeNanos() / 1000000;
    long age = now() - stamp;
    if (FixPolicy.accept(age, l.getAccuracy(), true)) forecast.onFix(l);
    if (!FixPolicy.accept(age, l.getAccuracy(), false) || stamp < fix) return;
    float previous = speed;
    accuracy = l.getAccuracy();
    speed = l.hasSpeed() && Float.isFinite(l.getSpeed()) && l.getSpeed() >= 0 ? l.getSpeed() : -1;
    fix = stamp;
    h.removeCallbacks(expireSpeed);
    if (speed >= 0) h.postDelayed(expireSpeed, Math.max(0, FixPolicy.SPEED_MS - age));
    if (dial != null && tach.speed() < 0 && convert(previous) != convert(speed)) dial.invalidate();
    if (!Recorder.active) trips().record(l);
  }

  public void onStatusChanged(String s, int i, Bundle b) {}

  public void onProviderEnabled(String s) {
    weatherChanged();
  }

  public void onProviderDisabled(String s) {
    h.removeCallbacks(expireSpeed);
    expireSpeed.run();
    weatherChanged();
    if (trips != null) trips.gap();
  }

  void weatherChanged() {
    if (live && weather != null) showText(weather, forecast.label());
  }

  public void onConfigurationChanged(android.content.res.Configuration next) {
    super.onConfigurationChanged(next);
    themeChanged();
  }

  void themeChanged() {
    if (live && unit > 0 && needsThemeChange()) layout(false);
  }

  private boolean needsThemeChange() {
    return (fg == Color.BLACK) != options.day();
  }

  void update() {
    if (dial == null || unit == 0) return;
    volume();
    weatherChanged();
    if (route != null) {
      navigation();
      media();
    }
    tripChanged();
  }

  void tripChanged() {
    if (page == 2) {
      trips().rollover();
      Trip t = daily ? trips.today : trips.current;
      String u = metric ? " km/h" : " mph";
      showText(
          values[0],
          String.format(
              Locale.US, "%.1f %s", t.meters / (metric ? 1000 : 1609.344), metric ? "km" : "mi"));
      showText(values[1], duration(t.seconds));
      showText(values[2], convert((float) (t.meters / Math.max(1, t.seconds))) + u);
      showText(values[3], convert(t.peak) + u);
      showText(values[4], duration(t.seconds - t.stopped - (daily ? 0 : trips.unclassified)));
      showText(values[5], duration(t.stopped));
      showText(record, Recorder.active ? "Stop background GPS" : "Background GPS");
    }
  }

  String duration(double s) {
    int n = (int) Math.max(0, s);
    return n >= 3600
        ? String.format(Locale.US, "%dh %02dm", n / 3600, (n / 60) % 60)
        : String.format(Locale.US, "%dm %02ds", n / 60, n % 60);
  }

  private final Runnable tripTick =
      () -> {
        tripChanged();
        scheduleTrip();
      };

  private void scheduleTrip() {
    h.removeCallbacks(tripTick);
    if (live && page == 2) h.postDelayed(tripTick, flag("lite") ? 2000 : 1000);
  }

  // Occasional reconciliation for head units that drop broadcasts or session callbacks.
  private final Runnable reconcile =
      new Runnable() {
        public void run() {
          if (!live) return;
          refreshVolume.run();
          signals.sync();
          themeChanged();
          weatherChanged();
          h.postDelayed(this, flag("lite") ? 30000 : 15000);
        }
      };

  private boolean started;

  // The window's first non-empty bounds and onResume can arrive in either order.
  // Subscribe once per foreground interval, when there is a dashboard to update.
  private void startDashboard() {
    started = true;
    if (signals == null) {
      signals = new Signals(this);
      gps = getSystemService(LocationManager.class);
      volMax = Math.max(1, audio.getStreamMaxVolume(MUSIC));
      DockDefaults.initialize(this);
    }
    hasGpsPermission = permitted();
    signals.start();
    if (scanWhenResumed) {
      scanWhenResumed = false;
      tach.scan();
    } else tach.refresh();
    listen();
    h.postDelayed(reconcile, flag("lite") ? 30000 : 15000);
    options.startup();
  }

  protected void onResume() {
    super.onResume();
    live = true;
    if (unit == 0) {
      if (base.getWidth() > 0) {
        base.removeCallbacks(resize);
        base.post(resize);
      }
      return;
    }
    startDashboard();
    if (needsThemeChange()) {
      // A full layout also refreshes media, the dock and the trip timer.
      layout();
    } else if (dial != null) {
      update();
      dial.invalidate();
      dock.refresh(0);
      scheduleTrip();
    }
  }

  protected void onPause() {
    playback.cancel();
    live = false;
    tach.pause();
    h.removeCallbacks(options.launch);
    if (started) signals.stop();
    started = false;
    dock.stop();
    options.invalidateApps();
    h.removeCallbacks(tripTick);
    h.removeCallbacks(reconcile);
    h.removeCallbacks(expireSpeed);
    h.removeCallbacks(refreshVolume);
    if (tracking)
      try {
        gps.removeUpdates(this);
      } catch (Exception ignored) {
      }
    tracking = false;
    if (Recorder.active) trips().save();
    else if (trips != null) trips.gap();
    speed = -1;
    player = null;
    super.onPause();
  }

  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    if (side != null && page != 0) panel(0);
  }

  public void onBackPressed() {
    if (page != 0) panel(0);
    else if (tach.visible) tach.show(false);
    else if (!getIntent().hasCategory(Intent.CATEGORY_HOME)) super.onBackPressed();
  }
}
