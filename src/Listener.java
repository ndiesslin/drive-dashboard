package local.drive.dashboard;
import android.app.*;
import android.service.notification.*;
public class Listener extends NotificationListenerService {
 static String route="",summary="";
 static PendingIntent open;
 public void onListenerConnected(){refresh();}
 public void onListenerDisconnected(){route=summary="";open=null;}
 public void onNotificationPosted(StatusBarNotification n){refresh();}
 public void onNotificationRemoved(StatusBarNotification n){refresh();}
 void refresh(){
  route=summary="";open=null;
  try{
   for(StatusBarNotification s:getActiveNotifications()){
    Notification n=s.getNotification();
    if(!Notification.CATEGORY_NAVIGATION.equals(n.category))continue;
    String t=n.extras.getCharSequence(Notification.EXTRA_TITLE,"").toString();
    String d=n.extras.getCharSequence(Notification.EXTRA_TEXT,"").toString();
    if((t+d).trim().isEmpty())continue;
    summary=n.extras.getCharSequence(Notification.EXTRA_SUB_TEXT,"").toString();
    route=t+"\n"+d;open=n.contentIntent;break;
   }
  }catch(RuntimeException ignored){}
 }
}
