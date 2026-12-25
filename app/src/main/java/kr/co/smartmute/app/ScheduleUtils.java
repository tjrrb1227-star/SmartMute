package kr.co.smartmute.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;

import java.util.Calendar;

public class ScheduleUtils {

    public static final String ACTION_START =
            "kr.co.smartmute.app.ACTION_START_SILENT";

    public static final String ACTION_END =
            "kr.co.smartmute.app.ACTION_END_SILENT";

    private static final String PREFS = "smart_mute_settings";
    private static final String KEY_ENABLED = "schedule_enabled";
    private static final String KEY_START = "schedule_start";
    private static final String KEY_END = "schedule_end";
    private static final String KEY_PREVIOUS_MODE = "previous_ringer_mode";
    private static final String KEY_ACTIVE = "schedule_active";

    private static final int REQUEST_START = 1001;
    private static final int REQUEST_END = 1002;

    private ScheduleUtils() {
    }

    public static void configure(Context context) {
        android.content.SharedPreferences prefs =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        if (alarmManager == null) return;

        cancelAlarm(context, alarmManager, ACTION_START, REQUEST_START);
        cancelAlarm(context, alarmManager, ACTION_END, REQUEST_END);

        if (!prefs.getBoolean(KEY_ENABLED, false)) {
            restorePreviousMode(context);
            return;
        }

        int startMinute = prefs.getInt(KEY_START, 22 * 60);
        int endMinute = prefs.getInt(KEY_END, 7 * 60);

        scheduleNext(context, alarmManager,
                ACTION_START, REQUEST_START, startMinute);

        scheduleNext(context, alarmManager,
                ACTION_END, REQUEST_END, endMinute);

        applyCurrentSchedule(context, startMinute, endMinute);
    }

    private static void scheduleNext(
            Context context,
            AlarmManager alarmManager,
            String action,
            int requestCode,
            int minuteOfDay) {

        Calendar calendar = Calendar.getInstance();

        calendar.set(Calendar.HOUR_OF_DAY, minuteOfDay / 60);
        calendar.set(Calendar.MINUTE, minuteOfDay % 60);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        if (!calendar.after(Calendar.getInstance())) {
            calendar.add(Calendar.DAY_OF_YEAR, 1);
        }

        Intent intent = new Intent(context, ScheduleReceiver.class);
        intent.setAction(action);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE
        );

        // 절전(Doze) 중에도 동작하는 1회성 알람. 수신 시 configure()로 다시 예약한다.
        alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                calendar.getTimeInMillis(),
                pendingIntent
        );
    }

    private static void cancelAlarm(
            Context context,
            AlarmManager alarmManager,
            String action,
            int requestCode) {

        Intent intent = new Intent(context, ScheduleReceiver.class);
        intent.setAction(action);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE
                        | PendingIntent.FLAG_IMMUTABLE
        );

        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent);
            pendingIntent.cancel();
        }
    }

    private static void applyCurrentSchedule(
            Context context,
            int startMinute,
            int endMinute) {

        Calendar now = Calendar.getInstance();

        int currentMinute =
                now.get(Calendar.HOUR_OF_DAY) * 60
                        + now.get(Calendar.MINUTE);

        boolean shouldBeSilent;

        if (startMinute == endMinute) {
            shouldBeSilent = false;
        } else if (startMinute < endMinute) {
            shouldBeSilent =
                    currentMinute >= startMinute
                            && currentMinute < endMinute;
        } else {
            shouldBeSilent =
                    currentMinute >= startMinute
                            || currentMinute < endMinute;
        }

        if (shouldBeSilent) {
            startSilent(context);
        } else {
            restorePreviousMode(context);
        }
    }

    public static void startSilent(Context context) {
        AudioManager audioManager =
                (AudioManager) context.getSystemService(
                        Context.AUDIO_SERVICE);

        if (audioManager == null) return;

        android.content.SharedPreferences prefs =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        boolean alreadyActive = prefs.getBoolean(KEY_ACTIVE, false);
        int previousMode = audioManager.getRingerMode();

        // 실제로 무음 전환에 성공했을 때만 상태를 저장한다.
        if (!setRingerMode(context, AudioManager.RINGER_MODE_SILENT)) return;

        if (!alreadyActive) {
            prefs.edit()
                    .putInt(KEY_PREVIOUS_MODE, previousMode)
                    .putBoolean(KEY_ACTIVE, true)
                    .apply();
        }
    }

    public static void restorePreviousMode(Context context) {
        android.content.SharedPreferences prefs =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        if (!prefs.getBoolean(KEY_ACTIVE, false)) return;

        AudioManager audioManager =
                (AudioManager) context.getSystemService(
                        Context.AUDIO_SERVICE);

        if (audioManager == null) return;

        // 사용자가 도중에 직접 모드를 바꿨다면 덮어쓰지 않는다.
        if (audioManager.getRingerMode() == AudioManager.RINGER_MODE_SILENT) {
            int previousMode = prefs.getInt(
                    KEY_PREVIOUS_MODE,
                    AudioManager.RINGER_MODE_NORMAL
            );

            if (!setRingerMode(context, previousMode)) return;
        }

        prefs.edit()
                .putBoolean(KEY_ACTIVE, false)
                .apply();
    }

    private static boolean setRingerMode(Context context, int mode) {
        AudioManager audioManager =
                (AudioManager) context.getSystemService(
                        Context.AUDIO_SERVICE);

        if (audioManager == null) return false;

        try {
            android.app.NotificationManager notificationManager =
                    (android.app.NotificationManager)
                            context.getSystemService(
                                    Context.NOTIFICATION_SERVICE);

            if (notificationManager != null
                    && !notificationManager.isNotificationPolicyAccessGranted()) {
                return false;
            }

            audioManager.setRingerMode(mode);
            return true;

        } catch (SecurityException ignored) {
            return false;
        }
    }

    public static void setSchedule(
            Context context,
            boolean enabled,
            int startMinute,
            int endMinute) {

        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ENABLED, enabled)
                .putInt(KEY_START, startMinute)
                .putInt(KEY_END, endMinute)
                .apply();

        configure(context);
    }
}
