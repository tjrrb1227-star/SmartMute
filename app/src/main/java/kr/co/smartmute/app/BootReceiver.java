package kr.co.smartmute.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            // 저장된 설정으로 알람을 다시 등록하고 현재 상태를 적용한다.
            MuteService.start(context);
            ScheduleUtils.configure(context);
        }
    }
}
