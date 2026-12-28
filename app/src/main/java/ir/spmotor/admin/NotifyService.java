package ir.spmotor.admin;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.IBinder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/**
 * Foreground service that keeps a light polling connection to the server and
 * posts native Android notifications (same idea as Telegram's background service).
 * It works even when the WebView UI is closed / the screen is off.
 */
public class NotifyService extends Service {
    private static final String CHANNEL_SERVICE = "spmotor_service";
    private static final String CHANNEL_EVENTS = "spmotor_events";
    private static final int SERVICE_NOTIFICATION_ID = 101;
    private static final int POLL_INTERVAL_MS = 5000;

    private Thread worker;
    private volatile boolean running = true;

    @Override
    public void onCreate() {
        super.onCreate();
        createChannels();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        createChannels();
        startForeground(SERVICE_NOTIFICATION_ID, buildServiceNotification());
        if (worker == null || !worker.isAlive()) {
            running = true;
            worker = new Thread(new Runnable() {
                @Override
                public void run() {
                    loop();
                }
            });
            worker.start();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void createChannels() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            NotificationChannel events = new NotificationChannel(
                    CHANNEL_EVENTS,
                    "اعلان‌های سپهرموتور (سفارش، گفتگو، ثبت‌نام)",
                    NotificationManager.IMPORTANCE_HIGH);
            events.setDescription("اعلان سفارش جدید، پیام گفتگوی آنلاین و ثبت‌نام کاربر جدید");
            events.enableVibration(true);
            nm.createNotificationChannel(events);

            NotificationChannel service = new NotificationChannel(
                    CHANNEL_SERVICE,
                    "سرویس دریافت اعلان سپهرموتور",
                    NotificationManager.IMPORTANCE_LOW);
            service.setDescription("اتصال پس‌زمینه برای دریافت اعلان‌های مدیریت");
            service.setShowBadge(false);
            nm.createNotificationChannel(service);
        }
    }

    private Notification buildServiceNotification() {
        Intent open = new Intent(this, LauncherActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pending = PendingIntent.getActivity(this, 0, open, flags);

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            builder = new Notification.Builder(this, CHANNEL_SERVICE);
        } else {
            builder = new Notification.Builder(this);
        }
        return builder
                .setContentTitle("سپهرموتور")
                .setContentText("در حال دریافت اعلان‌های سفارش، گفتگو و ثبت‌نام")
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentIntent(pending)
                .setOngoing(true)
                .build();
    }

    private void loop() {
        while (running) {
            try {
                SharedPreferences prefs = getSharedPreferences("spmotor_admin", MODE_PRIVATE);
                String token = prefs.getString("device_token", "");
                if (token == null || token.isEmpty()) {
                    Thread.sleep(5000);
                    continue;
                }
                boolean initialized = prefs.getBoolean("initialized", false);
                if (!initialized) {
                    JSONObject init = fetch(token, -1);
                    if (init != null) {
                        long latest = init.optLong("latestId", 0);
                        prefs.edit().putLong("last_id", latest).putBoolean("initialized", true).apply();
                    } else {
                        Thread.sleep(5000);
                        continue;
                    }
                } else {
                    long last = prefs.getLong("last_id", 0);
                    JSONObject result = fetch(token, last);
                    if (result != null) {
                        JSONArray events = result.optJSONArray("events");
                        long latest = result.optLong("latestId", last);
                        if (events != null) {
                            for (int i = 0; i < events.length(); i++) {
                                JSONObject event = events.optJSONObject(i);
                                if (event != null) showEvent(event);
                            }
                        }
                        prefs.edit().putLong("last_id", latest).apply();
                    } else {
                        Thread.sleep(8000);
                        continue;
                    }
                }
                Thread.sleep(POLL_INTERVAL_MS);
            } catch (InterruptedException e) {
                break;
            } catch (Exception e) {
                try {
                    Thread.sleep(5000);
                } catch (InterruptedException ie) {
                    break;
                }
            }
        }
    }

    private JSONObject fetch(String token, long after) {
        HttpURLConnection conn = null;
        try {
            String url = "https://spmotor.ir/api/android/notifications?after=" + after
                    + "&token=" + URLEncoder.encode(token, "UTF-8");
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("Accept", "application/json");
            if (conn.getResponseCode() != 200) return null;
            BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            reader.close();
            return new JSONObject(sb.toString());
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private void showEvent(JSONObject event) {
        try {
            String title = event.optString("title", "سپهرموتور");
            String body = event.optString("body", "");
            String url = event.optString("url", "/admin");
            int id = event.optInt("id", 0);
            if (id == 0) id = (int) (System.currentTimeMillis() % 1000000);

            Intent open = new Intent(this, LauncherActivity.class);
            open.putExtra("open_url", url);
            open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pending = PendingIntent.getActivity(this, id, open, flags);

            Notification.Builder builder;
            if (Build.VERSION.SDK_INT >= 26) {
                builder = new Notification.Builder(this, CHANNEL_EVENTS);
            } else {
                builder = new Notification.Builder(this);
            }
            builder.setContentTitle(title)
                    .setContentText(body)
                    .setStyle(new Notification.BigTextStyle().bigText(body))
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setAutoCancel(true)
                    .setContentIntent(pending);
            if (Build.VERSION.SDK_INT < 26) {
                builder.setDefaults(Notification.DEFAULT_ALL);
            }

            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            nm.notify(id, builder.build());
        } catch (Exception ignored) {
            // malformed event
        }
    }
}
