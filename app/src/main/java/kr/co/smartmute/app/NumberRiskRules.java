package kr.co.smartmute.app;

import android.telephony.PhoneNumberUtils;

public final class NumberRiskRules {

    public static final String PREFS = "smart_mute_settings";
    public static final String KEY_BLOCKED = "blocked_numbers";
    public static final String KEY_TRUSTED = "trusted_numbers";
    public static final String KEY_HIDDEN = "silence_hidden";
    public static final String KEY_OVERSEAS = "silence_overseas";
    public static final String KEY_INTERNET = "silence_070";

    private NumberRiskRules() {
    }

    // +82 10-1234-5678 과 010-1234-5678 을 같은 번호로 처리
    public static String normalize(String number) {
        if (number == null) return "";

        String result = PhoneNumberUtils.normalizeNumber(number);

        if (result.startsWith("+82")) {
            String local = result.substring(3);
            result = local.startsWith("0") ? local : "0" + local;
        }

        return result;
    }

    public static boolean isHidden(String normalized) {
        return normalized.isEmpty();
    }

    public static boolean isOverseas(String normalized) {
        return normalized.startsWith("+") || normalized.startsWith("00");
    }

    public static boolean isInternetPhone(String normalized) {
        return normalized.startsWith("070");
    }
}
