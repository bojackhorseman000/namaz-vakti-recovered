package com.turkhunmete.namazvakti.wear;

import android.content.Context;
import android.content.SharedPreferences;
import com.google.android.gms.wearable.DataItem;
import com.google.android.gms.wearable.DataMap;
import com.google.android.gms.wearable.DataMapItem;
import org.json.JSONObject;

final class SnapshotStore {
    static final String PATH = "/namaz/v1/snapshot";
    static final String JSON = "json";
    static final String SENT = "sentAt";
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("wear_snapshot", Context.MODE_PRIVATE); }
    static synchronized void accept(Context c, DataItem item) {
        if (!PATH.equals(item.getUri().getPath())) return;
        try {
            DataMap map = DataMapItem.fromDataItem(item).getDataMap();
            String json = map.getString(JSON);
            long sent = map.getLong(SENT);
            if (json == null || json.length() > 90000 || sent <= 0) return;
            JSONObject obj = new JSONObject(json);
            if (obj.optInt("schema") != 1 || obj.optJSONArray("records") == null) return;
            SharedPreferences p = prefs(c);
            if (sent < p.getLong(SENT, 0)) return;
            p.edit().putString(JSON, json).putLong(SENT, sent).apply();
        } catch (Exception ignored) { /* Do not replace valid offline data. */ }
    }
}
