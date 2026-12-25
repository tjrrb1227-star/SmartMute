package kr.co.smartmute.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.telephony.TelephonyManager;

/** Android 17에서도 벨 모드를 바꿀 수 있도록 항상 켜 두는 서비스. */
public class MuteService extends Service {

    private static final String CHANNEL = "smart_mute_running";

    private final BroadcastReceiver phoneState = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String state = intent.getStringExtra(TelephonyManager.EXTRA_STATE);

            if (TelephonyManager.EXTRA_STATE_IDLE.equals(state)
                    || TelephonyManager.EXTRA_STATE_OFFHOOK.equals(state)) {
                VipRing.restore(context);
                ScheduleUtils.configure(context);
            }
        }
    };

    public static void start(Context context) {
        try {
            context.startForegroundService(new Intent(context, MuteService.class));
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();

        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, "동작 상태",
                        NotificationManager.IMPORTANCE_LOW));

        Notification notification = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_lock_silent_mode)
                .setContentTitle("스마트 무음벨소리 동작 중")
                .setContentIntent(PendingIntent.getActivity(this, 0,
                        new Intent(this, MainActivity.class),
                        PendingIntent.FLAG_IMMUTABLE))
                .build();

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, notification);
        }

        IntentFilter filter =
                new IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED);

        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(phoneState, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(phoneState, filter);
        }

        VipRing.restore(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        ScheduleUtils.configure(this);
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        unregisterReceiver(phoneState);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
