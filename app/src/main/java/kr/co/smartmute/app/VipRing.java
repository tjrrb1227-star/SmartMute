package kr.co.smartmute.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;

/** 지정 연락처 전화가 오는 동안만 벨소리 모드로 바꿨다가 되돌린다. */
public final class VipRing {

    public static final String KEY_VIP = "vip_numbers";
    private static final String KEY_MODE = "vip_saved_mode";
    private static final String KEY_VOLUME = "vip_saved_volume";

    private static final Handler HANDLER = new Handler(Looper.getMainLooper());

    private VipRing() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(
                NumberRiskRules.PREFS, Context.MODE_PRIVATE);
    }

    public static void start(Context context) {
        Context app = context.getApplicationContext();
        AudioManager audio = app.getSystemService(AudioManager.class);
        int mode = audio.getRingerMode();

        if (mode == AudioManager.RINGER_MODE_NORMAL) return;

        try {
            int volume = audio.getStreamVolume(AudioManager.STREAM_RING);
            audio.setRingerMode(AudioManager.RINGER_MODE_NORMAL);
            audio.setStreamVolume(AudioManager.STREAM_RING,
                    audio.getStreamMaxVolume(AudioManager.STREAM_RING), 0);

            prefs(app).edit()
                    .putInt(KEY_MODE, mode)
                    .putInt(KEY_VOLUME, volume)
                    .commit();
        } catch (SecurityException e) {
            return;
        }

        // 통화 상태 알림을 놓쳐도 90초 뒤에는 되돌린다.
        HANDLER.removeCallbacksAndMessages(null);
        HANDLER.postDelayed(() -> restore(app), 90_000);
    }

    public static void restore(Context context) {
        SharedPreferences prefs = prefs(context);
        if (!prefs.contains(KEY_MODE)) return;

        AudioManager audio = context.getSystemService(AudioManager.class);
        try {
            audio.setStreamVolume(AudioManager.STREAM_RING,
                    prefs.getInt(KEY_VOLUME, 0), 0);
            audio.setRingerMode(prefs.getInt(
                    KEY_MODE, AudioManager.RINGER_MODE_VIBRATE));
        } catch (SecurityException ignored) {
            return;
        }

        prefs.edit().remove(KEY_MODE).remove(KEY_VOLUME).apply();
        HANDLER.removeCallbacksAndMessages(null);
    }
}
