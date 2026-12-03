package com.turkhunmete.namazvakti;
import android.content.*;
public final class AlarmReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){
  if(i==null)return;String a=i.getAction();
  if(AlarmScheduler.DONE.equals(a))AlarmScheduler.setDone(c,i.getStringExtra("key"),true);
  else if(AlarmScheduler.EVENT.equals(a))AlarmScheduler.onEvent(c,i.getLongExtra("due",0));
  else if(AlarmScheduler.REPEAT.equals(a))AlarmScheduler.onRepeat(c,i.getStringExtra("key"),i.getLongExtra("due",0));
 }
}
