package kr.co.smartmute.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class ScheduleReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        // 현재 시각에 맞게 무음/복원하고 다음 알람을 다시 예약한다.
        ScheduleUtils.configure(context);
    }
}
