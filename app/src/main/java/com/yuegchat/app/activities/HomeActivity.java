package com.yuegchat.app.activities;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import com.yuegchat.app.R;
import com.yuegchat.app.ui.UiKit;
import com.yuegchat.app.ui.SettingsActivity;
import com.yuegchat.app.database.DatabaseHelper;
import com.yuegchat.app.plugins.PluginActivity;
import com.yuegchat.app.plugins.PluginDevGuideActivity;
import com.yuegchat.app.utils.CryptoUtils;
import com.yuegchat.app.utils.SessionManager;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.Locale;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class HomeActivity extends AppCompatActivity {
    private static final String BG_CARD = "#131729";
    private static final String BG_DARK = "#080A14";
    private static final String CYAN = "#00D8C6";
    private static final String CYAN_BLUE = "#297BFF";
    private static final String DANGER = "#FF3C4D";
    private static final String DIVIDER = "#1E243F";
    private static final String GRAY_SUB = "#868FB8";
    private static final String WHITE = "#F8FBFF";
    private LinearLayout chatListLayout;
    private LinearLayout communityLayout;
    private LinearLayout contactLayout;
    private LinearLayout[] contentViews;
    private String currentAccount;
    private TextView drawerAccount;
    private DrawerLayout drawerLayout;
    private TextView drawerName;
    private TextView drawerSig;
    private LinearLayout momentLayout;
    private LinearLayout profileLayout;
    private View[] tabViews;
    private LinearLayout terminalLayout;
    private LinearLayout terminalInner;
    private LinearLayout profileInner;
    private FrameLayout drawerAvatarFrame;
    private TextView tvName;
    private TextView tvStatus;
    private long lastBack;

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, androidx.core.app.ComponentActivity, android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        UiKit.applyImmersive(this);
        try {
            String accountId = SessionManager.getInstance(this).getAccountId();
            this.currentAccount = accountId;
            if (accountId != null && !accountId.isEmpty()) {
                DrawerLayout drawerLayout = new DrawerLayout(this);
                this.drawerLayout = drawerLayout;
                drawerLayout.setBackgroundColor(Color.parseColor(BG_DARK));
                setContentView(this.drawerLayout);
                LinearLayout linearLayout = new LinearLayout(this);
                linearLayout.setOrientation(1);
                linearLayout.setBackgroundColor(Color.parseColor(BG_DARK));
                linearLayout.addView(buildCyberTopBar());
                FrameLayout frameLayout = new FrameLayout(this);
                linearLayout.addView(frameLayout, new LinearLayout.LayoutParams(-1, 0, 1.0f));
                // 容器根因修复：build*Page() 内部把字段指向 ScrollView 的内容容器，
                // 旧版 onCreate 又用返回值覆盖成外层容器，导致 refresh*() 把内容加在
                // ScrollView 之后（页面不能上下滑动）。这里只用局部数组持有外层页面。
                LinearLayout[] pages = {buildChatsPage(), buildContactsPage(),
                        buildCommunityPage(), buildMomentPage(), buildTerminalPage(), buildProfilePage()};
                this.contentViews = pages;
                int i = 0;
                while (true) {
                    LinearLayout[] linearLayoutArr = this.contentViews;
                    if (i < linearLayoutArr.length) {
                        linearLayoutArr[i].setVisibility(i == 0 ? 0 : 8);
                        frameLayout.addView(this.contentViews[i]);
                        i++;
                    } else {
                        linearLayout.addView(buildCyberBottomNav());
                        this.drawerLayout.addView(linearLayout);
                        DrawerLayout.LayoutParams layoutParams = new DrawerLayout.LayoutParams(dp(300), -1);
                        layoutParams.gravity = GravityCompat.START;
                        this.drawerLayout.addView(buildDrawer(), layoutParams);
                        this.drawerLayout.setDrawerLockMode(0);
                        updateTabSelection(0);
                        try { showCrashRecoverNotice(); } catch (Throwable ignored) {}
                        try {
                            int tab = getIntent().getIntExtra("tab", 0);
                            if (tab > 0 && tab < 6) switchTab(tab);
                        } catch (Throwable ignored) {}
                        return;
                    }
                }
            }
            startActivity(new Intent(this, (Class<?>) LoginActivity.class));
            finish();
        } catch (Throwable t) {
            // 全新工程：异常保留可见界面并打印堆栈，绝不静默退出
            android.util.Log.e("YUegChat", "HomeActivity onCreate", t);
            try {
                android.widget.TextView tv = new android.widget.TextView(this);
                tv.setText("YUegChat 启动异常\n" + android.util.Log.getStackTraceString(t));
                tv.setTextColor(0xFFFF8A80);
                tv.setBackgroundColor(0xFF0A0E17);
                tv.setPadding(28, 90, 28, 28);
                tv.setTextIsSelectable(true);
                setContentView(new android.widget.ScrollView(this) {{ addView(tv); }});
            } catch (Throwable ignored) {}
        }
    }

    @Override // androidx.activity.ComponentActivity, android.app.Activity
    public void onBackPressed() {
        if (this.drawerLayout != null && this.drawerLayout.isDrawerOpen(GravityCompat.START)) {
            this.drawerLayout.closeDrawer(GravityCompat.START);
        } else {
            long now = System.currentTimeMillis();
            if (now - lastBack < 2000L) {
                super.onBackPressed();
            } else {
                lastBack = now;
                UiKit.toast(this, "再按一次返回键退出");
            }
        }
    }

    /** 上次崩溃自动恢复后给出可见说明，而不是悄悄重开 */
    private void showCrashRecoverNotice() {
        if (!getIntent().getBooleanExtra("crash_recover", false)) return;
        getIntent().removeExtra("crash_recover");
        String why = getIntent().getStringExtra("crash_summary");
        new android.app.AlertDialog.Builder(this)
                .setTitle("已自动恢复")
                .setMessage("上次运行时出现异常，已自动回到主页，聊天数据未丢失。\n\n"
                        + (why == null ? "" : "原因：" + why + "\n\n")
                        + "可在「终端工具箱 → 崩溃日志」查看完整堆栈并清空。")
                .setPositiveButton("知道了", null)
                .setNegativeButton("查看日志", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        try { com.yuegchat.app.ui.Toolbox.showCrashLog(HomeActivity.this); }
                        catch (Throwable ignored) {}
                    }
                }).show();
    }

    @Override // androidx.fragment.app.FragmentActivity, android.app.Activity
    protected void onResume() {
        super.onResume();
        try { UiKit.applyTheme(this); } catch (Throwable ignored) {}
        try {
            String accountId = SessionManager.getInstance(this).getAccountId();
            this.currentAccount = accountId;
            if (accountId != null && !accountId.isEmpty()) {
                // 每个页面独立兜底：某一页数据异常只影响该页，不再整页空白 / 崩溃
                safe("loadUserInfo", new Runnable() { @Override public void run() { loadUserInfo(); } });
                safe("refreshChatList", new Runnable() { @Override public void run() { refreshChatList(); } });
                safe("refreshFriendsList", new Runnable() { @Override public void run() { refreshFriendsList(); } });
                safe("refreshCommunity", new Runnable() { @Override public void run() { refreshCommunity(); } });
                safe("refreshMoments", new Runnable() { @Override public void run() { refreshMoments(); } });
                safe("refreshTerminal", new Runnable() { @Override public void run() { refreshTerminal(); } });
                safe("refreshProfile", new Runnable() { @Override public void run() { refreshProfile(); } });
            }
        } catch (Throwable t) {
            android.util.Log.e("YUegChat", "HomeActivity onResume", t);
        }
    }

    /** 单个刷新任务失败时留可见提示，不把异常抛到主线程导致闪退 */
    private void safe(String tag, Runnable r) {
        try { r.run(); }
        catch (Throwable t) {
            android.util.Log.e("YUegChat", "HomeActivity." + tag, t);
            try { UiKit.toast(this, tag + " 加载异常，已跳过"); } catch (Throwable ignored) {}
        }
    }

    private LinearLayout buildCyberTopBar() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setPadding(dp(8), dp(40), dp(8), dp(8));
        linearLayout.setGravity(16);
        linearLayout.setBackgroundColor(UiKit.BG_DEEP);
        TextView textView = new TextView(this);
        textView.setText("☰");
        textView.setTextColor(Color.parseColor(WHITE));
        textView.setTextSize(24.0f);
        textView.setPadding(dp(10), dp(4), dp(12), dp(4));
        textView.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.HomeActivity$$ExternalSyntheticLambda11
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                HomeActivity.this.m61x7e35d529(view);
            }
        });
        UiKit.press(textView);
        linearLayout.addView(textView);
        TextView textView2 = new TextView(this);
        textView2.setText("YUegChat");
        textView2.setTextColor(Color.parseColor(WHITE));
        textView2.setTextSize(18.0f);
        textView2.setTypeface(null, 1);
        linearLayout.addView(textView2, new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView textView3 = new TextView(this);
        textView3.setText("🔍");
        textView3.setTextSize(18.0f);
        textView3.setPadding(dp(10), dp(4), dp(10), dp(4));
        textView3.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.HomeActivity$$ExternalSyntheticLambda15
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                HomeActivity.this.m62x859b0a48(view);
            }
        });
        UiKit.press(textView3);
        linearLayout.addView(textView3);
        final TextView textView4 = new TextView(this);
        textView4.setText("＋");
        textView4.setTextColor(UiKit.accent(this));
        textView4.setTextSize(22.0f);
        textView4.setPadding(dp(8), dp(4), dp(8), dp(4));
        textView4.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.HomeActivity$$ExternalSyntheticLambda7
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                HomeActivity.this.m63x8d003f67(textView4, view);
            }
        });
        UiKit.press(textView4);
        linearLayout.addView(textView4);
        // 顶栏底部青蓝渐变细线，统一视觉层次
        View accent = new View(this);
        accent.setBackground(UiKit.gradient(UiKit.accent(this), UiKit.PURPLE, 0, this));
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.addView(linearLayout, new LinearLayout.LayoutParams(-1, -2));
        outer.addView(accent, new LinearLayout.LayoutParams(-1, UiKit.dp(this, 2)));
        return outer;
    }

    /* renamed from: lambda$buildCyberTopBar$0$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m61x7e35d529(View view) {
        this.drawerLayout.openDrawer(GravityCompat.START);
    }

    /* renamed from: lambda$buildCyberTopBar$1$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m62x859b0a48(View view) {
        showLocalSearch();
    }

    /* renamed from: lambda$buildCyberTopBar$2$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m63x8d003f67(TextView textView, View view) {
        showCyberPopup(textView);
    }

    private void loadUserInfo() {
        if (this.currentAccount == null) return;
        com.yuegchat.app.utils.ProfileStore.Profile p =
                com.yuegchat.app.utils.ProfileStore.get(this, this.currentAccount);
        String name = p.name.isEmpty()
                ? com.yuegchat.app.utils.ProfileStore.displayName(this, this.currentAccount) : p.name;
        String sig = p.signature.isEmpty() ? "这个人很懒，什么都没写" : p.signature;
        if (this.tvName != null) this.tvName.setText(name);
        if (this.drawerName != null) this.drawerName.setText(name);
        if (this.drawerAccount != null) this.drawerAccount.setText("账号: " + this.currentAccount);
        if (this.drawerSig != null) this.drawerSig.setText(sig);
        // 抽屉头像在 onCreate 时只建一次，资料改动后要主动刷新，否则仍是默认渐变头像
        if (drawerAvatarFrame != null && drawerAvatarFrame.getChildCount() >= 2) {
            try {
                drawerAvatarFrame.removeViewAt(1);
                View av = makeSimpleAvatar(dp(80));
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(80), dp(80));
                lp.gravity = 17;
                av.setLayoutParams(lp);
                drawerAvatarFrame.addView(av, 1);
            } catch (Throwable ignored) {}
        }
    }

    private LinearLayout buildDrawer() {
        ScrollView scrollView = new ScrollView(this);
        GradientDrawable drawerBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{UiKit.C_0F1A2B, UiKit.C_0A0E17, UiKit.C_141A26});
        scrollView.setBackground(drawerBg);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(dp(18), dp(44), dp(18), dp(24));
        TextView textView = new TextView(this);
        textView.setText("← 返回");
        textView.setTextColor(UiKit.C_00F0FF);
        textView.setTextSize(15.0f);
        textView.setPadding(0, 0, 0, dp(18));
        textView.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.HomeActivity$$ExternalSyntheticLambda16
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                HomeActivity.this.m64lambda$buildDrawer$3$comyuegchatappactivitiesHomeActivity(view);
            }
        });
        linearLayout.addView(textView);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setPadding(0, dp(4), 0, dp(12));
        linearLayout2.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.HomeActivity$$ExternalSyntheticLambda17
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                HomeActivity.this.m65lambda$buildDrawer$4$comyuegchatappactivitiesHomeActivity(view);
            }
        });
        int dp = dp(80);
        FrameLayout frameLayout = new FrameLayout(this);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setShape(1);
        gradientDrawable.setStroke(dp(3), UiKit.C_00F0FF);
        gradientDrawable.setColor(0);
        View view = new View(this);
        view.setLayoutParams(new FrameLayout.LayoutParams(dp + dp(16), dp + dp(16)));
        view.setBackground(gradientDrawable);
        frameLayout.addView(view);
        View makeSimpleAvatar = makeSimpleAvatar(dp);
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(dp, dp);
        layoutParams.gravity = 17;
        makeSimpleAvatar.setLayoutParams(layoutParams);
        frameLayout.addView(makeSimpleAvatar);
        this.drawerAvatarFrame = frameLayout;
        linearLayout2.addView(frameLayout);
        LinearLayout linearLayout3 = new LinearLayout(this);
        linearLayout3.setOrientation(1);
        linearLayout3.setPadding(dp(14), 0, 0, 0);
        LinearLayout linearLayout4 = new LinearLayout(this);
        linearLayout4.setOrientation(0);
        linearLayout4.setGravity(16);
        TextView textView2 = new TextView(this);
        this.drawerName = textView2;
        textView2.setText("加载中...");
        this.drawerName.setTextColor(UiKit.C_FFFFFF);
        this.drawerName.setTextSize(19.0f);
        this.drawerName.setTypeface(null, 1);
        this.drawerName.setSingleLine(true);
        this.drawerName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        linearLayout4.addView(this.drawerName);
        TextView textView3 = new TextView(this);
        textView3.setText("专属");
        textView3.setTextColor(UiKit.C_00F0FF);
        textView3.setTextSize(9.0f);
        textView3.setPadding(dp(6), dp(2), dp(6), dp(3));
        GradientDrawable gradientDrawable2 = new GradientDrawable();
        gradientDrawable2.setColor(0);
        gradientDrawable2.setCornerRadius(dp(8));
        gradientDrawable2.setStroke(1, UiKit.C_00F0FF);
        textView3.setBackground(gradientDrawable2);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-2, -2);
        layoutParams2.leftMargin = dp(6);
        textView3.setLayoutParams(layoutParams2);
        linearLayout4.addView(textView3);
        linearLayout3.addView(linearLayout4);
        TextView textView4 = new TextView(this);
        this.drawerAccount = textView4;
        textView4.setText("");
        this.drawerAccount.setTextColor(UiKit.C_B0D8E0);
        this.drawerAccount.setTextSize(12.0f);
        this.drawerAccount.setSingleLine(true);
        this.drawerAccount.setEllipsize(android.text.TextUtils.TruncateAt.END);
        linearLayout3.addView(this.drawerAccount);
        TextView textView5 = new TextView(this);
        this.drawerSig = textView5;
        textView5.setText("");
        this.drawerSig.setTextColor(UiKit.C_F0FDFF);
        this.drawerSig.setTextSize(13.0f);
        this.drawerSig.setMaxLines(2);
        this.drawerSig.setEllipsize(android.text.TextUtils.TruncateAt.END);
        this.drawerSig.setPadding(0, dp(4), 0, 0);
        linearLayout3.addView(this.drawerSig);
        linearLayout2.addView(linearLayout3, new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView textView6 = new TextView(this);
        textView6.setText("编辑资料");
        textView6.setTextColor(UiKit.C_FFFFFF);
        textView6.setTextSize(11.0f);
        textView6.setPadding(dp(14), dp(7), dp(14), dp(7));
        textView6.setBackground(makeNeonStroke());
        textView6.setOnClickListener(new HomeActivity$$ExternalSyntheticLambda18(this));
        linearLayout2.addView(textView6);
        linearLayout.addView(linearLayout2);
        LinearLayout linearLayout5 = new LinearLayout(this);
        linearLayout5.setOrientation(0);
        linearLayout5.setGravity(16);
        linearLayout5.setPadding(0, 0, 0, dp(8));
        String[] strArr = {"🔷", "🔶", "💠", "🔹", "📛"};
        for (int i = 0; i < 5; i++) {
            String str = strArr[i];
            TextView textView7 = new TextView(this);
            textView7.setText(str);
            textView7.setTextSize(16.0f);
            textView7.setPadding(0, 0, dp(4), 0);
            linearLayout5.addView(textView7);
        }
        TextView textView8 = new TextView(this);
        textView8.setText("VIP会员");
        textView8.setTextColor(UiKit.C_FFD700);
        textView8.setTextSize(9.0f);
        textView8.setPadding(dp(8), dp(3), dp(8), dp(3));
        GradientDrawable gradientDrawable3 = new GradientDrawable();
        gradientDrawable3.setColor(0);
        gradientDrawable3.setCornerRadius(dp(8));
        gradientDrawable3.setStroke(1, UiKit.C_FFD700);
        textView8.setBackground(gradientDrawable3);
        LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(-2, -2);
        layoutParams3.leftMargin = dp(6);
        textView8.setLayoutParams(layoutParams3);
        linearLayout5.addView(textView8);
        linearLayout.addView(linearLayout5);
        View view2 = new View(this);
        view2.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(3)));
        GradientDrawable gradientDrawable4 = new GradientDrawable();
        gradientDrawable4.setColors(new int[]{UiKit.C_00F0FF, UiKit.C_FFD700});
        gradientDrawable4.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        gradientDrawable4.setCornerRadius(dp(2));
        view2.setBackground(gradientDrawable4);
        linearLayout.addView(view2);
        View view3 = new View(this);
        view3.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(1)));
        view3.setBackgroundColor(UiKit.C_1E3355);
        LinearLayout.LayoutParams layoutParams4 = new LinearLayout.LayoutParams(-1, dp(1));
        layoutParams4.setMargins(0, dp(12), 0, dp(8));
        view3.setLayoutParams(layoutParams4);
        linearLayout.addView(view3);
        addDrawerItem(linearLayout, "通信中心", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this,
                        com.yuegchat.app.ui.CommunicationHubActivity.class));
            }
        });
        addDrawerItem(linearLayout, "插件快捷动作", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this,
                        com.yuegchat.app.plugins.PluginHubActivity.class));
            }
        });
        addDrawerItem(linearLayout, "联网服务", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, com.yuegchat.app.ui.NetworkActivity.class));
            }
        });
        addDrawerItem(linearLayout, "二维码中心", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, com.yuegchat.app.ui.QRCenterActivity.class));
            }
        });
        addDrawerItem(linearLayout, "近场通信", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, com.yuegchat.app.ui.NearbyActivity.class));
            }
        });
        addDrawerItem(linearLayout, "相册", null);
        addDrawerItem(linearLayout, "收藏", null);
        addDrawerItem(linearLayout, "文件", null);
        addDrawerItemSub(linearLayout, "钱包", "个性装扮");
        addDrawerItemSub(linearLayout, "会员中心", "VIP特权");
        addDrawerItem(linearLayout, "设置中心", new View.OnClickListener() {
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                HomeActivity.this.startActivity(new Intent(HomeActivity.this, SettingsActivity.class));
            }
        });
        addDrawerItemSub(linearLayout, "插件", "插件");
        addDrawerItem(linearLayout, "插件开发指南", new View.OnClickListener() { // from class: com.yuegchat.app.activities.HomeActivity$$ExternalSyntheticLambda19
            @Override // android.view.View.OnClickListener
            public final void onClick(View view4) {
                HomeActivity.this.m67lambda$buildDrawer$6$comyuegchatappactivitiesHomeActivity(view4);
            }
        });
        addDrawerItem(linearLayout, "Shizuku终端", new HomeActivity$$ExternalSyntheticLambda20(this));
        addDrawerItem(linearLayout, "账号安全", new HomeActivity$$ExternalSyntheticLambda21(this));
        View view4 = new View(this);
        view4.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(1)));
        view4.setBackgroundColor(UiKit.C_1E3355);
        LinearLayout.LayoutParams layoutParams5 = new LinearLayout.LayoutParams(-1, dp(1));
        layoutParams5.setMargins(0, dp(14), 0, dp(14));
        view4.setLayoutParams(layoutParams5);
        linearLayout.addView(view4);
        TextView textView9 = new TextView(this);
        textView9.setText("退出登录");
        textView9.setTextColor(UiKit.C_FF2A48);
        textView9.setTextSize(15.0f);
        textView9.setGravity(17);
        textView9.setPadding(0, dp(14), 0, dp(14));
        GradientDrawable gradientDrawable5 = new GradientDrawable();
        gradientDrawable5.setColor(UiKit.C_1AFF2A48);
        gradientDrawable5.setCornerRadius(dp(26));
        gradientDrawable5.setStroke(1, UiKit.C_FF2A48);
        textView9.setBackground(gradientDrawable5);
        textView9.setOnClickListener(new HomeActivity$$ExternalSyntheticLambda22(this));
        UiKit.press(textView9);
        linearLayout.addView(textView9);
        loadUserInfo();
        scrollView.addView(linearLayout);
        LinearLayout linearLayout6 = new LinearLayout(this);
        linearLayout6.setOrientation(1);
        GradientDrawable glow = new GradientDrawable();
        glow.setColor(UiKit.C_0F1A2B);
        glow.setCornerRadii(new float[]{0, 0, dp(22), dp(22), dp(22), dp(22), 0, 0});
        glow.setStroke(dp(1), UiKit.accent(this));
        linearLayout6.setBackground(glow);
        linearLayout6.addView(scrollView, new LinearLayout.LayoutParams(-1, -1));
        return linearLayout6;
    }

    /* renamed from: lambda$buildDrawer$3$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m64lambda$buildDrawer$3$comyuegchatappactivitiesHomeActivity(View view) {
        this.drawerLayout.closeDrawer(GravityCompat.START);
    }

    /* renamed from: lambda$buildDrawer$4$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m65lambda$buildDrawer$4$comyuegchatappactivitiesHomeActivity(View view) {
        this.drawerLayout.closeDrawer(GravityCompat.START);
        startActivity(new Intent(this, (Class<?>) UserProfileActivity.class));
    }

    /* renamed from: lambda$buildDrawer$5$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m66lambda$buildDrawer$5$comyuegchatappactivitiesHomeActivity(View view) {
        startActivity(new Intent(this, (Class<?>) EditProfileActivity.class));
    }

    /* renamed from: lambda$buildDrawer$6$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m67lambda$buildDrawer$6$comyuegchatappactivitiesHomeActivity(View view) {
        startActivity(new Intent(this, (Class<?>) PluginDevGuideActivity.class));
    }

    /* renamed from: lambda$buildDrawer$7$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m68lambda$buildDrawer$7$comyuegchatappactivitiesHomeActivity(View view) {
        startActivity(new Intent(this, (Class<?>) ShizukuTerminalActivity.class));
    }

    /* renamed from: lambda$buildDrawer$8$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m69lambda$buildDrawer$8$comyuegchatappactivitiesHomeActivity(View view) {
        startActivity(new Intent(this, (Class<?>) AccountSettingsActivity.class));
    }

    /* renamed from: lambda$buildDrawer$9$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m70lambda$buildDrawer$9$comyuegchatappactivitiesHomeActivity(View view) {
        SessionManager.getInstance(this).logout();
        Intent intent = new Intent(this, (Class<?>) LoginActivity.class);
        intent.setFlags(268468224);
        startActivity(intent);
        finish();
    }

    private void addDrawerItem(LinearLayout linearLayout, String str, View.OnClickListener onClickListener) {
        addDrawerItem(linearLayout, str, null, onClickListener);
    }

    private void addDrawerItemSub(LinearLayout linearLayout, String str, String str2) {
        addDrawerItem(linearLayout, str, str2, null);
    }

    private void addDrawerItem(LinearLayout linearLayout, final String str, String str2, View.OnClickListener onClickListener) {
        if (onClickListener == null) {
            onClickListener = new View.OnClickListener() { // from class: com.yuegchat.app.activities.HomeActivity$$ExternalSyntheticLambda9
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    HomeActivity.this.m59lambda$addDrawerItem$10$comyuegchatappactivitiesHomeActivity(str, view);
                }
            };
        }
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setGravity(16);
        linearLayout2.setPadding(dp(4), dp(14), dp(4), dp(14));
        linearLayout2.setOnClickListener(onClickListener);
        UiKit.press(linearLayout2);
        // 图标列：与图三一致的左侧线性图标感
        TextView icon = new TextView(this);
        icon.setText(drawerIcon(str));
        icon.setTextColor(UiKit.accentBright(this));
        icon.setTextSize(16.0f);
        icon.setGravity(17);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(30), -2));
        linearLayout2.addView(icon);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        textLp.leftMargin = dp(4);
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextColor(UiKit.C_E4EDF8);
        textView.setTextSize(15.0f);
        textView.setSingleLine(true);
        textView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        linearLayout2.addView(textView, textLp);
        if (str2 != null) {
            TextView textView2 = new TextView(this);
            textView2.setText(str2);
            textView2.setTextColor(UiKit.C_7887A3);
            textView2.setTextSize(12.0f);
            textView2.setPadding(0, 0, dp(8), 0);
            linearLayout2.addView(textView2);
        }
        TextView textView3 = new TextView(this);
        textView3.setText("›");
        textView3.setTextColor(UiKit.accent(this));
        textView3.setTextSize(20.0f);
        linearLayout2.addView(textView3);
        linearLayout.addView(linearLayout2);
        View sep = new View(this);
        sep.setBackgroundColor(UiKit.C_1E3355);
        LinearLayout.LayoutParams sepLp = new LinearLayout.LayoutParams(-1, 1);
        sepLp.leftMargin = dp(34);
        linearLayout.addView(sep, sepLp);
    }

    /** 抽屉菜单图标映射：纯 Unicode 字符，零资源依赖 */
    private String drawerIcon(String s) {
        if (s == null) return "◇";
        if (s.contains("相册")) return "▣";
        if (s.contains("收藏")) return "☆";
        if (s.contains("文件")) return "▤";
        if (s.contains("钱包") || s.contains("装扮")) return "◈";
        if (s.contains("会员")) return "♛";
        if (s.contains("设置")) return "⚙";
        if (s.contains("插件开发")) return "✎";
        if (s.contains("插件")) return "⬡";
        if (s.contains("Shizuku") || s.contains("终端")) return "▷";
        if (s.contains("账号") || s.contains("安全")) return "⚿";
        return "◇";
    }

    /* renamed from: lambda$addDrawerItem$10$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m59lambda$addDrawerItem$10$comyuegchatappactivitiesHomeActivity(String str, View view) {
        String label = str.replaceAll("[\\u2600-\\u27BF]|[\\uD83C-\\uDBFF\\uDC00-\\uDFFF]", "").trim();
        if (label.contains("插件")) { startActivity(new Intent(this, PluginActivity.class)); return; }
        if (label.contains("相册") || label.contains("收藏")) {
            startActivity(new Intent(this, com.yuegchat.app.ui.CollectionActivity.class)); return;
        }
        if (label.contains("文件")) {
            startActivity(new Intent(this, com.yuegchat.app.ui.FileTransferActivity.class)); return;
        }
        if (label.contains("联网")) {
            startActivity(new Intent(this, com.yuegchat.app.ui.NetworkActivity.class)); return;
        }
        if (label.contains("钱包") || label.contains("会员") || label.contains("装扮")) {
            startActivity(new Intent(this, com.yuegchat.app.ui.MemberCenterActivity.class)); return;
        }
        new android.app.AlertDialog.Builder(this).setTitle(label)
                .setMessage("本地版未收录「" + label + "」模块（远程后端已关闭）。\n功能入口集中在「终端工具箱」。")
                .setPositiveButton("知道了", null).show();
    }

    private GradientDrawable makeNeonStroke() {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(UiKit.C_1A00F0FF);
        gradientDrawable.setCornerRadius(dp(14));
        gradientDrawable.setStroke(1, UiKit.C_00F0FF);
        return gradientDrawable;
    }

    /** 右上角 ＋ 快捷菜单：暗色主题自定义弹窗，替代系统白底 PopupMenu */
    private void showCyberPopup(View view) {
        final String[][] items = {
                {"👥", "创建群聊", "建本地群、按群号加入"},
                {"#", "创建社区话题", "发布到社区话题列表"},
                {"➕", "加好友 / 群", "按账号加好友或按群号入群"},
                {"📷", "扫一扫", "内置相机 / 相册识别二维码"},
                {"📁", "传文件", "选文件存本机并投递文件信息"},
                {"◈", "收付款", "生成离线收款信息码"},
                {"🔐", "发起加密通话", "会话密钥与端到端加密消息"},
                {"🖥", "新建终端会话", "打开只读 shell 终端"},
                {"🔗", "分享邀请链接", "生成可被扫一扫识别的邀请码"},
                {"⚙", "设置中心", "外观、字号、诊断与关于"}
        };
        try {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundColor(UiKit.CARD_2);
            int pad = dp(12);
            card.setPadding(pad, pad, pad, pad);
            for (int i = 0; i < items.length; i++) {
                final int idx = i;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(12), dp(10), dp(12));
                TextView icon = new TextView(this);
                icon.setText(items[i][0]);
                icon.setTextColor(UiKit.accent(this));
                icon.setTextSize(18.0f);
                icon.setPadding(0, 0, dp(12), 0);
                row.addView(icon);
                LinearLayout txt = new LinearLayout(this);
                txt.setOrientation(LinearLayout.VERTICAL);
                TextView t = new TextView(this);
                t.setText(items[i][1]);
                t.setTextColor(UiKit.TEXT);
                t.setTextSize(15.0f);
                txt.addView(t);
                TextView sub = new TextView(this);
                sub.setText(items[i][2]);
                sub.setTextColor(UiKit.TEXT_MUTED);
                sub.setTextSize(11.0f);
                txt.addView(sub);
                row.addView(txt, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView arrow = new TextView(this);
                arrow.setText("›");
                arrow.setTextColor(UiKit.accent(this));
                arrow.setTextSize(20.0f);
                row.addView(arrow);
                UiKit.press(row);
                card.addView(row);
                if (i != items.length - 1) {
                    View sep = new View(this);
                    sep.setBackgroundColor(UiKit.DIVIDER);
                    card.addView(sep, new LinearLayout.LayoutParams(-1, 1));
                }
                row.setTag(Integer.valueOf(idx));
            }
            // 统一的对话框对象，用 tag 取出让每行点击后关闭
            final android.app.AlertDialog[] holder = new android.app.AlertDialog[1];
            for (int i = 0; i < card.getChildCount(); i++) {
                final View child = card.getChildAt(i);
                if (!(child instanceof LinearLayout)) continue;
                child.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (holder[0] != null) try { holder[0].dismiss(); } catch (Throwable ignored) {}
                        int idx = ((Integer) child.getTag()).intValue();
                        handleQuickAction(idx);
                    }
                });
            }
            ScrollView sv = new ScrollView(this);
            sv.addView(card);
            holder[0] = new android.app.AlertDialog.Builder(this)
                    .setTitle("快捷功能").setView(sv)
                    .setNegativeButton("取消", null).show();
        } catch (Throwable t) {
            android.util.Log.e("YUegChat", "showCyberPopup", t);
            UiKit.toast(this, "菜单打开失败");
        }
    }

    /** 菜单动作统一入口：全部接真实功能，不再有静默无效果的分支 */
    private void handleQuickAction(int id) {
        try {
            switch (id) {
                case 0: {
                    Intent i = new Intent(this, com.yuegchat.app.ui.GroupCenterActivity.class);
                    i.putExtra("action_create", true); startActivity(i); break;
                }
                case 1: {
                    Intent i = new Intent(this, com.yuegchat.app.ui.CommunityTopicActivity.class);
                    i.putExtra("action_create", true); startActivity(i); break;
                }
                case 2: {
                    new AlertDialog.Builder(this).setTitle("加好友 / 群")
                            .setItems(new String[]{"➕ 添加好友（按账号）", "👥 加入本地群（按群号）", "📋 群聊中心"},
                                    new DialogInterface.OnClickListener() {
                                        @Override public void onClick(DialogInterface d, int w) {
                                            if (w == 0) startActivity(new Intent(HomeActivity.this, AddFriendActivity.class));
                                            else {
                                                Intent i = new Intent(HomeActivity.this,
                                                        com.yuegchat.app.ui.GroupCenterActivity.class);
                                                if (w == 1) i.putExtra("action_join", true);
                                                startActivity(i);
                                            }
                                        }
                                    }).setNegativeButton("取消", null).show();
                    break;
                }
                case 3: {
                    Intent i = new Intent(this, ScanQRActivity.class);
                    i.putExtra("auto_scan", true); startActivity(i); break;
                }
                case 4: startActivity(new Intent(this, com.yuegchat.app.ui.FileTransferActivity.class)); break;
                case 5: startActivity(new Intent(this, com.yuegchat.app.ui.PayCodeActivity.class)); break;
                case 6: startActivity(new Intent(this, com.yuegchat.app.ui.SecureCallActivity.class)); break;
                case 7: {
                    Intent i = new Intent(this, ShizukuTerminalActivity.class);
                    i.putExtra("new_session", true); startActivity(i); break;
                }
                case 8: startActivity(new Intent(this, com.yuegchat.app.ui.InviteActivity.class)); break;
                case 9: startActivity(new Intent(this, SettingsActivity.class)); break;
                default: UiKit.toast(this, "未知菜单项");
            }
        } catch (Throwable t) {
            android.util.Log.e("YUegChat", "quickAction", t);
            UiKit.toast(this, "打开失败：" + t.getClass().getSimpleName());
        }
    }

    /** 顶栏搜索：本地好友/账号检索，命中直接进入聊天 */
    private void showLocalSearch() {
        final android.widget.EditText e = new android.widget.EditText(this);
        e.setHint("输入账号或昵称");
        e.setTextColor(0xFFFFFFFF);
        e.setHintTextColor(0xFF868FB8);
        e.setPadding(dp(20), dp(16), dp(20), dp(16));
        new android.app.AlertDialog.Builder(this).setTitle("本地搜索").setView(e)
                .setPositiveButton("搜索", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        final String q = e.getText().toString().trim();
                        if (q.isEmpty()) return;
                        Cursor c = DatabaseHelper.getInstance(HomeActivity.this).getFriends(currentAccount);
                        final java.util.List<String[]> hits = new java.util.ArrayList<String[]>();
                        try {
                            while (c.moveToNext()) {
                                String id = c.getString(c.getColumnIndex(DatabaseHelper.COL_FRIEND_ID));
                                String nm = c.getString(c.getColumnIndex(DatabaseHelper.COL_FRIEND_NAME));
                                if (id != null && (id.contains(q) || (nm != null && nm.contains(q))))
                                    hits.add(new String[]{id, nm == null ? id : nm});
                            }
                        } catch (Throwable ignored) {} finally { try { c.close(); } catch (Throwable ignored) {} }
                        if (hits.isEmpty()) {
                            new android.app.AlertDialog.Builder(HomeActivity.this).setTitle("无结果")
                                    .setMessage("本地好友里没有匹配「" + q + "」的账号。")
                                    .setPositiveButton("去添加好友", new android.content.DialogInterface.OnClickListener() {
                                        @Override public void onClick(android.content.DialogInterface x, int y) {
                                            startActivity(new Intent(HomeActivity.this, AddFriendActivity.class));
                                        }
                                    }).setNegativeButton("关闭", null).show();
                            return;
                        }
                        CharSequence[] items = new CharSequence[hits.size()];
                        for (int i = 0; i < hits.size(); i++) items[i] = hits.get(i)[1] + "  (" + hits.get(i)[0] + ")";
                        new android.app.AlertDialog.Builder(HomeActivity.this).setTitle("搜索结果")
                                .setItems(items, new android.content.DialogInterface.OnClickListener() {
                                    @Override public void onClick(android.content.DialogInterface x, int y) {
                                        Intent i = new Intent(HomeActivity.this, ChatActivity.class);
                                        i.putExtra("friend_id", hits.get(y)[0]);
                                        i.putExtra("friend_name", hits.get(y)[1]);
                                        startActivity(i);
                                    }
                                }).show();
                    }
                }).setNegativeButton("取消", null).show();
    }

    private LinearLayout buildCyberBottomNav() {
        // 渐变细线必须放在竖直外层：此前把 MATCH_PARENT 宽的线加进水平 tab 行，
        // 会先占满整行宽度，把 6 个 weight=1 的 tab 全部挤出屏幕（导航栏"消失"的根因）。
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(1);
        outer.setBackgroundColor(UiKit.CARD);
        View topLine = new View(this);
        topLine.setBackground(UiKit.gradient(UiKit.accent(this), UiKit.PURPLE, 0, this));
        outer.addView(topLine, new LinearLayout.LayoutParams(-1, UiKit.dp(this, 1)));
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setBackgroundColor(UiKit.CARD);
        linearLayout.setPadding(0, dp(8), 0, dp(24));
        linearLayout.setGravity(17);
        this.tabViews = new View[]{makeCyberTab("💬", "消息", 0, linearLayout), makeCyberTab("👥", "联系人", 1, linearLayout), makeCyberTab("🌐", "社区", 2, linearLayout), makeCyberTab("✨", "动态", 3, linearLayout), makeCyberTab("🖥", "终端", 4, linearLayout), makeCyberTab("👤", "我的", 5, linearLayout)};
        outer.addView(linearLayout, new LinearLayout.LayoutParams(-1, -2));
        return outer;
    }

    private LinearLayout makeCyberTab(String str, String str2, final int i, LinearLayout linearLayout) {
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        linearLayout2.setGravity(17);
        linearLayout2.setPadding(dp(18), dp(2), dp(18), dp(2));
        linearLayout2.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.HomeActivity$$ExternalSyntheticLambda5
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                HomeActivity.this.m72lambda$makeCyberTab$12$comyuegchatappactivitiesHomeActivity(i, view);
            }
        });
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextSize(22.0f);
        textView.setGravity(17);
        textView.setTag("icon");
        linearLayout2.addView(textView);
        TextView textView2 = new TextView(this);
        textView2.setText(str2);
        textView2.setTextSize(11.0f);
        textView2.setGravity(17);
        textView2.setTextColor(Color.parseColor(GRAY_SUB));
        textView2.setTag("label");
        linearLayout2.addView(textView2);
        linearLayout.addView(linearLayout2, new LinearLayout.LayoutParams(0, -2, 1.0f));
        return linearLayout2;
    }

    /* renamed from: lambda$makeCyberTab$12$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m72lambda$makeCyberTab$12$comyuegchatappactivitiesHomeActivity(int i, View view) {
        switchTab(i);
    }

    private void switchTab(int i) {
        int i2 = 0;
        while (true) {
            LinearLayout[] linearLayoutArr = this.contentViews;
            if (i2 >= linearLayoutArr.length) {
                break;
            }
            linearLayoutArr[i2].setVisibility(i2 == i ? 0 : 8);
            i2++;
        }
        updateTabSelection(i);
        if (i == 0) {
            refreshChatList();
        }
        if (i == 1) {
            refreshFriendsList();
        }
        if (i == 2) {
            refreshCommunity();
        }
        if (i == 3) {
            refreshMoments();
        }
        if (i == 4) {
            refreshTerminal();
        }
        if (i == 5) {
            refreshProfile();
        }
    }

    private void updateTabSelection(int i) {
        int i2 = 0;
        while (i2 < 6) {
            LinearLayout linearLayout = (LinearLayout) this.tabViews[i2];
            TextView textView = (TextView) linearLayout.findViewWithTag("icon");
            TextView textView2 = (TextView) linearLayout.findViewWithTag("label");
            if (textView == null) {
                textView = (TextView) linearLayout.getChildAt(0);
            }
            if (textView2 == null) {
                textView2 = (TextView) linearLayout.getChildAt(1);
            }
            boolean z = i2 == i;
            int accent = UiKit.accent(this);
            textView.setTextColor(z ? accent : UiKit.C_868FB8);
            textView2.setTextColor(z ? accent : UiKit.C_868FB8);
            textView.setShadowLayer(z ? 12.0f : 0.0f, 0.0f, 0.0f, accent & 0x00FFFFFF | 0x66000000);
            linearLayout.setBackground(z ? UiKit.round(UiKit.accent(this) & 0x00FFFFFF | 0x1A000000, 12, this) : null);
            textView.setScaleX(z ? 1.08f : 1.0f);
            textView.setScaleY(z ? 1.08f : 1.0f);
            i2++;
        }
    }

    private LinearLayout buildChatsPage() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        LinearLayout linearLayout2 = new LinearLayout(this);
        this.chatListLayout = linearLayout2;
        linearLayout2.setOrientation(1);
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(this.chatListLayout);
        linearLayout.addView(scrollView, new LinearLayout.LayoutParams(-1, -1));
        return linearLayout;
    }

    private LinearLayout buildTerminalPage() {
        // 根因修复：旧版把 this.terminalLayout 同时指向「外层容器」和「ScrollView 内容」，
        // onCreate 里再覆盖成外层容器，导致 Toolbox.build 把几十张卡片加在 ScrollView 之后，
        // 页面只有一个占满屏的空 ScrollView → 看起来完全不能上下滑动。
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(1);
        terminalInner = new LinearLayout(this);
        terminalInner.setOrientation(1);
        ScrollView sv = new ScrollView(this);
        sv.addView(terminalInner, new ScrollView.LayoutParams(-1, -2));
        outer.addView(sv, new LinearLayout.LayoutParams(-1, -1));
        return outer;
    }

    private LinearLayout buildProfilePage() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(1);
        profileInner = new LinearLayout(this);
        profileInner.setOrientation(1);
        ScrollView sv = new ScrollView(this);
        sv.addView(profileInner, new ScrollView.LayoutParams(-1, -2));
        outer.addView(sv, new LinearLayout.LayoutParams(-1, -1));
        return outer;
    }

    private void refreshTerminal() {
        // 终端工具箱页：设置中心的全部功能已整合进 Toolbox（外观 / 功能 / 权限 / 诊断 / 脚本库）
        com.yuegchat.app.ui.Toolbox.build(this, this.terminalInner);
    }

    private void refreshProfile() {
        if (profileInner == null) return;
        this.profileLayout = profileInner;
        this.profileLayout.removeAllViews();
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setGravity(17);
        linearLayout.setPadding(0, dp(30), 0, dp(16));
        linearLayout.addView(makeSimpleAvatar(dp(80)));
        TextView textView = new TextView(this);
        textView.setText(com.yuegchat.app.utils.ProfileStore.displayName(this, this.currentAccount));
        textView.setTextColor(Color.parseColor(WHITE));
        textView.setTextSize(18.0f);
        textView.setTypeface(null, 1);
        textView.setPadding(0, dp(10), 0, 0);
        linearLayout.addView(textView);
        this.profileLayout.addView(linearLayout);
        addProfileRow(this.profileLayout, "📝 编辑资料", new HomeActivity$$ExternalSyntheticLambda18(this));
        addProfileRow(this.profileLayout, "▣ 二维码中心", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, com.yuegchat.app.ui.QRCenterActivity.class));
            }
        });
        addProfileRow(this.profileLayout, "📡 近场通信", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, com.yuegchat.app.ui.NearbyActivity.class));
            }
        });
        addProfileRow(this.profileLayout, "🔐 安全设置", new HomeActivity$$ExternalSyntheticLambda21(this));
        addProfileRow(this.profileLayout, "⧉ 复制我的账号", new View.OnClickListener() {
            @Override public void onClick(View v) {
                UiKit.copy(HomeActivity.this, "我的账号",
                        SessionManager.getInstance(HomeActivity.this).getAccountId());
            }
        });
        addProfileRow(this.profileLayout, "📡 通信中心", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this,
                        com.yuegchat.app.ui.CommunicationHubActivity.class));
            }
        });
        addProfileRow(this.profileLayout, "🔐 加密通话", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this,
                        com.yuegchat.app.ui.SecureCallActivity.class));
            }
        });
        addProfileRow(this.profileLayout, "👥 本地群聊", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this,
                        com.yuegchat.app.ui.GroupCenterActivity.class));
            }
        });
        addProfileRow(this.profileLayout, "🧩 我的插件", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this,
                        com.yuegchat.app.plugins.PluginHubActivity.class));
            }
        });
        addProfileRow(this.profileLayout, "🌐 联网服务", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, com.yuegchat.app.ui.NetworkActivity.class));
            }
        });
        addProfileRow(this.profileLayout, "👑 会员中心", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, com.yuegchat.app.ui.MemberCenterActivity.class));
            }
        });
        addProfileRow(this.profileLayout, "💾 备份恢复", new View.OnClickListener() { // from class: com.yuegchat.app.activities.HomeActivity$$ExternalSyntheticLambda3
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                HomeActivity.this.m78xbcfb409a(view);
            }
        });
        addProfileRow(this.profileLayout, "🚪 退出登录", new HomeActivity$$ExternalSyntheticLambda22(this));
        try { UiKit.applyTextScale(this, profileLayout); } catch (Throwable ignored) {}
    }

    /* renamed from: lambda$refreshProfile$19$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m78xbcfb409a(View view) {
        startActivity(new Intent(this, (Class<?>) BackupRestoreActivity.class));
    }

    private void addProfileRow(LinearLayout linearLayout, String str, View.OnClickListener onClickListener) {
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextColor(Color.parseColor(WHITE));
        textView.setTextSize(15.0f);
        textView.setPadding(dp(28), dp(18), dp(28), dp(18));
        textView.setBackgroundColor(Color.parseColor(BG_CARD));
        textView.setOnClickListener(onClickListener);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.setMargins(dp(16), dp(4), dp(16), dp(4));
        linearLayout.addView(textView, layoutParams);
    }

    private LinearLayout buildContactsPage() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        LinearLayout linearLayout2 = new LinearLayout(this);
        this.contactLayout = linearLayout2;
        linearLayout2.setOrientation(1);
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(this.contactLayout);
        linearLayout.addView(scrollView, new LinearLayout.LayoutParams(-1, -1));
        return linearLayout;
    }

    private LinearLayout buildCommunityPage() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        LinearLayout linearLayout2 = new LinearLayout(this);
        this.communityLayout = linearLayout2;
        linearLayout2.setOrientation(1);
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(this.communityLayout);
        linearLayout.addView(scrollView, new LinearLayout.LayoutParams(-1, -1));
        return linearLayout;
    }

    private void refreshCommunity() {
        this.communityLayout.removeAllViews();
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setPadding(dp(16), dp(12), dp(16), dp(12));
        linearLayout.setGravity(16);
        TextView textView = new TextView(this);
        textView.setText("🌐 社区广场");
        textView.setTextColor(Color.parseColor(WHITE));
        textView.setTextSize(18.0f);
        int i = 1;
        textView.setTypeface(null, 1);
        linearLayout.addView(textView, new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView textView2 = new TextView(this);
        textView2.setText("＋ 发帖");
        textView2.setTextColor(Color.parseColor(CYAN));
        textView2.setTextSize(13.0f);
        textView2.setPadding(dp(12), dp(6), dp(12), dp(6));
        textView2.setBackground(makeNeonStroke());
        textView2.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.HomeActivity$$ExternalSyntheticLambda1
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                HomeActivity.this.m73x2b9ccc23(view);
            }
        });
        linearLayout.addView(textView2);
        TextView topicBtn = new TextView(this);
        topicBtn.setText("# 话题");
        topicBtn.setTextColor(UiKit.accent(this));
        topicBtn.setTextSize(13.0f);
        topicBtn.setPadding(dp(12), dp(6), dp(6), dp(6));
        topicBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this,
                        com.yuegchat.app.ui.CommunityTopicActivity.class));
            }
        });
        linearLayout.addView(topicBtn);
        this.communityLayout.addView(linearLayout);
        DatabaseHelper databaseHelper = DatabaseHelper.getInstance(this);
        Cursor friends = databaseHelper.getFriends(this.currentAccount);
        ArrayList arrayList = new ArrayList();
        arrayList.add(this.currentAccount);
        while (friends.moveToNext()) {
            arrayList.add(friends.getString(friends.getColumnIndex(DatabaseHelper.COL_FRIEND_ID)));
        }
        friends.close();
        Iterator it = arrayList.iterator();
        boolean z = false;
        while (it.hasNext()) {
            String str = (String) it.next();
            Cursor moments = databaseHelper.getMoments(str);
            while (moments.moveToNext()) {
                final long j = moments.getLong(moments.getColumnIndex(DatabaseHelper.COL_MOMENT_ID));
                final String string = moments.getString(moments.getColumnIndex("content"));
                Iterator it2 = it;
                long j2 = moments.getLong(moments.getColumnIndex(DatabaseHelper.COL_TIMESTAMP));
                Cursor userByAccount = databaseHelper.getUserByAccount(str);
                final String string2 = userByAccount.moveToFirst() ? userByAccount.getString(userByAccount.getColumnIndex(DatabaseHelper.COL_USERNAME)) : str;
                userByAccount.close();
                int likeCount = databaseHelper.getLikeCount(j);
                int commentCount = databaseHelper.getCommentCount(j);
                boolean isLiked = databaseHelper.isLiked(j, this.currentAccount);
                LinearLayout linearLayout2 = new LinearLayout(this);
                linearLayout2.setOrientation(i);
                linearLayout2.setBackground(makeCardBg());
                String str2 = str;
                Cursor cursor = moments;
                linearLayout2.setPadding(dp(18), dp(14), dp(18), dp(8));
                LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
                final DatabaseHelper databaseHelper2 = databaseHelper;
                layoutParams.setMargins(dp(14), dp(6), dp(14), dp(6));
                linearLayout2.setLayoutParams(layoutParams);
                LinearLayout linearLayout3 = new LinearLayout(this);
                linearLayout3.setOrientation(0);
                linearLayout3.setGravity(16);
                linearLayout3.addView(makeSimpleAvatar(dp(38)));
                TextView textView3 = new TextView(this);
                textView3.setText(string2);
                textView3.setTextColor(Color.parseColor(CYAN));
                textView3.setTextSize(14.0f);
                textView3.setTypeface(null, 1);
                LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(0, -2, 1.0f);
                layoutParams2.leftMargin = dp(10);
                linearLayout3.addView(textView3, layoutParams2);
                TextView textView4 = new TextView(this);
                textView4.setText(formatTime(j2));
                textView4.setTextColor(Color.parseColor(GRAY_SUB));
                textView4.setTextSize(11.0f);
                linearLayout3.addView(textView4);
                linearLayout2.addView(linearLayout3);
                TextView textView5 = new TextView(this);
                textView5.setText(string);
                textView5.setTextColor(UiKit.C_E6F7FA);
                textView5.setTextSize(14.0f);
                textView5.setPadding(0, dp(10), 0, dp(10));
                linearLayout2.addView(textView5);
                LinearLayout linearLayout4 = new LinearLayout(this);
                linearLayout4.setOrientation(0);
                linearLayout4.setGravity(16);
                linearLayout4.setPadding(0, dp(6), 0, 0);
                TextView makeActionBtn = makeActionBtn(isLiked ? "❤️" : "🤍", likeCount + "", isLiked ? UiKit.C_FF2A48 : Color.parseColor(GRAY_SUB));
                makeActionBtn.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.HomeActivity$$ExternalSyntheticLambda8
                    @Override // android.view.View.OnClickListener
                    public final void onClick(View view) {
                        HomeActivity.this.m74x33020142(databaseHelper2, j, view);
                    }
                });
                linearLayout4.addView(makeActionBtn);
                LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(0, -2, 1.0f);
                TextView makeActionBtn2 = makeActionBtn("💬", commentCount + "", Color.parseColor(GRAY_SUB));
                makeActionBtn2.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.HomeActivity$$ExternalSyntheticLambda6
                    @Override // android.view.View.OnClickListener
                    public final void onClick(View view) {
                        HomeActivity.this.m75x3a673661(j, view);
                    }
                });
                linearLayout4.addView(makeActionBtn2, layoutParams3);
                TextView makeActionBtn3 = makeActionBtn("↗", "分享", Color.parseColor(GRAY_SUB));
                makeActionBtn3.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.HomeActivity$$ExternalSyntheticLambda13
                    @Override // android.view.View.OnClickListener
                    public final void onClick(View view) {
                        HomeActivity.this.m76x41cc6b80(string2, string, view);
                    }
                });
                linearLayout4.addView(makeActionBtn3, layoutParams3);
                linearLayout2.addView(linearLayout4);
                this.communityLayout.addView(linearLayout2);
                databaseHelper = databaseHelper2;
                it = it2;
                str = str2;
                moments = cursor;
                z = true;
                i = 1;
            }
            moments.close();
            i = 1;
        }
        if (z) {
            return;
        }
        this.communityLayout.addView(makeEmptyView("社区暂无动态\n快来发第一条帖子吧"));
    }

    /* renamed from: lambda$refreshCommunity$21$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m73x2b9ccc23(View view) {
        startActivity(new Intent(this, (Class<?>) PostMomentActivity.class));
    }

    /* renamed from: lambda$refreshCommunity$22$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m74x33020142(DatabaseHelper databaseHelper, long j, View view) {
        databaseHelper.toggleLike(j, this.currentAccount);
        refreshCommunity();
    }

    /* renamed from: lambda$refreshCommunity$23$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m75x3a673661(long j, View view) {
        showCommentDialog(j);
    }

    /* renamed from: lambda$refreshCommunity$24$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m76x41cc6b80(String str, String str2, View view) {
        Intent intent = new Intent("android.intent.action.SEND");
        intent.setType("text/plain");
        intent.putExtra("android.intent.extra.TEXT", str + ": " + str2 + "\n—来自 YUegChat");
        startActivity(Intent.createChooser(intent, "分享动态"));
    }

    private LinearLayout buildMomentPage() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        LinearLayout linearLayout2 = new LinearLayout(this);
        this.momentLayout = linearLayout2;
        linearLayout2.setOrientation(1);
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(this.momentLayout);
        linearLayout.addView(scrollView, new LinearLayout.LayoutParams(-1, -1));
        return linearLayout;
    }

    private void refreshMoments() {
        this.momentLayout.removeAllViews();
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setPadding(dp(16), dp(12), dp(16), dp(12));
        linearLayout.setGravity(16);
        TextView textView = new TextView(this);
        textView.setText("✨ 我的动态");
        textView.setTextColor(Color.parseColor(WHITE));
        textView.setTextSize(18.0f);
        textView.setTypeface(null, 1);
        linearLayout.addView(textView, new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView pluginEntry = new TextView(this);
        pluginEntry.setText("🧩 插件");
        pluginEntry.setTextColor(UiKit.accent(this));
        pluginEntry.setTextSize(14.0f);
        pluginEntry.setPadding(dp(12), dp(6), dp(12), dp(6));
        pluginEntry.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this,
                        com.yuegchat.app.plugins.PluginHubActivity.class));
            }
        });
        linearLayout.addView(pluginEntry);
        this.momentLayout.addView(linearLayout);
        Cursor moments = DatabaseHelper.getInstance(this).getMoments(this.currentAccount);
        boolean z = false;
        while (moments.moveToNext()) {
            moments.getLong(moments.getColumnIndex(DatabaseHelper.COL_MOMENT_ID));
            String string = moments.getString(moments.getColumnIndex("content"));
            long j = moments.getLong(moments.getColumnIndex(DatabaseHelper.COL_TIMESTAMP));
            LinearLayout linearLayout2 = new LinearLayout(this);
            linearLayout2.setOrientation(1);
            linearLayout2.setBackground(makeCardBg());
            linearLayout2.setPadding(dp(18), dp(14), dp(18), dp(14));
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
            layoutParams.setMargins(dp(14), dp(6), dp(14), dp(6));
            linearLayout2.setLayoutParams(layoutParams);
            TextView textView2 = new TextView(this);
            textView2.setText(string);
            textView2.setTextColor(UiKit.C_E6F7FA);
            textView2.setTextSize(14.0f);
            linearLayout2.addView(textView2);
            TextView textView3 = new TextView(this);
            textView3.setText(formatTime(j));
            textView3.setTextColor(Color.parseColor(GRAY_SUB));
            textView3.setTextSize(11.0f);
            textView3.setPadding(0, dp(8), 0, 0);
            linearLayout2.addView(textView3);
            this.momentLayout.addView(linearLayout2);
            z = true;
        }
        moments.close();
        if (z) {
            return;
        }
        this.momentLayout.addView(makeEmptyView("你还没有动态\n去社区发帖吧"));
    }

    private void refreshChatList() {
        Cursor lastMessages = null;
        try {
            this.chatListLayout.removeAllViews();
            // 本地群聊统一入口：群消息在 group_messages 表，这里给消息页一个可见入口
            LinearLayout groupEntry = new LinearLayout(this);
            groupEntry.setOrientation(LinearLayout.HORIZONTAL);
            groupEntry.setGravity(16);
            groupEntry.setBackgroundColor(UiKit.C_141A26);
            groupEntry.setPadding(dp(16), dp(14), dp(16), dp(14));
            TextView gi = new TextView(this);
            gi.setText("👥");
            gi.setTextSize(20.0f);
            gi.setPadding(0, 0, dp(12), 0);
            groupEntry.addView(gi);
            LinearLayout gt = new LinearLayout(this);
            gt.setOrientation(1);
            TextView gn = new TextView(this);
            gn.setText("本地群聊");
            gn.setTextColor(-1);
            gn.setTextSize(15.0f);
            gt.addView(gn);
            TextView gs = new TextView(this);
            int gc = 0;
            try { gc = DatabaseHelper.getInstance(this).getGroupCount(this.currentAccount); }
            catch (Throwable ignored) {}
            gs.setText(gc > 0 ? "已有 " + gc + " 个群 · 点击查看/创建/加入" : "创建群或按群号加入");
            gs.setTextColor(UiKit.C_7887A3);
            gs.setTextSize(12.0f);
            gt.addView(gs);
            groupEntry.addView(gt, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView ga = new TextView(this);
            ga.setText("›");
            ga.setTextColor(UiKit.accent(this));
            ga.setTextSize(20.0f);
            groupEntry.addView(ga);
            groupEntry.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new Intent(HomeActivity.this,
                            com.yuegchat.app.ui.GroupCenterActivity.class));
                }
            });
            UiKit.press(groupEntry);
            this.chatListLayout.addView(groupEntry);
            lastMessages = DatabaseHelper.getInstance(this).getLastMessages(this.currentAccount);
            if (lastMessages.getCount() == 0) {
                this.chatListLayout.addView(makeEmptyView("暂无聊天记录\n去添加好友开始聊天吧"));
            }
            while (lastMessages.moveToNext()) {
                String sender = lastMessages.getString(lastMessages.getColumnIndex(DatabaseHelper.COL_SENDER_ID));
                String peer = (sender != null && sender.equals(this.currentAccount))
                        ? lastMessages.getString(lastMessages.getColumnIndex(DatabaseHelper.COL_RECEIVER_ID)) : sender;
                String name = lastMessages.getString(lastMessages.getColumnIndex(DatabaseHelper.COL_USERNAME));
                String stored = lastMessages.getString(lastMessages.getColumnIndex("content"));
                long ts = lastMessages.getLong(lastMessages.getColumnIndex(DatabaseHelper.COL_TIMESTAMP));
                String preview = com.yuegchat.app.utils.MessageCodec.decode(stored, peer);
                if (preview.length() > 25) preview = preview.substring(0, 25) + "...";
                this.chatListLayout.addView(makeContactItem(
                        name == null || name.isEmpty() ? peer : name, preview, ts, peer));
            }
        } finally {
            if (lastMessages != null) try { lastMessages.close(); } catch (Throwable ignored) {}
        }
    }

    private void refreshFriendsList() {
        this.contactLayout.removeAllViews();
        Cursor friends = DatabaseHelper.getInstance(this).getFriends(this.currentAccount);
        if (friends.getCount() == 0) {
            LinearLayout linearLayout = new LinearLayout(this);
            linearLayout.setOrientation(1);
            linearLayout.setGravity(17);
            linearLayout.setPadding(0, 80, 0, 0);
            TextView textView = new TextView(this);
            textView.setText("暂无好友\n快去添加好友吧");
            textView.setTextColor(UiKit.C_66FFFFFF);
            textView.setTextSize(14.0f);
            textView.setGravity(17);
            linearLayout.addView(textView);
            TextView textView2 = new TextView(this);
            textView2.setText("＋ 添加好友");
            textView2.setTextColor(UiKit.C_0A0E17);
            textView2.setTextSize(15.0f);
            textView2.setTypeface(null, 1);
            textView2.setPadding(40, 18, 40, 18);
            textView2.setBackground(makeGradient());
            textView2.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.HomeActivity$$ExternalSyntheticLambda2
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    HomeActivity.this.m77x2a11f509(view);
                }
            });
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
            layoutParams.topMargin = 24;
            linearLayout.addView(textView2, layoutParams);
            this.contactLayout.addView(linearLayout);
        }
        while (friends.moveToNext()) {
            String string = friends.getString(friends.getColumnIndex(DatabaseHelper.COL_FRIEND_ID));
            String string2 = friends.getString(friends.getColumnIndex(DatabaseHelper.COL_USERNAME));
            String string3 = friends.getString(friends.getColumnIndex(DatabaseHelper.COL_SIGNATURE));
            if (string3 == null || string3.isEmpty()) {
                string3 = "这个人很懒，什么都没写";
            }
            this.contactLayout.addView(makeContactItem(string2, string3, 0L, string));
        }
        friends.close();
    }

    /* renamed from: lambda$refreshFriendsList$25$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m77x2a11f509(View view) {
        startActivity(new Intent(this, (Class<?>) AddFriendActivity.class));
    }

    private LinearLayout makeContactItem(final String str, String str2, long j, final String str3) {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setPadding(20, 16, 20, 16);
        linearLayout.setGravity(16);
        linearLayout.setBackgroundColor(UiKit.C_141A26);
        linearLayout.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.HomeActivity$$ExternalSyntheticLambda12
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                HomeActivity.this.m71xaf72ed5b(str3, str, view);
            }
        });
        View makeSimpleAvatar = makeSimpleAvatar(48);
        linearLayout.addView(makeSimpleAvatar);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.rightMargin = 16;
        makeSimpleAvatar.setLayoutParams(layoutParams);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextColor(-1);
        textView.setTextSize(15.0f);
        textView.setTypeface(null, 1);
        linearLayout2.addView(textView);
        TextView textView2 = new TextView(this);
        textView2.setText(str2);
        textView2.setTextColor(UiKit.C_66FFFFFF);
        textView2.setTextSize(12.0f);
        textView2.setSingleLine(true);
        linearLayout2.addView(textView2);
        linearLayout.addView(linearLayout2, new LinearLayout.LayoutParams(0, -2, 1.0f));
        if (j > 0) {
            TextView textView3 = new TextView(this);
            textView3.setText(formatTime(j));
            textView3.setTextColor(UiKit.C_44FFFFFF);
            textView3.setTextSize(11.0f);
            linearLayout.addView(textView3);
        }
        return linearLayout;
    }

    /* renamed from: lambda$makeContactItem$26$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m71xaf72ed5b(String str, String str2, View view) {
        Intent intent = new Intent(this, (Class<?>) ChatActivity.class);
        intent.putExtra(DatabaseHelper.COL_FRIEND_ID, str);
        intent.putExtra(DatabaseHelper.COL_FRIEND_NAME, str2);
        startActivity(intent);
    }

    private TextView makeActionBtn(String str, String str2, int i) {
        TextView textView = new TextView(this);
        textView.setText(str + " " + str2);
        textView.setTextColor(i);
        textView.setTextSize(12.0f);
        textView.setPadding(dp(6), dp(4), dp(6), dp(4));
        return textView;
    }

    private void showCommentDialog(final long j) {
        final DatabaseHelper databaseHelper = DatabaseHelper.getInstance(this);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(dp(10), dp(10), dp(10), dp(10));
        Cursor comments = databaseHelper.getComments(j);
        while (comments.moveToNext()) {
            String string = comments.getString(comments.getColumnIndex(DatabaseHelper.COL_USERNAME));
            String string2 = comments.getString(comments.getColumnIndex("content"));
            TextView textView = new TextView(this);
            textView.setText(string + ": " + string2);
            textView.setTextColor(UiKit.C_E6F7FA);
            textView.setTextSize(13.0f);
            textView.setPadding(0, 0, 0, dp(6));
            linearLayout.addView(textView);
        }
        comments.close();
        final EditText editText = new EditText(this);
        editText.setHint("写评论...");
        editText.setHintTextColor(Color.parseColor(GRAY_SUB));
        editText.setTextColor(-1);
        editText.setSingleLine(true);
        linearLayout.addView(editText);
        new AlertDialog.Builder(this).setTitle("💬 评论").setView(linearLayout).setPositiveButton("发送", new DialogInterface.OnClickListener() { // from class: com.yuegchat.app.activities.HomeActivity$$ExternalSyntheticLambda0
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i) {
                HomeActivity.this.m80x9683a3f(editText, databaseHelper, j, dialogInterface, i);
            }
        }).setNegativeButton("关闭", (DialogInterface.OnClickListener) null).show();
    }

    /* renamed from: lambda$showCommentDialog$27$com-yuegchat-app-activities-HomeActivity, reason: not valid java name */
    public /* synthetic */ void m80x9683a3f(EditText editText, DatabaseHelper databaseHelper, long j, DialogInterface dialogInterface, int i) {
        String trim = editText.getText().toString().trim();
        if (trim.isEmpty()) {
            return;
        }
        databaseHelper.addComment(j, this.currentAccount, trim);
        refreshCommunity();
    }

    private View makeSimpleAvatar(int i) {
        android.graphics.Bitmap bmp = com.yuegchat.app.utils.ProfileStore.avatarBitmap(
                com.yuegchat.app.utils.ProfileStore.get(this, this.currentAccount).avatar, 512);
        if (bmp != null) {
            ImageView iv = new ImageView(this);
            iv.setLayoutParams(new LinearLayout.LayoutParams(i, i));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(bmp);
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                iv.setClipToOutline(true);
                iv.setOutlineProvider(new android.view.ViewOutlineProvider() {
                    @Override public void getOutline(View v, android.graphics.Outline o) {
                        o.setOval(0, 0, v.getWidth(), v.getHeight());
                    }
                });
            }
            return iv;
        }
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setLayoutParams(new LinearLayout.LayoutParams(i, i));
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColors(new int[]{UiKit.accent(this), Color.parseColor(CYAN_BLUE)});
        gradientDrawable.setShape(1);
        linearLayout.setBackground(gradientDrawable);
        linearLayout.setGravity(17);
        TextView textView = new TextView(this);
        textView.setText("👤");
        textView.setTextSize(i * 0.35f);
        textView.setGravity(17);
        linearLayout.addView(textView);
        return linearLayout;
    }

    private TextView makeEmptyView(String str) {
        TextView textView = new TextView(this);
        textView.setText("◇  " + str.replace("\n", "\n      "));
        textView.setTextColor(UiKit.C_B3FFFFFF);
        textView.setTextSize(14.0f);
        textView.setGravity(17);
        textView.setLineSpacing(UiKit.dp(this, 4), 1.0f);
        textView.setPadding(UiKit.dp(this, 24), 80, UiKit.dp(this, 24), 0);
        return textView;
    }

    private Drawable makeGradient() {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColors(new int[]{UiKit.C_00E5FF, UiKit.C_7C4DFF});
        gradientDrawable.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        gradientDrawable.setCornerRadius(28.0f);
        return gradientDrawable;
    }

    private Drawable makeCardBg() {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(UiKit.C_1C2333);
        gradientDrawable.setCornerRadius(16.0f);
        gradientDrawable.setStroke(1, UiKit.C_2200E5FF);
        return gradientDrawable;
    }

    private String formatTime(long j) {
        long currentTimeMillis = System.currentTimeMillis() - j;
        if (currentTimeMillis < 60000) {
            return "刚刚";
        }
        if (currentTimeMillis < 3600000) {
            return (currentTimeMillis / 60000) + "分钟前";
        }
        if (currentTimeMillis < 86400000) {
            return (currentTimeMillis / 3600000) + "小时前";
        }
        if (currentTimeMillis < 604800000) {
            return (currentTimeMillis / 86400000) + "天前";
        }
        return new SimpleDateFormat("MM/dd", Locale.getDefault()).format(new Date(j));
    }

    private int dp(int i) {
        return (int) (i * getResources().getDisplayMetrics().density);
    }
}
