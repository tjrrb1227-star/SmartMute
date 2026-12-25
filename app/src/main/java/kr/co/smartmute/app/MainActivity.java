package kr.co.smartmute.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.app.role.RoleManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.ContactsContract;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {

    private SharedPreferences prefs;
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(NumberRiskRules.PREFS, MODE_PRIVATE);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(root);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        MuteService.start(this);
        ScheduleUtils.configure(this);
        render();
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        MuteService.start(this);
        render();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != 2 || resultCode != RESULT_OK || data == null) return;

        Uri uri = data.getData();
        String[] columns = {
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
        };

        try (Cursor c = getContentResolver().query(uri, columns, null, null, null)) {
            if (c == null || !c.moveToFirst()) return;

            String number = NumberRiskRules.normalize(c.getString(0));
            if (number.isEmpty()) return;

            Set<String> set = numbers(VipRing.KEY_VIP);
            set.add(number);
            prefs.edit()
                    .putStringSet(VipRing.KEY_VIP, set)
                    .putString("name_" + number, c.getString(1))
                    .apply();
        }
    }

    private boolean granted(String permission) {
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private void render() {
        root.removeAllViews();

        NotificationManager nm = getSystemService(NotificationManager.class);
        RoleManager roles = getSystemService(RoleManager.class);
        boolean dnd = nm.isNotificationPolicyAccessGranted();
        boolean screening = roles.isRoleHeld(RoleManager.ROLE_CALL_SCREENING);

        title("1. 권한 설정");
        button("무음 제어 권한: " + (dnd ? "허용됨" : "눌러서 허용"), v ->
                startActivity(new Intent(
                        Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)));
        button("전화 차단 권한: " + (screening ? "허용됨" : "눌러서 허용"), v -> {
            if (!screening) {
                startActivityForResult(roles.createRequestRoleIntent(
                        RoleManager.ROLE_CALL_SCREENING), 1);
            }
        });

        boolean basic = granted(Manifest.permission.READ_CONTACTS)
                && granted(Manifest.permission.READ_PHONE_STATE);
        button("연락처·전화 상태 권한: " + (basic ? "허용됨" : "눌러서 허용"), v -> {
            List<String> wanted = new ArrayList<>();
            wanted.add(Manifest.permission.READ_CONTACTS);
            wanted.add(Manifest.permission.READ_PHONE_STATE);
            if (Build.VERSION.SDK_INT >= 33) {
                wanted.add(Manifest.permission.POST_NOTIFICATIONS);
            }
            requestPermissions(wanted.toArray(new String[0]), 3);
        });

        title("★ 무음이어도 벨소리 울릴 연락처");
        button("연락처에서 추가", v -> startActivityForResult(new Intent(
                Intent.ACTION_PICK,
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI), 2));
        numberList(VipRing.KEY_VIP, "★");

        title("2. 자동 무음 시간");
        boolean enabled = prefs.getBoolean("schedule_enabled", false);
        int start = prefs.getInt("schedule_start", 22 * 60);
        int end = prefs.getInt("schedule_end", 7 * 60);

        toggle("자동 무음 사용", enabled, on -> save(on, start, end));
        button("시작 시각: " + time(start), v ->
                pickTime(start, minute -> save(enabled, minute, end)));
        button("종료 시각: " + time(end), v ->
                pickTime(end, minute -> save(enabled, start, minute)));

        title("3. 의심 전화는 벨소리 끄기");
        ruleToggle("번호 표시 없는 전화", NumberRiskRules.KEY_HIDDEN);
        ruleToggle("해외 전화", NumberRiskRules.KEY_OVERSEAS);
        ruleToggle("070 전화", NumberRiskRules.KEY_INTERNET);

        title("4. 번호 관리");
        button("차단 번호 추가", v -> addNumber(NumberRiskRules.KEY_BLOCKED));
        numberList(NumberRiskRules.KEY_BLOCKED, "차단");
        button("신뢰 번호 추가", v -> addNumber(NumberRiskRules.KEY_TRUSTED));
        numberList(NumberRiskRules.KEY_TRUSTED, "신뢰");
    }

    private void save(boolean enabled, int start, int end) {
        ScheduleUtils.setSchedule(this, enabled, start, end);
        root.post(this::render);
    }

    private void addNumber(String key) {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_PHONE);

        new AlertDialog.Builder(this)
                .setTitle("전화번호 입력")
                .setView(input)
                .setPositiveButton("저장", (d, w) -> {
                    String number = NumberRiskRules.normalize(
                            input.getText().toString());
                    if (number.isEmpty()) {
                        Toast.makeText(this, "번호를 입력하세요",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Set<String> set = numbers(key);
                    set.add(number);
                    prefs.edit().putStringSet(key, set).apply();
                    render();
                })
                .setNegativeButton("취소", null)
                .show();
    }

    private void numberList(String key, String label) {
        List<String> sorted = new ArrayList<>(numbers(key));
        Collections.sort(sorted);

        for (String number : sorted) {
            button(label + "  " + prefs.getString("name_" + number, "")
                    + "  " + number + "  (삭제)", v -> {
                Set<String> set = numbers(key);
                set.remove(number);
                prefs.edit().putStringSet(key, set).apply();
                render();
            });
        }
    }

    private Set<String> numbers(String key) {
        return new HashSet<>(prefs.getStringSet(key, new HashSet<>()));
    }

    private void title(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(20);
        view.setPadding(0, 40, 0, 16);
        root.addView(view);
    }

    private void button(String text, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(text);
        button.setOnClickListener(listener);
        root.addView(button);
    }

    private interface OnToggle {
        void changed(boolean on);
    }

    private void toggle(String text, boolean checked, OnToggle listener) {
        Switch view = new Switch(this);
        view.setText(text);
        view.setTextSize(16);
        view.setPadding(0, 16, 0, 16);
        view.setChecked(checked);
        view.setOnCheckedChangeListener((b, on) -> listener.changed(on));
        root.addView(view);
    }

    private void ruleToggle(String text, String key) {
        toggle(text, prefs.getBoolean(key, false),
                on -> prefs.edit().putBoolean(key, on).apply());
    }

    private interface OnTime {
        void picked(int minute);
    }

    private void pickTime(int current, OnTime listener) {
        new TimePickerDialog(this,
                (view, hour, minute) -> listener.picked(hour * 60 + minute),
                current / 60, current % 60, true).show();
    }

    private String time(int minute) {
        return String.format(Locale.KOREA, "%02d:%02d", minute / 60, minute % 60);
    }
}
