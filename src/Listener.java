package local.drive.dashboard;

import android.app.*;
import android.service.notification.*;

public class Listener extends NotificationListenerService {
  static String route = "", summary = "";
  static PendingIntent open;
  static Runnable changed;

  public void onListenerConnected() {
    refresh();
  }

  public void onListenerDisconnected() {
    clear();
    if (changed != null) changed.run();
  }

  public void onNotificationPosted(StatusBarNotification n) {
    refresh();
  }

  public void onNotificationRemoved(StatusBarNotification n) {
    refresh();
  }

  static void clear() {
    route = summary = "";
    open = null;
  }

  static String field(Notification n, String key) {
    if (n == null || n.extras == null) return "";
    CharSequence s = n.extras.getCharSequence(key);
    if (s == null) return "";
    return s.subSequence(0, Math.min(256, s.length())).toString().replace('\n', ' ').trim();
  }

  void refresh() {
    clear();
    try {
      StatusBarNotification[] all = getActiveNotifications();
      if (all == null) return;
      long latest = 0;
      for (StatusBarNotification s : all) {
        Notification n = s.getNotification();
        if (n == null
            || !Notification.CATEGORY_NAVIGATION.equals(n.category)
            || s.getPostTime() < latest) continue;
        String t = field(n, Notification.EXTRA_TITLE), d = field(n, Notification.EXTRA_TEXT);
        if (d.isEmpty()) d = field(n, Notification.EXTRA_BIG_TEXT);
        if (t.isEmpty()) {
          t = d;
          d = "";
        }
        if (t.isEmpty()) continue;
        summary = field(n, Notification.EXTRA_SUB_TEXT);
        route = t + "\n" + d;
        open =
            n.contentIntent != null
                    && s.getPackageName().equals(n.contentIntent.getCreatorPackage())
                ? n.contentIntent
                : null;
        latest = s.getPostTime();
      }
    } catch (RuntimeException ignored) {
      clear();
    } finally {
      if (changed != null) changed.run();
    }
  }
}
