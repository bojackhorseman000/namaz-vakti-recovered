package com.turkhunmete.namazvakti;
import org.json.*;
import java.text.*;
import java.util.*;

public final class PrayerCalendar {
    public static final TimeZone ZONE=TimeZone.getTimeZone("Europe/Istanbul");
    public static final String[] KEYS={"sabah","sabah_sonu","ogle","ikindi","aksam","yatsi","yatsi_sonu"};
    public static final String[] LABELS={"Sabah","Sabah sonu","Öğle","İkindi","Akşam","Yatsı","Yatsı sonu"};
    private PrayerCalendar(){}
    public static boolean isPrayer(int i){return i==0||(i>=2&&i<=5);}
    private static SimpleDateFormat fmt(String p){SimpleDateFormat f=new SimpleDateFormat(p,Locale.US);f.setLenient(false);f.setTimeZone(ZONE);return f;}
    public static long millis(String date,String time){
        if(!date.matches("\\d{4}-\\d{2}-\\d{2}")||!time.matches("(?:[01]\\d|2[0-3]):[0-5]\\d"))throw new IllegalArgumentException("Geçersiz tarih/saat: "+date+" "+time);
        try{return fmt("yyyy-MM-dd HH:mm").parse(date+" "+time).getTime();}
        catch(ParseException e){throw new IllegalArgumentException("Geçersiz tarih: "+date,e);}
    }
    public static String date(long now){return fmt("yyyy-MM-dd").format(new Date(now));}
    public static long nextMidnight(long now){
        Calendar c=Calendar.getInstance(ZONE);c.setTimeInMillis(now);c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);c.add(Calendar.DATE,1);return c.getTimeInMillis();
    }
    public static TreeMap<String,JSONObject> validate(JSONArray rows)throws JSONException{
        if(rows==null||rows.length()==0||rows.length()>10000)throw new IllegalArgumentException("Takvim boş veya çok büyük.");
        TreeMap<String,JSONObject> map=new TreeMap<>();
        for(int n=0;n<rows.length();n++){
            JSONObject row=rows.getJSONObject(n);String date=row.getString("date");
            long prev=Long.MIN_VALUE;
            for(String key:KEYS){long t=millis(date,row.getString(key));if(t<=prev)throw new IllegalArgumentException("Vakit sırası hatalı: "+date);prev=t;}
            if(map.put(date,row)!=null)throw new IllegalArgumentException("Tekrarlanan tarih: "+date);
        }
        return map;
    }
    public static long at(JSONObject r,int i){return millis(r.optString("date"),r.optString(KEYS[i]));}
    public static int active(JSONObject r,long now){
        if(r==null)return -1;
        for(int i=0;i<KEYS.length-1;i++)if(isPrayer(i)&&now>=at(r,i)&&now<at(r,i+1))return i;
        return -1;
    }
}
