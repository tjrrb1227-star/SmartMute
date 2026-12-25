package kr.co.smartmute.app;

import android.content.SharedPreferences;
import android.net.Uri;
import android.telecom.Call;
import android.telecom.CallScreeningService;

import java.util.HashSet;

public class SmartCallScreeningService extends CallScreeningService {

    @Override
    public void onScreenCall(Call.Details details) {
        CallResponse.Builder response = new CallResponse.Builder();

        if (details.getCallDirection() == Call.Details.DIRECTION_INCOMING) {
            screen(details, response);
        }

        respondToCall(details, response.build());
    }

    private void screen(Call.Details details, CallResponse.Builder response) {
        SharedPreferences prefs =
                getSharedPreferences(NumberRiskRules.PREFS, MODE_PRIVATE);

        Uri handle = details.getHandle();
        String number = NumberRiskRules.normalize(
                handle == null ? "" : handle.getSchemeSpecificPart());

        // 벨소리 연락처는 무음/진동이어도 울리게 하고 통과
        if (prefs.getStringSet(VipRing.KEY_VIP,
                new HashSet<>()).contains(number)) {
            VipRing.start(this);
            return;
        }

        // 신뢰 번호는 항상 통과
        if (prefs.getStringSet(NumberRiskRules.KEY_TRUSTED,
                new HashSet<>()).contains(number)) {
            return;
        }

        // 차단 번호는 거절
        if (prefs.getStringSet(NumberRiskRules.KEY_BLOCKED,
                new HashSet<>()).contains(number)) {
            response.setDisallowCall(true);
            response.setRejectCall(true);
            return;
        }

        // 위험 유형은 끊지 않고 벨소리만 끔
        boolean risky =
                (prefs.getBoolean(NumberRiskRules.KEY_HIDDEN, false)
                        && NumberRiskRules.isHidden(number))
                || (prefs.getBoolean(NumberRiskRules.KEY_OVERSEAS, false)
                        && NumberRiskRules.isOverseas(number))
                || (prefs.getBoolean(NumberRiskRules.KEY_INTERNET, false)
                        && NumberRiskRules.isInternetPhone(number));

        if (risky) {
            response.setSilenceCall(true);
        }
    }
}
