package com.turkhunmete.namazvakti;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public class PrayerCalendarTest {
 private JSONObject day(String date)throws JSONException {
  JSONObject row=new JSONObject().put("date",date);
  String[] times={"07:00","07:50","12:30","15:00","17:30","18:15","19:00"};
  for(int i=0;i<times.length;i++)row.put(PrayerCalendar.KEYS[i],times[i]);
  return row;
 }
 @Test public void istanbulMidnightAndClock(){
  TimeZone old=TimeZone.getDefault();
  try{
   TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"));
   assertEquals(1798750800000L,PrayerCalendar.millis("2027-01-01","00:00"));
   assertEquals("2027-01-01",PrayerCalendar.date(PrayerCalendar.millis("2027-01-01","00:00")));
  }finally{TimeZone.setDefault(old);}
 }
 @Test public void gapAndExpiry()throws Exception{
  JSONObject row=day("2027-01-01");
  assertEquals(0,PrayerCalendar.active(row,PrayerCalendar.millis("2027-01-01","07:00")));
  assertEquals(-1,PrayerCalendar.active(row,PrayerCalendar.millis("2027-01-01","07:50")));
  assertEquals(5,PrayerCalendar.active(row,PrayerCalendar.millis("2027-01-01","18:15")));
  assertEquals(-1,PrayerCalendar.active(row,PrayerCalendar.millis("2027-01-01","19:00")));
  assertEquals(-1,PrayerCalendar.active(null,0));
 }
 @Test(expected=IllegalArgumentException.class) public void rejectsInvalidDate(){PrayerCalendar.millis("2027-02-29","07:00");}
 @Test(expected=IllegalArgumentException.class) public void rejectsInvalidTime(){PrayerCalendar.millis("2027-01-01","25:00");}
 @Test(expected=IllegalArgumentException.class) public void rejectsDuplicate()throws Exception{PrayerCalendar.validate(new JSONArray().put(day("2027-01-01")).put(day("2027-01-01")));}
 @Test(expected=IllegalArgumentException.class) public void rejectsWrongOrder()throws Exception{PrayerCalendar.validate(new JSONArray().put(day("2027-01-01").put("ikindi","06:00")));}
 @Test public void retainsYearBoundary()throws Exception{assertEquals(2,PrayerCalendar.validate(new JSONArray().put(day("2026-12-31")).put(day("2027-01-01"))).size());}
}
