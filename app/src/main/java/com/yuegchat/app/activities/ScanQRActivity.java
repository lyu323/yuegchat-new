package com.yuegchat.app.activities;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.yuegchat.app.database.DatabaseHelper;
import com.yuegchat.app.utils.SessionManager;
import com.yuegchat.app.ui.UiKit;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class ScanQRActivity extends AppCompatActivity {
    private static final int SCAN_REQUEST = 49374;
    private LinearLayout mainLayout;
    private EditText manualInput;

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, androidx.core.app.ComponentActivity, android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        ScrollView scrollView = new ScrollView(this);
        LinearLayout linearLayout = new LinearLayout(this);
        this.mainLayout = linearLayout;
        linearLayout.setOrientation(1);
        this.mainLayout.setBackgroundColor(UiKit.C_0A0E17);
        this.mainLayout.setPadding(dp(30), dp(60), dp(30), dp(30));
        this.mainLayout.setGravity(1);
        scrollView.addView(this.mainLayout);
        setContentView(scrollView);
        addTitle("📷 扫描二维码");
        addSpace(16);
        LinearLayout linearLayout2 = new LinearLayout(this);
        int dp = dp(220);
        linearLayout2.setLayoutParams(new LinearLayout.LayoutParams(dp, dp));
        linearLayout2.setGravity(17);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setStroke(dp(3), UiKit.C_00E5FF);
        gradientDrawable.setColor(0);
        gradientDrawable.setCornerRadius(dp(20));
        linearLayout2.setBackground(gradientDrawable);
        TextView textView = new TextView(this);
        textView.setText("📷");
        textView.setTextSize(60.0f);
        textView.setGravity(17);
        linearLayout2.addView(textView);
        this.mainLayout.addView(linearLayout2);
        addSpace(20);
        Button makeGradientBtn = makeGradientBtn("启动扫码");
        makeGradientBtn.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.ScanQRActivity$$ExternalSyntheticLambda2
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                ScanQRActivity.this.m113lambda$onCreate$0$comyuegchatappactivitiesScanQRActivity(view);
            }
        });
        this.mainLayout.addView(makeGradientBtn);
        addDivider();
        addSpace(12);
        TextView textView2 = new TextView(this);
        textView2.setText("✍️ 手动输入扫描结果");
        textView2.setTextColor(UiKit.C_B3FFFFFF);
        textView2.setTextSize(14.0f);
        textView2.setTypeface(null, 1);
        this.mainLayout.addView(textView2);
        addSpace(8);
        EditText editText = new EditText(this);
        this.manualInput = editText;
        editText.setHint("粘贴扫描结果或输入账号");
        this.manualInput.setHintTextColor(UiKit.C_44FFFFFF);
        this.manualInput.setTextColor(-1);
        this.manualInput.setBackground(roundBg());
        this.manualInput.setPadding(dp(20), dp(20), dp(20), dp(20));
        this.manualInput.setMinLines(2);
        this.manualInput.setTextSize(14.0f);
        this.manualInput.setGravity(48);
        this.mainLayout.addView(this.manualInput);
        addSpace(12);
        Button makeGradientBtn2 = makeGradientBtn("处理结果");
        makeGradientBtn2.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.ScanQRActivity$$ExternalSyntheticLambda3
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                ScanQRActivity.this.m114lambda$onCreate$1$comyuegchatappactivitiesScanQRActivity(view);
            }
        });
        this.mainLayout.addView(makeGradientBtn2);
        addSpace(8);
        TextView textView3 = new TextView(this);
        textView3.setText("支持格式：\n• YUEGCHAT_ADD:teg00000001 → 添加好友\n• YUEGCHAT:teg00000001:xxxx → 扫码登录\n• 或直接输入账号ID添加");
        textView3.setTextColor(UiKit.C_44FFFFFF);
        textView3.setTextSize(11.0f);
        textView3.setPadding(0, dp(8), 0, 0);
        this.mainLayout.addView(textView3);
        Button button = new Button(this);
        button.setText("返回");
        button.setTextColor(UiKit.C_00E5FF);
        button.setBackgroundColor(0);
        button.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.ScanQRActivity$$ExternalSyntheticLambda4
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                ScanQRActivity.this.m115lambda$onCreate$2$comyuegchatappactivitiesScanQRActivity(view);
            }
        });
        this.mainLayout.addView(button, mt(dp(16)));
    }

    /* renamed from: lambda$onCreate$0$com-yuegchat-app-activities-ScanQRActivity, reason: not valid java name */
    public /* synthetic */ void m113lambda$onCreate$0$comyuegchatappactivitiesScanQRActivity(View view) {
        launchScanner();
    }

    /* renamed from: lambda$onCreate$1$com-yuegchat-app-activities-ScanQRActivity, reason: not valid java name */
    public /* synthetic */ void m114lambda$onCreate$1$comyuegchatappactivitiesScanQRActivity(View view) {
        processResult(this.manualInput.getText().toString().trim());
    }

    /* renamed from: lambda$onCreate$2$com-yuegchat-app-activities-ScanQRActivity, reason: not valid java name */
    public /* synthetic */ void m115lambda$onCreate$2$comyuegchatappactivitiesScanQRActivity(View view) {
        finish();
    }

    private void launchScanner() {
        try {
            try {
                Intent intent = new Intent("com.google.zxing.client.android.SCAN");
                intent.putExtra("SCAN_MODE", "QR_CODE_MODE");
                intent.setPackage("com.google.zxing.client.android");
                startActivityForResult(intent, SCAN_REQUEST);
            } catch (ActivityNotFoundException unused) {
                Intent intent2 = new Intent("com.google.zxing.client.android.SCAN");
                intent2.putExtra("SCAN_MODE", "QR_CODE_MODE");
                startActivityForResult(Intent.createChooser(intent2, "选择扫码应用"), SCAN_REQUEST);
            }
        } catch (ActivityNotFoundException unused2) {
            new AlertDialog.Builder(this).setTitle("未找到扫码应用").setMessage("建议安装「ZXing Barcode Scanner」或使用下方手动输入功能。\n\n是否前往应用商店？").setPositiveButton("前往安装", new DialogInterface.OnClickListener() { // from class: com.yuegchat.app.activities.ScanQRActivity$$ExternalSyntheticLambda0
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i) {
                    ScanQRActivity.this.m112x908ca07d(dialogInterface, i);
                }
            }).setNegativeButton("手动输入", (DialogInterface.OnClickListener) null).show();
        }
    }

    /* renamed from: lambda$launchScanner$3$com-yuegchat-app-activities-ScanQRActivity, reason: not valid java name */
    public /* synthetic */ void m112x908ca07d(DialogInterface dialogInterface, int i) {
        try {
            startActivity(new Intent("android.intent.action.VIEW", Uri.parse("market://details?id=com.google.zxing.client.android")));
        } catch (Exception unused) {
            Toast.makeText(this, "请手动搜索安装 ZXing Barcode Scanner", 1).show();
        }
    }

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, android.app.Activity
    protected void onActivityResult(int i, int i2, Intent intent) {
        String stringExtra;
        super.onActivityResult(i, i2, intent);
        if (i != SCAN_REQUEST || i2 != -1 || intent == null || (stringExtra = intent.getStringExtra("SCAN_RESULT")) == null) {
            return;
        }
        this.manualInput.setText(stringExtra);
        processResult(stringExtra);
    }

    private void processResult(String raw) {
        if (TextUtils.isEmpty(raw)) {
            Toast.makeText(this, "请输入或扫描内容", 0).show();
            return;
        }
        final String str = raw.trim();
        String account = null;
        if (str.startsWith("YUEGCHAT_ADD:")) {
            account = str.substring(13).trim();
        } else if (str.toLowerCase().startsWith("yuegchat://add")) {
            int i = str.indexOf("account=");
            if (i >= 0) {
                account = str.substring(i + 8);
                int amp = account.indexOf('&');
                if (amp > 0) account = account.substring(0, amp);
            }
        } else if (str.startsWith("YUEGCHAT:")) {
            String[] parts = str.split(":");
            if (parts.length >= 2) {
                Toast.makeText(this, "扫码登录账号：" + parts[1] + "\n本地版登录后端已关闭，可直接添加为好友", 1).show();
                account = parts[1];
            }
        } else if (str.toLowerCase().startsWith("teg")) {
            account = str;
        }
        if (account == null) {
            new AlertDialog.Builder(this).setTitle("无法识别的二维码")
                    .setMessage("内容：\n" + str + "\n\n仅支持 YUEGCHAT_ADD:账号、yuegchat://add?account=… 或 teg 开头的账号格式。")
                    .setPositiveButton("确定", null).show();
            return;
        }
        if (!account.matches("(?i)teg[0-9]{8,}")) {
            Toast.makeText(this, "账号格式不正确：" + account, 1).show();
            return;
        }
        addFriend(account);
    }

    private void addFriend(final String str) {
        if (TextUtils.isEmpty(str)) {
            Toast.makeText(this, "无效的账号", 0).show();
            return;
        }
        final String accountId = SessionManager.getInstance(this).getAccountId();
        if (str.equals(accountId)) {
            Toast.makeText(this, "不能添加自己", 0).show();
            return;
        }
        final DatabaseHelper databaseHelper = DatabaseHelper.getInstance(this);
        if (!databaseHelper.accountExists(str)) {
            Toast.makeText(this, "账号 " + str + " 不存在", 0).show();
            return;
        }
        Cursor userByAccount = databaseHelper.getUserByAccount(str);
        final String string = userByAccount.moveToFirst() ? userByAccount.getString(userByAccount.getColumnIndex(DatabaseHelper.COL_USERNAME)) : str;
        userByAccount.close();
        new AlertDialog.Builder(this).setTitle("添加好友").setMessage("确定添加 " + string + " (" + str + ") 为好友吗？").setPositiveButton("确认", new DialogInterface.OnClickListener() { // from class: com.yuegchat.app.activities.ScanQRActivity$$ExternalSyntheticLambda1
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i) {
                ScanQRActivity.this.m111lambda$addFriend$4$comyuegchatappactivitiesScanQRActivity(databaseHelper, accountId, str, string, dialogInterface, i);
            }
        }).setNegativeButton("取消", (DialogInterface.OnClickListener) null).show();
    }

    /* renamed from: lambda$addFriend$4$com-yuegchat-app-activities-ScanQRActivity, reason: not valid java name */
    public /* synthetic */ void m111lambda$addFriend$4$comyuegchatappactivitiesScanQRActivity(DatabaseHelper databaseHelper, String str, String str2, String str3, DialogInterface dialogInterface, int i) {
        if (databaseHelper.addFriendRequest(str, str2, str3)) {
            Toast.makeText(this, "添加成功！", 0).show();
            finish();
        } else {
            Toast.makeText(this, "添加失败，可能已经是好友", 0).show();
        }
    }

    private void addTitle(String str) {
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextSize(24.0f);
        textView.setTextColor(UiKit.C_00E5FF);
        textView.setTypeface(null, 1);
        textView.setGravity(17);
        this.mainLayout.addView(textView);
    }

    private void addSpace(int i) {
        View view = new View(this);
        view.setLayoutParams(new LinearLayout.LayoutParams(1, i));
        this.mainLayout.addView(view);
    }

    private void addDivider() {
        View view = new View(this);
        view.setBackgroundColor(UiKit.C_22FFFFFF);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, 1);
        layoutParams.setMargins(0, dp(20), 0, dp(4));
        view.setLayoutParams(layoutParams);
        this.mainLayout.addView(view);
    }

    private Button makeGradientBtn(String str) {
        Button button = new Button(this);
        button.setText(str);
        button.setTextColor(UiKit.C_0A0E17);
        button.setTextSize(15.0f);
        button.setTypeface(null, 1);
        button.setBackground(grad());
        button.setPadding(0, dp(24), 0, dp(24));
        return button;
    }

    private Drawable roundBg() {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(UiKit.C_1E2838);
        gradientDrawable.setCornerRadius(dp(16));
        gradientDrawable.setStroke(1, UiKit.C_3300E5FF);
        return gradientDrawable;
    }

    private Drawable grad() {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColors(new int[]{UiKit.C_00E5FF, UiKit.C_7C4DFF});
        gradientDrawable.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        gradientDrawable.setCornerRadius(dp(28));
        return gradientDrawable;
    }

    private LinearLayout.LayoutParams mt(int i) {
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.topMargin = i;
        return layoutParams;
    }

    private int dp(int i) {
        return (int) (i * getResources().getDisplayMetrics().density);
    }
}
