package com.yuegchat.app.activities;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.vectordrawable.graphics.drawable.PathInterpolatorCompat;
import com.yuegchat.app.activities.ShizukuTerminalActivity;
import com.yuegchat.app.utils.ShizukuApiHelper;
import com.yuegchat.app.utils.ShizukuManager;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;
import com.yuegchat.app.ui.UiKit;
import com.yuegchat.app.core.BaseActivity;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class ShizukuTerminalActivity extends BaseActivity {
    private static final String SERVER_URL = "http://127.0.0.1";
    /** 远程后端已关闭：不再发起任何同步请求与轮询（数据不出本机） */
    private static final boolean REMOTE_DISABLED = SERVER_URL.startsWith("http://127.0.0.1");
    private EditText input;
    private ScrollView outScroll;
    private TextView output;
    private boolean deployed = false;
    private Handler pollHandler = new Handler();

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, androidx.core.app.ComponentActivity, android.app.Activity
    protected void onCreate(Bundle bundle) {
        float f;
        super.onCreate(bundle);
        getWindow().setSoftInputMode(16);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setBackgroundColor(UiKit.C_0A0E17);
        setContentView(linearLayout);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        int i = 6;
        linearLayout2.setPadding(dp(12), dp(36), dp(12), dp(6));
        linearLayout2.setBackgroundColor(UiKit.C_141A26);
        linearLayout2.setGravity(16);
        TextView textView = new TextView(this);
        textView.setText("←");
        textView.setTextColor(UiKit.C_00E5FF);
        textView.setTextSize(18.0f);
        textView.setPadding(0, 0, dp(8), 0);
        textView.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda0
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                ShizukuTerminalActivity.this.m123x6c2cd7bb(view);
            }
        });
        linearLayout2.addView(textView);
        TextView textView2 = new TextView(this);
        textView2.setText("🖥 Shizuku 终端");
        textView2.setTextColor(-1);
        textView2.setTextSize(15.0f);
        textView2.setTypeface(null, 1);
        linearLayout2.addView(textView2, new LinearLayout.LayoutParams(0, -2, 1.0f));
        linearLayout.addView(linearLayout2);
        LinearLayout linearLayout3 = new LinearLayout(this);
        linearLayout3.setOrientation(0);
        linearLayout3.setBackgroundColor(UiKit.C_141A26);
        linearLayout3.setPadding(dp(8), dp(4), dp(8), dp(4));
        String[] strArr = {"部署", "SDK授权", "API授权", "打开Shizuku", "修复权限", "诊断"};
        int i2 = 0;
        while (true) {
            f = 9.0f;
            if (i2 >= i) {
                break;
            }
            final String str = strArr[i2];
            TextView textView3 = new TextView(this);
            textView3.setText(str);
            textView3.setTextSize(9.0f);
            textView3.setTextColor(UiKit.C_00E5FF);
            textView3.setPadding(dp(4), dp(4), dp(4), dp(4));
            textView3.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda15
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    ShizukuTerminalActivity.this.m127x13dcec3e(str, view);
                }
            });
            linearLayout3.addView(textView3);
            i2++;
            i = 6;
        }
        linearLayout.addView(linearLayout3);
        LinearLayout linearLayout4 = new LinearLayout(this);
        linearLayout4.setOrientation(0);
        linearLayout4.setBackgroundColor(UiKit.C_111520);
        linearLayout4.setPadding(dp(6), dp(4), dp(6), dp(4));
        String[] strArr2 = {"ls", "df -h", "free -m", "netstat", "ps", "ip addr", "getprop", "dumpsys battery"};
        int i3 = 0;
        while (i3 < 8) {
            final String str2 = strArr2[i3];
            TextView textView4 = new TextView(this);
            textView4.setText(str2);
            textView4.setTextSize(f);
            textView4.setTextColor(UiKit.C_868FB8);
            textView4.setPadding(dp(5), dp(3), dp(5), dp(3));
            textView4.setBackgroundColor(UiKit.C_1E2838);
            textView4.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda16
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    ShizukuTerminalActivity.this.m128xa1179dbf(str2, view);
                }
            });
            linearLayout4.addView(textView4);
            i3++;
            f = 9.0f;
        }
        linearLayout.addView(linearLayout4);
        this.outScroll = new ScrollView(this);
        TextView textView5 = new TextView(this);
        this.output = textView5;
        textView5.setTextColor(UiKit.C_00E5FF);
        this.output.setTextSize(11.0f);
        this.output.setTypeface(Typeface.MONOSPACE);
        this.output.setPadding(dp(10), dp(6), dp(10), dp(6));
        this.outScroll.addView(this.output);
        linearLayout.addView(this.outScroll, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        LinearLayout linearLayout5 = new LinearLayout(this);
        linearLayout5.setOrientation(0);
        linearLayout5.setBackgroundColor(UiKit.C_141A26);
        linearLayout5.setPadding(dp(6), dp(6), dp(6), dp(16));
        linearLayout5.setGravity(16);
        EditText editText = new EditText(this);
        this.input = editText;
        editText.setHint("输入命令...");
        this.input.setHintTextColor(UiKit.C_44FFFFFF);
        this.input.setTextColor(-1);
        this.input.setBackgroundColor(UiKit.C_1E2838);
        this.input.setPadding(dp(10), dp(10), dp(10), dp(10));
        this.input.setSingleLine(true);
        this.input.setTextSize(13.0f);
        this.input.setTypeface(Typeface.MONOSPACE);
        this.input.setImeOptions(4);
        this.input.setOnEditorActionListener(new TextView.OnEditorActionListener() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda18
            @Override // android.widget.TextView.OnEditorActionListener
            public final boolean onEditorAction(TextView textView6, int i4, KeyEvent keyEvent) {
                return ShizukuTerminalActivity.this.m129x2e524f40(textView6, i4, keyEvent);
            }
        });
        linearLayout5.addView(this.input, new LinearLayout.LayoutParams(0, -2, 1.0f));
        LinearLayout linearLayout6 = new LinearLayout(this);
        linearLayout6.setOrientation(0);
        linearLayout6.setBackgroundColor(UiKit.C_141A26);
        linearLayout6.setPadding(dp(6), dp(2), dp(6), dp(2));
        String[] strArr3 = {"清空", "复制", "保存"};
        for (int i4 = 0; i4 < 3; i4++) {
            final String str3 = strArr3[i4];
            TextView textView6 = new TextView(this);
            textView6.setText(str3);
            textView6.setTextSize(10.0f);
            textView6.setTextColor(UiKit.C_868FB8);
            textView6.setPadding(dp(8), dp(3), dp(8), dp(3));
            textView6.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda17
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    ShizukuTerminalActivity.this.m130xbb8d00c1(str3, view);
                }
            });
            linearLayout6.addView(textView6);
        }
        linearLayout5.addView(linearLayout6);
        TextView textView7 = new TextView(this);
        textView7.setText("执行");
        textView7.setTextColor(UiKit.C_0A0E17);
        textView7.setTextSize(12.0f);
        textView7.setBackgroundColor(UiKit.C_00E5FF);
        textView7.setPadding(dp(10), dp(8), dp(10), dp(8));
        textView7.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda11
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                ShizukuTerminalActivity.this.m131x48c7b242(view);
            }
        });
        linearLayout5.addView(textView7);
        linearLayout.addView(linearLayout5);
        this.output.setText("正在初始化...\n");
        new Thread(new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda5
            @Override // java.lang.Runnable
            public final void run() {
                ShizukuTerminalActivity.this.m133x633d1544();
            }
        }).start();
        this.input.postDelayed(new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda3
            @Override // java.lang.Runnable
            public final void run() {
                ShizukuTerminalActivity.this.m125xcdc63602();
            }
        }, 500L);
        startPolling();
        // 「新建终端会话」：清掉初始化诊断文本，给一个干净的会话开头
        if (getIntent().getBooleanExtra("new_session", false)) {
            this.input.postDelayed(new Runnable() {
                @Override public void run() {
                    if (isFinishing() || output == null) return;
                    output.setText("▸ 新终端会话已建立（只读命令白名单已启用）\n"
                            + "  当前通道：" + (com.yuegchat.app.wireless.ShellHub.hasRoot(
                                    ShizukuTerminalActivity.this) ? "已有 root" : "Shizuku / 内置无线调试") + "\n\n");
                    if (input != null) input.requestFocus();
                }
            }, 700L);
        }
    }

    /* renamed from: lambda$onCreate$0$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m123x6c2cd7bb(View view) {
        finish();
    }

    /* renamed from: lambda$onCreate$3$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m127x13dcec3e(String str, View view) {
        if (str.equals("部署")) {
            doDeploy();
            return;
        }
        if (str.equals("SDK授权")) {
            this.output.append("正在通过Shizuku SDK请求授权...\n");
            ShizukuApiHelper.requestPermission(this);
            return;
        }
        if (str.equals("API授权")) {
            this.output.append("正在通过API请求Shizuku授权...\n");
            ShizukuManager.triggerAuthorization(this, new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda4
                @Override // java.lang.Runnable
                public final void run() {
                    ShizukuTerminalActivity.this.m126x86a23abd();
                }
            });
            return;
        }
        if (str.equals("打开Shizuku")) {
            try {
                Intent launchIntentForPackage = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
                if (launchIntentForPackage != null) {
                    startActivity(launchIntentForPackage);
                } else {
                    Toast.makeText(this, "未安装Shizuku App", 0).show();
                }
                return;
            } catch (Exception unused) {
                Toast.makeText(this, "无法打开Shizuku", 0).show();
                return;
            }
        }
        if (str.equals("修复权限")) {
            this.output.append(ShizukuManager.fixRishPermission(this) ? "✅ 权限修复成功\n" : "❌ 权限修复失败，请点击部署\n");
        } else if (str.equals("诊断")) {
            this.output.setText(ShizukuApiHelper.getStatus(this));
        }
    }

    /* renamed from: lambda$onCreate$2$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m126x86a23abd() {
        runOnUiThread(new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda2
            @Override // java.lang.Runnable
            public final void run() {
                ShizukuTerminalActivity.this.m124xf967893c();
            }
        });
    }

    /* renamed from: lambda$onCreate$1$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m124xf967893c() {
        this.output.append(ShizukuManager.checkShizukuAvailable(this) ? "✅ API授权成功\n" : "❌ 请在弹出的窗口中允许授权\n");
        this.outScroll.fullScroll(130);
    }

    /* renamed from: lambda$onCreate$4$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m128xa1179dbf(String str, View view) {
        this.input.setText(str);
        runCmd();
    }

    /* renamed from: lambda$onCreate$5$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ boolean m129x2e524f40(TextView textView, int i, KeyEvent keyEvent) {
        if (i != 4) {
            return false;
        }
        runCmd();
        return true;
    }

    /* renamed from: lambda$onCreate$6$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m130xbb8d00c1(String str, View view) {
        if (str.equals("清空")) {
            this.output.setText("");
            return;
        }
        if (str.equals("复制")) {
            ((ClipboardManager) getSystemService("clipboard")).setPrimaryClip(ClipData.newPlainText("terminal", this.output.getText().toString()));
            Toast.makeText(this, "已复制", 0).show();
            return;
        }
        if (str.equals("保存")) {
            try {
                File file = new File(getExternalFilesDir(null), "terminal_log_" + System.currentTimeMillis() + ".txt");
                FileWriter fileWriter = new FileWriter(file);
                fileWriter.write(this.output.getText().toString());
                fileWriter.close();
                Toast.makeText(this, "已保存: " + file.getAbsolutePath(), 1).show();
            } catch (Exception unused) {
                Toast.makeText(this, "保存失败", 0).show();
            }
        }
    }

    /* renamed from: lambda$onCreate$7$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m131x48c7b242(View view) {
        runCmd();
    }

    /* renamed from: lambda$onCreate$9$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m133x633d1544() {
        this.deployed = ShizukuManager.deploy(this);
        final String diagnose = ShizukuManager.diagnose(this);
        runOnUiThread(new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda9
            @Override // java.lang.Runnable
            public final void run() {
                ShizukuTerminalActivity.this.m132xd60263c3(diagnose);
            }
        });
    }

    /* renamed from: lambda$onCreate$8$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m132xd60263c3(String str) {
        this.output.setText(str);
    }

    /* renamed from: lambda$onCreate$10$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m125xcdc63602() {
        this.input.requestFocus();
        InputMethodManager inputMethodManager = (InputMethodManager) getSystemService("input_method");
        if (inputMethodManager != null) {
            inputMethodManager.showSoftInput(this.input, 1);
        }
    }

    private void doDeploy() {
        this.output.append("正在部署...\n");
        new Thread(new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda1
            @Override // java.lang.Runnable
            public final void run() {
                ShizukuTerminalActivity.this.m122x93edbd8d();
            }
        }).start();
    }

    /* renamed from: lambda$doDeploy$12$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m122x93edbd8d() {
        this.deployed = ShizukuManager.deploy(this);
        runOnUiThread(new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda22
            @Override // java.lang.Runnable
            public final void run() {
                ShizukuTerminalActivity.this.m121x6b30c0c();
            }
        });
    }

    /* renamed from: lambda$doDeploy$11$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m121x6b30c0c() {
        this.output.append(this.deployed ? "✅ 部署成功\n" : "❌ 部署失败\n");
        this.output.append(ShizukuManager.diagnose(this) + "\n");
        this.outScroll.fullScroll(130);
    }

    private void doChmod() {
        final String rishPath = ShizukuManager.getRishPath(this);
        this.output.append("chmod 755 " + rishPath + "\n");
        new Thread(new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda8
            @Override // java.lang.Runnable
            public final void run() {
                ShizukuTerminalActivity.this.m120x1a16f60a(rishPath);
            }
        }).start();
    }

    /* renamed from: lambda$doChmod$15$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m120x1a16f60a(String str) {
        try {
            Runtime.getRuntime().exec(new String[]{"chmod", "755", str}).waitFor();
            runOnUiThread(new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda21
                @Override // java.lang.Runnable
                public final void run() {
                    ShizukuTerminalActivity.this.m118xffa19308();
                }
            });
        } catch (Exception e) {
            runOnUiThread(new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda7
                @Override // java.lang.Runnable
                public final void run() {
                    ShizukuTerminalActivity.this.m119x8cdc4489(e);
                }
            });
        }
    }

    /* renamed from: lambda$doChmod$13$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m118xffa19308() {
        this.output.append("✅ chmod完成\n");
    }

    /* renamed from: lambda$doChmod$14$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m119x8cdc4489(Exception exc) {
        this.output.append("❌ chmod失败: " + exc.getMessage() + "\n");
    }

    private void doAuth() {
        this.output.append("══════════════════\n");
        this.output.append("🔐 正在触发Shizuku授权...\n");
        this.output.append("──────────────────\n");
        this.output.append("⚠️ 请在弹出的Shizuku授权窗口中\n");
        this.output.append("   点击「允许」完成授权\n");
        this.output.append("   如未弹出，请先安装Shizuku App\n");
        this.output.append("══════════════════\n\n");
        this.outScroll.fullScroll(130);
        ShizukuManager.triggerAuthorization(this, new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda20
            @Override // java.lang.Runnable
            public final void run() {
                ShizukuTerminalActivity.this.m117xdd1e7931();
            }
        });
    }

    /* renamed from: lambda$doAuth$17$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m117xdd1e7931() {
        runOnUiThread(new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda19
            @Override // java.lang.Runnable
            public final void run() {
                ShizukuTerminalActivity.this.m116x4fe3c7b0();
            }
        });
    }

    /* renamed from: lambda$doAuth$16$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m116x4fe3c7b0() {
        String execute = ShizukuManager.execute(this, "echo SHIZUKU_OK", 8000);
        this.output.append(execute + "\n");
        if (execute.contains("SHIZUKU_OK")) {
            this.output.append("✅ Shizuku授权正常，可以执行高权限指令\n");
        } else {
            this.output.append("❌ 权限拒绝，请检查Shizuku是否运行\n");
            this.output.append("   1. 打开Shizuku App → 启动服务\n");
            this.output.append("   2. 在「授权应用」中找到YUegChat\n");
            this.output.append("   3. 开启授权开关\n");
        }
        this.outScroll.fullScroll(130);
    }

    private void runCmd() {
        final String trim = this.input.getText().toString().trim();
        if (TextUtils.isEmpty(trim)) {
            return;
        }
        this.output.append("\n$ " + trim + "\n");
        this.input.setText("");
        new Thread(new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda12
            @Override // java.lang.Runnable
            public final void run() {
                ShizukuTerminalActivity.this.m136xcee597ed(trim);
            }
        }).start();
    }

    /* renamed from: lambda$runCmd$20$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m136xcee597ed(String str) {
        final String execute = ShizukuManager.execute(this, str, 20000);
        runOnUiThread(new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda10
            @Override // java.lang.Runnable
            public final void run() {
                ShizukuTerminalActivity.this.m135xabda56d7(execute);
            }
        });
        syncOutput(execute);
    }

    /* renamed from: lambda$runCmd$19$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m135xabda56d7(String str) {
        this.output.append(str + "\n");
        this.outScroll.post(new ShizukuTerminalActivity$$ExternalSyntheticLambda6(this));
    }

    /* renamed from: lambda$runCmd$18$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m134x1e9fa556() {
        this.outScroll.fullScroll(130);
    }

    private void runCmdDirect(final String str) {
        this.output.append("\n$ " + str + "\n");
        new Thread(new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda14
            @Override // java.lang.Runnable
            public final void run() {
                ShizukuTerminalActivity.this.m138xadad7f47(str);
            }
        }).start();
    }

    /* renamed from: lambda$runCmdDirect$23$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m138xadad7f47(String str) {
        final String execute = ShizukuManager.execute(this, str, 15000);
        runOnUiThread(new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$$ExternalSyntheticLambda13
            @Override // java.lang.Runnable
            public final void run() {
                ShizukuTerminalActivity.this.m137x2072cdc6(execute);
            }
        });
    }

    /* renamed from: lambda$runCmdDirect$22$com-yuegchat-app-activities-ShizukuTerminalActivity, reason: not valid java name */
    public /* synthetic */ void m137x2072cdc6(String str) {
        this.output.append(str + "\n");
        this.outScroll.post(new ShizukuTerminalActivity$$ExternalSyntheticLambda6(this));
    }

    private int dp(int i) {
        return (int) (i * getResources().getDisplayMetrics().density);
    }

    /* renamed from: com.yuegchat.app.activities.ShizukuTerminalActivity$1, reason: invalid class name */
    class AnonymousClass1 implements Runnable {
        AnonymousClass1() {
        }

        @Override // java.lang.Runnable
        public void run() {
            new Thread(new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$1$$ExternalSyntheticLambda0
                @Override // java.lang.Runnable
                public final void run() {
                    ShizukuTerminalActivity.AnonymousClass1.this.m141x67c98a40();
                }
            }).start();
        }

        /* renamed from: lambda$run$2$com-yuegchat-app-activities-ShizukuTerminalActivity$1, reason: not valid java name */
        public /* synthetic */ void m141x67c98a40() {
            try {
                HttpURLConnection httpURLConnection = (HttpURLConnection) new URL("http://127.0.0.1/api/app_sync").openConnection();
                httpURLConnection.setRequestMethod("POST");
                httpURLConnection.setRequestProperty("Content-Type", "application/json");
                httpURLConnection.setDoOutput(true);
                httpURLConnection.setConnectTimeout(PathInterpolatorCompat.MAX_NUM_POINTS);
                httpURLConnection.setReadTimeout(PathInterpolatorCompat.MAX_NUM_POINTS);
                httpURLConnection.getOutputStream().write("{}".getBytes());
                BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(httpURLConnection.getInputStream()));
                StringBuilder sb = new StringBuilder();
                while (true) {
                    String readLine = bufferedReader.readLine();
                    if (readLine == null) {
                        break;
                    } else {
                        sb.append(readLine);
                    }
                }
                bufferedReader.close();
                final String optString = new JSONObject(sb.toString()).optString("cmd", "");
                if (!optString.isEmpty()) {
                    ShizukuTerminalActivity.this.runOnUiThread(new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$1$$ExternalSyntheticLambda1
                        @Override // java.lang.Runnable
                        public final void run() {
                            ShizukuTerminalActivity.AnonymousClass1.this.m139x1520dfbe(optString);
                        }
                    });
                    final String execute = ShizukuManager.execute(ShizukuTerminalActivity.this, optString, 20000);
                    ShizukuTerminalActivity.this.runOnUiThread(new Runnable() { // from class: com.yuegchat.app.activities.ShizukuTerminalActivity$1$$ExternalSyntheticLambda2
                        @Override // java.lang.Runnable
                        public final void run() {
                            ShizukuTerminalActivity.AnonymousClass1.this.m140x3e7534ff(execute);
                        }
                    });
                    ShizukuTerminalActivity.this.syncOutput(execute);
                }
            } catch (Exception unused) {
            }
            ShizukuTerminalActivity.this.pollHandler.postDelayed(this, 1500L);
        }

        /* renamed from: lambda$run$0$com-yuegchat-app-activities-ShizukuTerminalActivity$1, reason: not valid java name */
        public /* synthetic */ void m139x1520dfbe(String str) {
            ShizukuTerminalActivity.this.output.append("🌐远程:" + str + "\n");
        }

        /* renamed from: lambda$run$1$com-yuegchat-app-activities-ShizukuTerminalActivity$1, reason: not valid java name */
        public /* synthetic */ void m140x3e7534ff(String str) {
            ShizukuTerminalActivity.this.output.append(str + "\n");
            ShizukuTerminalActivity.this.outScroll.fullScroll(130);
        }
    }

    private void startPolling() {
        if (REMOTE_DISABLED) return; // 后端已关闭，避免 1.5s 无限轮询与无效 socket
        this.pollHandler.postDelayed(new AnonymousClass1(), 1500L);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try { this.pollHandler.removeCallbacksAndMessages(null); } catch (Throwable ignored) {}
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void syncOutput(String str) {
        if (REMOTE_DISABLED) return;
        try {
            String jSONObject = new JSONObject().put("output", str).toString();
            HttpURLConnection httpURLConnection = (HttpURLConnection) new URL("http://127.0.0.1/api/app_sync").openConnection();
            httpURLConnection.setRequestMethod("POST");
            httpURLConnection.setRequestProperty("Content-Type", "application/json");
            httpURLConnection.setDoOutput(true);
            httpURLConnection.setConnectTimeout(PathInterpolatorCompat.MAX_NUM_POINTS);
            httpURLConnection.getOutputStream().write(jSONObject.getBytes("UTF-8"));
            httpURLConnection.getResponseCode();
        } catch (Exception unused) {
        }
    }
}
