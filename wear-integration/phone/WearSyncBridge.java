package com.turkhunmete.namazvakti;

import android.content.Context;
import android.util.Log;
import android.webkit.JavascriptInterface;
import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.wearable.PutDataMapRequest;
import com.google.android.gms.wearable.Wearable;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;

public final class WearSyncBridge {
    private static final String PATH = "/namaz/v1/snapshot";
    private final Context context;
    private String published = "";
    private boolean busy;
    public WearSyncBridge(Context context) { this.context = context.getApplicationContext(); }

    @JavascriptInterface public synchronized void publishSnapshot(String json) {
        if (json == null || json.equals(published) || busy ||
                json.getBytes(StandardCharsets.UTF_8).length > 90000) return;
        try {
            JSONObject data = new JSONObject(json);
            if (data.optInt("schema") != 1 || data.optJSONArray("records") == null) return;
            if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
                    != ConnectionResult.SUCCESS) return;
            PutDataMapRequest request = PutDataMapRequest.create(PATH);
            request.getDataMap().putString("json", json);
            request.getDataMap().putLong("sentAt", System.currentTimeMillis());
            busy = true;
            Wearable.getDataClient(context).putDataItem(request.asPutDataRequest().setUrgent())
                    .addOnCompleteListener(task -> {
                        synchronized (WearSyncBridge.this) {
                            busy = false;
                            if (task.isSuccessful()) published = json;
                            else Log.w("WearSync", "Publish failed; next foreground tick retries", task.getException());
                        }
                    });
        } catch (Exception e) {
            busy = false;
            Log.w("WearSync", "Data Layer unavailable", e);
        }
    }
}
