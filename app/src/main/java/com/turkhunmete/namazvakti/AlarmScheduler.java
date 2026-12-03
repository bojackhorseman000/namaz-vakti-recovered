package com.turkhunmete.namazvakti;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;
import org.json.*;
import java.util.*;

public final class AlarmScheduler {
    private static final String TAG="NamazV53", PREF="v53_schedule", CONF="prayer_confirmations", RUNTIME="alarm_runtime_v53";
    static final String EVENT="v53.EVENT",REPEAT="v53.REPEAT",DONE="v53.DONE";
    private static final int EVENT_ID=5301,REPEAT_ID=5302,STATUS=1000,ACTIVE=5200,PRE=5303,TEST=5304;
    private static final long TEN=600000L;
    private static String cachedRaw="";
    private static JSONObject cfg;
    private static TreeMap<String,JSONObject> rows;
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREF,0);}
    private static SharedPreferences conf(Context c){return c.getSharedPreferences(CONF,0);}
    private static SharedPreferences run(Context c){return c.getSharedPreferences(RUNTIME,0);}
    private static boolean load(Context c)throws JSONException{
        String raw=prefs(c).getString("config","");
        if(raw.isEmpty())return false;
        if(!raw.equals(cachedRaw)||rows==null){JSONObject next=new JSONObject(raw);TreeMap<String,JSONObject> valid=PrayerCalendar.validate(next.getJSONArray("calendar"));cfg=next;rows=valid;cachedRaw=raw;}
        return true;
    }
    static boolean exact(Context c){AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);return a!=null&&(Build.VERSION.SDK_INT<31||a.canScheduleExactAlarms());}
    static boolean notifications(Context c){NotificationManager n=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);return n!=null&&(Build.VERSION.SDK_INT<24||n.areNotificationsEnabled())&&(Build.VERSION.SDK_INT<33||c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED);}
    static boolean validKey(String k){return k!=null&&k.matches("\\d{4}-\\d{2}-\\d{2}_(sabah|ogle|ikindi|aksam|yatsi)");}
    private static int flags(){return PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;}
    private static void arm(Context c,String action,int id,long due,String key){
        AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(a==null)throw new IllegalStateException("AlarmManager yok");
        PendingIntent p=PendingIntent.getBroadcast(c,id,new Intent(c,AlarmReceiver.class).setAction(action).putExtra("due",due).putExtra("key",key),flags());
        try{if(exact(c))a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,p);else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,p);}
        catch(SecurityException e){Log.w(TAG,"Tam alarm izni değişti",e);a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,p);}
    }
    private static void cancel(Context c,String action,int id){
        AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent p=PendingIntent.getBroadcast(c,id,new Intent(c,AlarmReceiver.class).setAction(action),PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE);
        if(p!=null){if(a!=null)a.cancel(p);p.cancel();}
    }
    private static boolean enabled(int i){JSONObject s=cfg.optJSONObject("enabled");return s==null||s.optBoolean(PrayerCalendar.KEYS[i],true);}
    private static int pre(){return Math.max(0,Math.min(180,cfg.optInt("preMinutes",10)));}
    private static String key(JSONObject r,int i){return r.optString("date")+"_"+PrayerCalendar.KEYS[i];}
    private static boolean done(Context c,String k){return conf(c).getBoolean(k,false);}
    private static void removeNotice(Context c,int id){NotificationManager n=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);if(n!=null)n.cancel(id);}
    private static void stopRepeat(Context c){cancel(c,REPEAT,REPEAT_ID);run(c).edit().remove("active").remove("repeatDue").apply();removeNotice(c,ACTIVE);}
    private static String currentKey(long now){
        JSONObject r=rows.get(PrayerCalendar.date(now));int i=PrayerCalendar.active(r,now);
        return i>=0&&enabled(i)?key(r,i):"";
    }
    private static long expiry(String k){
        if(!validKey(k))return 0;JSONObject r=rows.get(k.substring(0,10));if(r==null)return 0;
        for(int i=0;i<PrayerCalendar.KEYS.length-1;i++)if(PrayerCalendar.isPrayer(i)&&key(r,i).equals(k))return PrayerCalendar.at(r,i+1);
        return 0;
    }
    static synchronized String getConfirmations(Context c){
        JSONObject out=new JSONObject();for(Map.Entry<String,?> e:conf(c).getAll().entrySet())if(validKey(e.getKey())&&e.getValue() instanceof Boolean)try{out.put(e.getKey(),e.getValue());}catch(JSONException ignored){}
        return out.toString();
    }
    static synchronized void importTracker(Context c,String raw,boolean replace)throws JSONException{
        JSONObject tracker=new JSONObject(raw);SharedPreferences.Editor edit=conf(c).edit();if(replace)edit.clear();
        for(Iterator<String> it=tracker.keys();it.hasNext();){
            String date=it.next();JSONObject day=tracker.optJSONObject(date);if(day==null)continue;
            for(String p:PrayerCalendar.KEYS){String k=date+"_"+p;if(validKey(k)&&day.has(p)&&(replace||!conf(c).contains(k)))edit.putBoolean(k,day.optBoolean(p,false));}
        }
        edit.apply();if(replace)stopRepeat(c);
    }
    static synchronized void setDone(Context c,String k,boolean yes){
        if(!validKey(k))return;conf(c).edit().putBoolean(k,yes).apply();
        if(yes&&k.equals(run(c).getString("active","")))stopRepeat(c);
    }
    static synchronized String configure(Context c,String raw){
        try{
            if(!raw.equals(prefs(c).getString("config",""))){
                JSONObject next=new JSONObject(raw);TreeMap<String,JSONObject> valid=PrayerCalendar.validate(next.getJSONArray("calendar"));
                prefs(c).edit().putString("config",raw).apply();cfg=next;rows=valid;cachedRaw=raw;
                cancel(c,EVENT,EVENT_ID);run(c).edit().remove("eventDue").apply();
            }
            refresh(c);return state(c);
        }catch(Exception e){Log.e(TAG,"Takvim/alarm yapılandırması",e);return "Hata: "+e.getMessage();}
    }
    static String state(Context c){return (notifications(c)?"Bildirim izni var. ":"Bildirimler kapalı. ")+(exact(c)?"Tam alarm izni var.":"Tam alarm izni yok; bildirim gecikebilir.");}
    static synchronized void refresh(Context c){
        try{
            if(!load(c))return;long now=System.currentTimeMillis();
            String active=currentKey(now),saved=run(c).getString("active","");
            if(!saved.isEmpty()){
                if(!saved.equals(active)||done(c,saved)||!notifications(c))stopRepeat(c);
                else{
                    long due=run(c).getLong("repeatDue",now+TEN);
                    if(due<=now)due=now+1000;
                    if(due<expiry(saved)){run(c).edit().putLong("repeatDue",due).apply();arm(c,REPEAT,REPEAT_ID,due,saved);}
                    else cancel(c,REPEAT,REPEAT_ID);
                }
            }
            long previous=run(c).getLong("eventDue",0);
            if(previous>0&&previous<=now){
                deliver(c,previous,now);
            }
            long next=PrayerCalendar.nextMidnight(now);String today=PrayerCalendar.date(now);int before=pre();
            for(JSONObject row:rows.tailMap(today,true).values()){
                if(PrayerCalendar.at(row,0)-before*60000L>next)break;
                for(int i=0;i<PrayerCalendar.KEYS.length;i++){
                    long at=PrayerCalendar.at(row,i);if(at>now&&at<next)next=at;
                    if(PrayerCalendar.isPrayer(i)&&enabled(i)&&before>0){long p=at-before*60000L;if(p>now&&p<next)next=p;}
                }
            }
            run(c).edit().putLong("eventDue",next).apply();arm(c,EVENT,EVENT_ID,next,"");publishStatus(c,now);
        }catch(Exception e){Log.e(TAG,"Alarm yenileme başarısız",e);}
    }
    private static void deliver(Context c,long due,long now){
        // Clear due before posting; repeated deliveries cannot create a duplicate.
        run(c).edit().remove("eventDue").apply();
        if(due<=0||due>now||now-due>6*60*60000L)return;
        int before=pre();
        for(JSONObject row:rows.tailMap(PrayerCalendar.date(due),true).values()){
            if(PrayerCalendar.at(row,0)-before*60000L>now)break;
            for(int i=0;i<PrayerCalendar.KEYS.length;i++){
                if(!PrayerCalendar.isPrayer(i)||!enabled(i))continue;
                long at=PrayerCalendar.at(row,i);String k=key(row,i);
                if(at>=due&&at<=now&&now<PrayerCalendar.at(row,i+1)&&!done(c,k)&&notifications(c)){
                    stopRepeat(c);post(c,cfg,row,i,false,false);
                    long repeat=now+TEN;run(c).edit().putString("active",k).putLong("repeatDue",repeat).apply();
                    if(repeat<PrayerCalendar.at(row,i+1))arm(c,REPEAT,REPEAT_ID,repeat,k);
                }else if(before>0&&at-before*60000L>=due&&at-before*60000L<=now&&now<at&&!done(c,k))post(c,cfg,row,i,true,false);
            }
        }
    }
    static synchronized void onEvent(Context c,long due){
        try{if(load(c)&&due==run(c).getLong("eventDue",0))deliver(c,due,System.currentTimeMillis());}
        catch(Exception e){Log.e(TAG,"Alarm teslimi",e);}finally{refresh(c);}
    }
    static synchronized void onRepeat(Context c,String k,long due){
        try{
            if(!load(c)||!validKey(k)||!k.equals(run(c).getString("active",""))||due!=run(c).getLong("repeatDue",0))return;
            long now=System.currentTimeMillis();
            if(!k.equals(currentKey(now))||done(c,k)||now>=expiry(k)||!notifications(c)){stopRepeat(c);return;}
            JSONObject row=rows.get(k.substring(0,10));
            for(int i=0;i<PrayerCalendar.KEYS.length;i++)if(key(row,i).equals(k)){post(c,cfg,row,i,false,false);break;}
            run(c).edit().putLong("repeatDue",now+TEN).apply();
        }catch(Exception e){Log.e(TAG,"Tekrar alarmı",e);}finally{refresh(c);}
    }
    private static String option(JSONObject c,String name,String def,String... allowed){String v=c.optString(name,def);for(String a:allowed)if(a.equals(v))return v;return def;}
    private static Uri sound(Context c,String s){if("none".equals(s))return null;if("default".equals(s))return Settings.System.DEFAULT_NOTIFICATION_URI;return Uri.parse("android.resource://"+c.getPackageName()+"/"+R.raw.namaz_bip);}
    private static long[] vibration(String v){return "off".equals(v)?new long[]{0}:"short".equals(v)?new long[]{0,180}:"long".equals(v)?new long[]{0,650}:new long[]{0,250,120,250};}
    private static Notification.Builder builder(Context c,JSONObject settings,boolean quiet){
        String mode=quiet?"silent":option(settings,"mode","vibrate","silent","vibrate","sound");
        String s=option(settings,"sound","bip","bip","default","none"),v=option(settings,"vibration","double","off","short","double","long");
        boolean vib=!quiet&&!"silent".equals(mode)&&!"off".equals(v);Uri uri="sound".equals(mode)?sound(c,s):null;
        String id=quiet?"namaz_v53_status":"namaz_v53_"+mode+"_"+s+"_"+v;Notification.Builder b;
        if(Build.VERSION.SDK_INT>=26){
            NotificationChannel ch=new NotificationChannel(id,quiet?"Namaz vakti özeti":"Namaz alarmı ("+mode+"/"+s+"/"+v+")",quiet||"silent".equals(mode)?NotificationManager.IMPORTANCE_LOW:NotificationManager.IMPORTANCE_HIGH);
            ch.setSound(uri,uri==null?null:new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build());ch.enableVibration(vib);if(vib)ch.setVibrationPattern(vibration(v));ch.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
            NotificationManager n=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);if(n!=null)n.createNotificationChannel(ch);
            b=new Notification.Builder(c,id);
        }else b=new Notification.Builder(c).setPriority(quiet?Notification.PRIORITY_LOW:Notification.PRIORITY_HIGH).setSound(uri).setVibrate(vib?vibration(v):new long[]{0});
        return b.setSmallIcon(R.drawable.ic_stat_moon).setColor(0xffe4c861).setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class),flags()));
    }
    @android.annotation.SuppressLint("MissingPermission") // notifications() checks POST_NOTIFICATIONS; notify is guarded against revocation.
    private static void post(Context c,JSONObject settings,JSONObject row,int i,boolean isPre,boolean test){
        if(!notifications(c))return;
        String label=PrayerCalendar.LABELS[i],time=row.optString(PrayerCalendar.KEYS[i]),k=key(row,i);
        String title=(test?"Test • ":"")+label+(isPre?" vaktine "+pre()+" dk kaldı":" vakti");
        String style=option(settings,"style","detailed","simple","detailed","manevi"),body="Kayseri • "+time;
        if(!"simple".equals(style)&&!isPre&&!test)body+="\nKıldıysan bildirimden onayla.";
        if("manevi".equals(style)&&isPre)body+="\nHazırlık vakti.";
        Notification.Builder b=builder(c,settings,false).setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body)).setAutoCancel(isPre||test).setOngoing(!isPre&&!test);
        if(!isPre&&!test){
            Intent iDone=new Intent(c,AlarmReceiver.class).setAction(DONE).setData(Uri.parse("namaz://done/"+k)).putExtra("key",k);
            b.addAction(R.drawable.ic_stat_moon,"Kıldım",PendingIntent.getBroadcast(c,0,iDone,flags()));
        }
        NotificationManager n=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);if(n!=null){int id=test?TEST:isPre?PRE:ACTIVE;n.cancel(id);try{n.notify(id,b.build());}catch(SecurityException e){Log.w(TAG,"Bildirim izni değişti",e);}}
    }
    static synchronized void test(Context c,String raw){
        try{JSONObject s=new JSONObject(raw);JSONObject r=new JSONObject().put("date",PrayerCalendar.date(System.currentTimeMillis())).put("ogle","12:37");post(c,s,r,2,false,true);}
        catch(Exception e){Log.e(TAG,"Test bildirimi",e);}
    }
    @android.annotation.SuppressLint("MissingPermission") // notifications() checks POST_NOTIFICATIONS.
    private static void publishStatus(Context c,long now){
        if(!cfg.optBoolean("summary",true)||!notifications(c)){removeNotice(c,STATUS);return;}
        JSONObject row=rows.get(PrayerCalendar.date(now));String title="Takvim verisi yok",body="Kayseri için güncel takvimi yükle.";long next=0;
        if(row!=null){
            int a=PrayerCalendar.active(row,now);StringBuilder sb=new StringBuilder("Şimdi: "+(a<0?"Vakit arası":PrayerCalendar.LABELS[a]));
            for(int i=0;i<PrayerCalendar.KEYS.length;i++)sb.append("\n").append(PrayerCalendar.LABELS[i]).append(" ").append(row.optString(PrayerCalendar.KEYS[i]));
            body=sb.toString();title="Sıradaki vakit: veri yok";
            for(JSONObject r:rows.tailMap(PrayerCalendar.date(now),true).values()){
                if(!r.optString("date").equals(PrayerCalendar.date(now))&&!r.optString("date").equals(PrayerCalendar.date(PrayerCalendar.nextMidnight(now))))break;
                for(int i=0;i<PrayerCalendar.KEYS.length;i++)if(PrayerCalendar.at(r,i)>now){next=PrayerCalendar.at(r,i);title="Sıradaki: "+PrayerCalendar.LABELS[i]+" • "+r.optString(PrayerCalendar.KEYS[i]);break;}
                if(next>0)break;
            }
        }
        Notification.Builder b=builder(c,cfg,true).setContentTitle(title).setContentText(body.split("\n")[0]).setStyle(new Notification.BigTextStyle().bigText(body)).setOngoing(true).setOnlyAlertOnce(true);
        if(next>0&&Build.VERSION.SDK_INT>=24)b.setWhen(next).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true);else b.setShowWhen(false);
        NotificationManager n=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);if(n!=null)try{n.notify(STATUS,b.build());}catch(SecurityException e){Log.w(TAG,"Bildirim izni değişti",e);}
    }
}
