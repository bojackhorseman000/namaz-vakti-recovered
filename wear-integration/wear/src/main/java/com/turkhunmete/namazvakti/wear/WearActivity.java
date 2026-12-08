package com.turkhunmete.namazvakti.wear;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.google.android.gms.wearable.DataItem;
import com.google.android.gms.wearable.DataItemBuffer;
import com.google.android.gms.wearable.Wearable;
import org.json.JSONArray;
import org.json.JSONObject;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class WearActivity extends Activity {
    private static final int GOLD = 0xffe4c861;
    private static final int MUTED = 0xffb0b0b4;
    private static final String[] KEYS = {"sabah","sabah_sonu","ogle","ikindi","aksam","yatsi","yatsi_sonu"};
    private static final String[] LABELS = {"Sabah","Sabah sonu","Öğle","İkindi","Akşam","Yatsı","Yatsı sonu"};
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView city, active, next, countdown, times, tracking, status;
    private SharedPreferences prefs;
    private final Runnable ticker = new Runnable() {
        @Override public void run() { render(); handler.postDelayed(this, 1000); }
    };
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (p,k) -> handler.post(this::render);
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private TextView text(LinearLayout parent, int size, int color) {
        TextView v = new TextView(this);
        v.setTextSize(size); v.setTextColor(color); v.setGravity(Gravity.CENTER);
        v.setPadding(0,dp(3),0,dp(3)); parent.addView(v);
        return v;
    }
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = SnapshotStore.prefs(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL); body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(dp(24),dp(24),dp(24),dp(24)); body.setBackgroundColor(Color.BLACK);
        scroll.addView(body); setContentView(scroll);
        city = text(body,13,MUTED); active = text(body,14,Color.WHITE);
        next = text(body,17,GOLD); countdown = text(body,30,GOLD);
        times = text(body,15,Color.WHITE); tracking = text(body,13,GOLD);
        status = text(body,11,MUTED);
        Button refresh = new Button(this);
        refresh.setText("Yenile"); refresh.setOnClickListener(v -> refresh());
        body.addView(refresh);
        render();
    }
    @Override protected void onResume() {
        super.onResume(); prefs.registerOnSharedPreferenceChangeListener(listener);
        handler.removeCallbacks(ticker); handler.post(ticker); refresh();
    }
    @Override protected void onPause() {
        prefs.unregisterOnSharedPreferenceChangeListener(listener);
        handler.removeCallbacks(ticker); super.onPause();
    }
    private void refresh() {
        try {
            Wearable.getDataClient(this).getDataItems().addOnSuccessListener(items -> {
                try { for (DataItem item : items) SnapshotStore.accept(this,item); }
                finally { items.release(); }
                render();
            }).addOnFailureListener(e -> render());
        } catch (Exception ignored) { render(); }
    }
    private JSONObject find(JSONArray rows, LocalDate date) {
        if (rows == null) return null;
        for (int i=0;i<rows.length();i++) {
            JSONObject r=rows.optJSONObject(i);
            if (r!=null && date.toString().equals(r.optString("date"))) return r;
        }
        return null;
    }
    private ZonedDateTime boundary(JSONObject row, int index, ZoneId zone) {
        if (row == null) return null;
        try { return LocalDate.parse(row.getString("date")).atTime(LocalTime.parse(row.getString(KEYS[index]))).atZone(zone); }
        catch (Exception e) { return null; }
    }
    private void empty(String message) {
        active.setText(""); next.setText(message); countdown.setText("—"); times.setText(""); tracking.setText("");
    }
    private void render() {
        if (city == null) return;
        String raw = prefs.getString(SnapshotStore.JSON,"");
        city.setText("Namaz Vakti");
        status.setText("Telefon uygulamasını açın.");
        if (raw.isEmpty()) { empty("Veri bekleniyor"); return; }
        try {
            JSONObject snapshot = new JSONObject(raw);
            ZoneId zone;
            try { zone = ZoneId.of(snapshot.optString("zone","Asia/Istanbul")); }
            catch (Exception e) { zone = ZoneId.of("Asia/Istanbul"); }
            ZonedDateTime now = ZonedDateTime.now(zone);
            LocalDate date = now.toLocalDate();
            city.setText(snapshot.optString("city","Kayseri") + " · " + date.format(DateTimeFormatter.ofPattern("dd MMM", new Locale("tr","TR"))));
            long sent = prefs.getLong(SnapshotStore.SENT,0);
            status.setText("Son aktarım: " + Instant.ofEpochMilli(sent).atZone(zone).format(DateTimeFormatter.ofPattern("dd.MM HH:mm")));
            JSONArray rows = snapshot.optJSONArray("records");
            JSONObject today = find(rows,date);
            if (today==null) { empty("Bugünün takvimi yok"); return; }
            JSONObject tomorrow = find(rows,date.plusDays(1));
            ZonedDateTime nearest = null;
            int nearestIndex = -1, previous = -1;
            StringBuilder list = new StringBuilder();
            for (int i=0;i<KEYS.length;i++) {
                ZonedDateTime t=boundary(today,i,zone);
                if (t!=null && !t.isAfter(now)) previous=i;
                if (t!=null && t.isAfter(now) && (nearest==null || t.isBefore(nearest))) { nearest=t; nearestIndex=i; }
                list.append(LABELS[i]).append("  ").append(today.optString(KEYS[i],"—"));
                if (i<KEYS.length-1) list.append('\n');
            }
            if (nearest==null) {
                for (int i=0;i<KEYS.length;i++) {
                    ZonedDateTime t=boundary(tomorrow,i,zone);
                    if (t!=null && t.isAfter(now) && (nearest==null || t.isBefore(nearest))) { nearest=t; nearestIndex=i; }
                }
            }
            String[] phases={"Sabah","Sabah vakti bitti","Öğle","İkindi","Akşam","Yatsı","Yatsı vakti bitti"};
            active.setText(previous<0?"Sabah öncesi":phases[previous]);
            if (nearest==null) { next.setText("Sonraki vakit verisi yok"); countdown.setText("—"); }
            else {
                next.setText(LABELS[nearestIndex] + " · " + nearest.format(DateTimeFormatter.ofPattern("HH:mm")));
                long seconds=Math.max(0,Duration.between(now,nearest).getSeconds());
                countdown.setText(String.format(Locale.ROOT,"%02d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60));
            }
            times.setText(list.toString());
            JSONObject done=snapshot.optJSONObject("done");
            if (date.toString().equals(snapshot.optString("trackerDate")) && done!=null) {
                int n=0; for (int i : new int[]{0,2,3,4,5}) if (done.optBoolean(KEYS[i])) n++;
                tracking.setText("Bugün kılınan: "+n+"/5");
            } else tracking.setText("Bugünkü takip verisi bekleniyor");
        } catch (Exception e) { empty("Takvim okunamadı"); }
    }
}
