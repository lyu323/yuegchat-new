package com.yuegchat.app.activities;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import com.yuegchat.app.database.DatabaseHelper;
import com.yuegchat.app.ui.UiKit;
import com.yuegchat.app.utils.CryptoUtils;
import com.yuegchat.app.utils.SessionManager;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class ChatActivity extends AppCompatActivity {
    private String currentAccount;
    private String friendAvatar;
    private String friendId;
    private String friendName;
    private EditText input;
    private LinearLayout msgLayout;
    private ScrollView scrollView;
    private Handler refreshHandler = new Handler();
    private int myBubbleColor = UiKit.C_00E5FF;
    private int myTextColor = UiKit.C_0A0E17;
    private int friendBubbleColor = UiKit.C_2A2F3D;
    private int friendTextColor = -1;

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, androidx.core.app.ComponentActivity, android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        UiKit.applyImmersive(this);
        this.currentAccount = SessionManager.getInstance(this).getAccountId();
        this.friendId = getIntent().getStringExtra(DatabaseHelper.COL_FRIEND_ID);
        this.friendName = getIntent().getStringExtra(DatabaseHelper.COL_FRIEND_NAME);
        if (this.friendId == null) {
            finish();
            return;
        }
        loadFriendInfo();
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setBackgroundColor(UiKit.C_0A0E17);
        setContentView(linearLayout);
        buildHeader(linearLayout);
        this.scrollView = new ScrollView(this);
        LinearLayout linearLayout2 = new LinearLayout(this);
        this.msgLayout = linearLayout2;
        linearLayout2.setOrientation(1);
        this.msgLayout.setPadding(dp(12), dp(10), dp(12), dp(10));
        this.scrollView.addView(this.msgLayout);
        linearLayout.addView(this.scrollView, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        buildInputBar(linearLayout);
        loadMessages();
        this.refreshHandler.postDelayed(new Runnable() { // from class: com.yuegchat.app.activities.ChatActivity.1
            @Override // java.lang.Runnable
            public void run() {
                ChatActivity.this.loadMessages();
                ChatActivity.this.refreshHandler.postDelayed(this, 3000L);
            }
        }, 3000L);
    }

    private void buildHeader(LinearLayout linearLayout) {
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setPadding(dp(12), dp(36), dp(12), dp(10));
        linearLayout2.setGravity(16);
        linearLayout2.setBackgroundColor(UiKit.C_141A26);
        TextView textView = new TextView(this);
        textView.setText("←");
        textView.setTextColor(UiKit.C_00E5FF);
        textView.setTextSize(22.0f);
        textView.setPadding(dp(8), 0, dp(12), 0);
        textView.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.ChatActivity$$ExternalSyntheticLambda4
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                ChatActivity.this.m41lambda$buildHeader$0$comyuegchatappactivitiesChatActivity(view);
            }
        });
        linearLayout2.addView(textView);
        View makeAvatar = makeAvatar(dp(38), this.friendId);
        makeAvatar.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.ChatActivity$$ExternalSyntheticLambda5
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                ChatActivity.this.m42lambda$buildHeader$1$comyuegchatappactivitiesChatActivity(view);
            }
        });
        linearLayout2.addView(makeAvatar);
        LinearLayout linearLayout3 = new LinearLayout(this);
        linearLayout3.setOrientation(1);
        linearLayout3.setPadding(dp(10), 0, 0, 0);
        TextView textView2 = new TextView(this);
        String str = this.friendName;
        if (str == null) {
            str = this.friendId;
        }
        textView2.setText(str);
        textView2.setTextColor(-1);
        textView2.setTextSize(15.0f);
        textView2.setTypeface(null, 1);
        linearLayout3.addView(textView2);
        TextView textView3 = new TextView(this);
        textView3.setText("在线");
        textView3.setTextColor(UiKit.C_00E676);
        textView3.setTextSize(11.0f);
        linearLayout3.addView(textView3);
        linearLayout2.addView(linearLayout3, new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView textView4 = new TextView(this);
        textView4.setText("📞");
        textView4.setTextSize(20.0f);
        textView4.setPadding(dp(8), 0, dp(4), 0);
        textView4.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.ChatActivity$$ExternalSyntheticLambda6
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                ChatActivity.this.m43lambda$buildHeader$2$comyuegchatappactivitiesChatActivity(view);
            }
        });
        linearLayout2.addView(textView4);
        TextView textView5 = new TextView(this);
        textView5.setText("📹");
        textView5.setTextSize(20.0f);
        textView5.setPadding(dp(4), 0, dp(4), 0);
        textView5.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.ChatActivity$$ExternalSyntheticLambda7
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                ChatActivity.this.m44lambda$buildHeader$3$comyuegchatappactivitiesChatActivity(view);
            }
        });
        linearLayout2.addView(textView5);
        TextView more = new TextView(this);
        more.setText("⋮");
        more.setTextSize(22.0f);
        more.setTextColor(UiKit.accent(this));
        more.setPadding(dp(6), 0, dp(4), 0);
        more.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showChatMenu(); }
        });
        linearLayout2.addView(more);
        linearLayout.addView(linearLayout2);
    }

    /* renamed from: lambda$buildHeader$0$com-yuegchat-app-activities-ChatActivity, reason: not valid java name */
    public /* synthetic */ void m41lambda$buildHeader$0$comyuegchatappactivitiesChatActivity(View view) {
        finish();
    }

    /* renamed from: lambda$buildHeader$1$com-yuegchat-app-activities-ChatActivity, reason: not valid java name */
    public /* synthetic */ void m42lambda$buildHeader$1$comyuegchatappactivitiesChatActivity(View view) {
        showFriendProfile();
    }

    /* renamed from: lambda$buildHeader$2$com-yuegchat-app-activities-ChatActivity, reason: not valid java name */
    public /* synthetic */ void m43lambda$buildHeader$2$comyuegchatappactivitiesChatActivity(View view) {
        new android.app.AlertDialog.Builder(this).setTitle("语音通话")
                .setMessage("本地版没有通话信令后端，语音通话不可用。\n同一 Wi-Fi 或蓝牙下可用「近场通信」发消息。")
                .setPositiveButton("去近场通信", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        startActivity(new Intent(ChatActivity.this, com.yuegchat.app.ui.NearbyActivity.class));
                    }
                }).setNegativeButton("关闭", null).show();
    }

    /* renamed from: lambda$buildHeader$3$com-yuegchat-app-activities-ChatActivity, reason: not valid java name */
    public /* synthetic */ void m44lambda$buildHeader$3$comyuegchatappactivitiesChatActivity(View view) {
        new android.app.AlertDialog.Builder(this).setTitle("视频通话")
                .setMessage("本地版没有通话信令后端，视频通话不可用。\n同一 Wi-Fi 或蓝牙下可用「近场通信」发消息。")
                .setPositiveButton("去近场通信", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        startActivity(new Intent(ChatActivity.this, com.yuegchat.app.ui.NearbyActivity.class));
                    }
                }).setNegativeButton("关闭", null).show();
    }

    private void buildInputBar(LinearLayout linearLayout) {
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setBackgroundColor(UiKit.CARD_3);
        linearLayout2.setPadding(dp(10), dp(10), dp(10), dp(22));
        linearLayout2.setGravity(16);
        TextView textView = new TextView(this);
        textView.setText("📎");
        textView.setTextSize(22.0f);
        textView.setPadding(dp(8), 0, dp(8), 0);
        textView.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.ChatActivity$$ExternalSyntheticLambda8
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                ChatActivity.this.m45lambda$buildInputBar$4$comyuegchatappactivitiesChatActivity(view);
            }
        });
        linearLayout2.addView(textView);
        TextView pluginBtn = new TextView(this);
        pluginBtn.setText("🧩");
        pluginBtn.setTextSize(20.0f);
        pluginBtn.setPadding(dp(8), 0, dp(8), 0);
        pluginBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showPluginMenu(); }
        });
        linearLayout2.addView(pluginBtn);
        EditText editText = new EditText(this);
        this.input = editText;
        editText.setHint("输入消息...");
        this.input.setHintTextColor(UiKit.C_44FFFFFF);
        this.input.setTextColor(-1);
        this.input.setBackground(UiKit.round(UiKit.CARD_2, 20, this));
        this.input.setPadding(dp(16), dp(12), dp(16), dp(12));
        this.input.setSingleLine(true);
        this.input.setTextSize(14.0f);
        this.input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEND
                        || (event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER)) {
                    ChatActivity.this.sendMessage();
                    return true;
                }
                return false;
            }
        });
        linearLayout2.addView(this.input, new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView textView2 = new TextView(this);
        textView2.setText("发送");
        textView2.setTextColor(UiKit.BG_DEEP);
        textView2.setTextSize(14.0f);
        textView2.setPadding(dp(16), dp(10), dp(16), dp(10));
        textView2.setBackground(UiKit.gradient(UiKit.CYAN, UiKit.BLUE, 18, this));
        textView2.setTypeface(null, 1);
        textView2.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.ChatActivity$$ExternalSyntheticLambda9
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                ChatActivity.this.m46lambda$buildInputBar$5$comyuegchatappactivitiesChatActivity(view);
            }
        });
        linearLayout2.addView(textView2);
        linearLayout.addView(linearLayout2);
    }

    /** 聊天页插件菜单：已启用插件点一下立即执行，可把文本插回输入框 */
    private void showPluginMenu() {
        final java.util.List<com.yuegchat.app.plugins.PluginInfo> all =
                com.yuegchat.app.plugins.PluginActions.enabled(this);
        if (all.isEmpty()) {
            new android.app.AlertDialog.Builder(this).setTitle("聊天插件")
                    .setMessage("还没有已启用的插件。\n到「终端工具箱 → 插件市场」安装后即可在这里使用。")
                    .setPositiveButton("去插件市场", new android.content.DialogInterface.OnClickListener() {
                        @Override public void onClick(android.content.DialogInterface d, int w) {
                            startActivity(new Intent(ChatActivity.this,
                                    com.yuegchat.app.plugins.PluginMarketActivity.class));
                        }
                    }).setNegativeButton("取消", null).show();
            return;
        }
        java.util.Collections.sort(all, new java.util.Comparator<com.yuegchat.app.plugins.PluginInfo>() {
            @Override public int compare(com.yuegchat.app.plugins.PluginInfo a, com.yuegchat.app.plugins.PluginInfo b) {
                String sa = com.yuegchat.app.plugins.PluginChannels.scene(a.id);
                String sb = com.yuegchat.app.plugins.PluginChannels.scene(b.id);
                return ("聊天".equals(sa) ? 0 : 1) - ("聊天".equals(sb) ? 0 : 1);
            }
        });
        CharSequence[] items = new CharSequence[all.size()];
        for (int i = 0; i < all.size(); i++) {
            com.yuegchat.app.plugins.PluginInfo p = all.get(i);
            items[i] = "[" + com.yuegchat.app.plugins.PluginChannels.scene(p.id) + "] " + p.name;
        }
        new android.app.AlertDialog.Builder(this).setTitle("插件快捷动作")
                .setItems(items, new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        final com.yuegchat.app.plugins.PluginInfo p = all.get(w);
                        String cur = input == null ? "" : input.getText().toString();
                        com.yuegchat.app.plugins.PluginActions.Result r =
                                com.yuegchat.app.plugins.PluginActions.run(ChatActivity.this, p.id, cur);
                        if (r.insert != null && !r.insert.isEmpty() && input != null)
                            input.setText(r.insert);
                        if (r.toast != null && !r.toast.isEmpty()) UiKit.toast(ChatActivity.this, r.toast);
                        if (r.message != null && !r.message.isEmpty())
                            new android.app.AlertDialog.Builder(ChatActivity.this).setTitle(p.name)
                                    .setMessage(r.message).setPositiveButton("关闭", null).show();
                    }
                }).show();
    }

    /* renamed from: lambda$buildInputBar$4$com-yuegchat-app-activities-ChatActivity, reason: not valid java name */
    public /* synthetic */ void m45lambda$buildInputBar$4$comyuegchatappactivitiesChatActivity(View view) {
        sendImageOrFile();
    }

    /* renamed from: lambda$buildInputBar$5$com-yuegchat-app-activities-ChatActivity, reason: not valid java name */
    public /* synthetic */ void m46lambda$buildInputBar$5$comyuegchatappactivitiesChatActivity(View view) {
        sendMessage();
    }

    private void loadFriendInfo() {
        Cursor userByAccount = DatabaseHelper.getInstance(this).getUserByAccount(this.friendId);
        if (userByAccount.moveToFirst()) {
            this.friendName = userByAccount.getString(userByAccount.getColumnIndex(DatabaseHelper.COL_USERNAME));
            this.friendAvatar = userByAccount.getString(userByAccount.getColumnIndex(DatabaseHelper.COL_AVATAR_PATH));
        }
        userByAccount.close();
    }

    @Override // androidx.appcompat.app.AppCompatActivity, androidx.fragment.app.FragmentActivity, android.app.Activity
    protected void onDestroy() {
        super.onDestroy();
        this.refreshHandler.removeCallbacksAndMessages(null);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void loadMessages() {
        // 3 秒轮询、收发消息、Activity 返回都会调这里；整体保护避免单条坏数据让整个 App 闪退
        if (isFinishing() || msgLayout == null || scrollView == null) return;
        if (android.os.Build.VERSION.SDK_INT >= 17 && isDestroyed()) return;
        Cursor messages = null;
        try {
            msgLayout.removeAllViews();
            messages = DatabaseHelper.getInstance(this).getMessages(this.currentAccount, this.friendId);
            String lastDate = "";
            while (messages.moveToNext()) {
                String sender = messages.getString(messages.getColumnIndex(DatabaseHelper.COL_SENDER_ID));
                String stored = messages.getString(messages.getColumnIndex("content"));
                long ts = messages.getLong(messages.getColumnIndex(DatabaseHelper.COL_TIMESTAMP));
                String date = new SimpleDateFormat("MM月dd日", Locale.getDefault()).format(new Date(ts));
                if (!date.equals(lastDate)) { addDateDivider(date); lastDate = date; }
                boolean mine = sender != null && sender.equals(this.currentAccount);
                // 兼容历史明文与加密消息：解密失败不再一律显示「🔒 加密消息」
                String text = com.yuegchat.app.utils.MessageCodec.decode(stored);
                if (text.startsWith("[图片]")) addImageBubble(mine, "📷 图片", ts);
                else if (text.startsWith("[文件]")) addFileBubble(mine, "📁 文件", ts);
                else addBubble(mine, text, ts);
            }
        } catch (Throwable t) {
            android.util.Log.e("YUegChat", "ChatActivity.loadMessages", t);
            try { if (msgLayout != null) msgLayout.addView(
                    UiKit.text(this, "消息加载异常，可下拉重试", 12, UiKit.TEXT_MUTED)); }
            catch (Throwable ignored) {}
        } finally {
            if (messages != null) try { messages.close(); } catch (Throwable ignored) {}
        }
        this.scrollView.post(new Runnable() {
            @Override public void run() {
                ChatActivity.this.m47lambda$loadMessages$6$comyuegchatappactivitiesChatActivity();
            }
        });
    }

    /* renamed from: lambda$loadMessages$6$com-yuegchat-app-activities-ChatActivity, reason: not valid java name */
    public /* synthetic */ void m47lambda$loadMessages$6$comyuegchatappactivitiesChatActivity() {
        this.scrollView.fullScroll(130);
    }

    private void addDateDivider(String str) {
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextColor(UiKit.C_44FFFFFF);
        textView.setTextSize(11.0f);
        textView.setGravity(17);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.topMargin = dp(12);
        layoutParams.bottomMargin = dp(8);
        this.msgLayout.addView(textView, layoutParams);
    }

    private void addBubble(boolean z, String str, long j) {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        int i = GravityCompat.END;
        linearLayout.setGravity(z ? GravityCompat.END : GravityCompat.START);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.bottomMargin = dp(8);
        linearLayout.setLayoutParams(layoutParams);
        if (!z) {
            View makeAvatar = makeAvatar(dp(32), this.friendId);
            LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-2, -2);
            layoutParams2.rightMargin = dp(8);
            layoutParams2.gravity = 48;
            linearLayout.addView(makeAvatar, layoutParams2);
        }
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextColor(z ? this.myTextColor : this.friendTextColor);
        textView.setTextSize(14.0f);
        textView.setPadding(dp(14), dp(10), dp(14), dp(10));
        textView.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.6d));
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(z ? this.myBubbleColor : this.friendBubbleColor);
        gradientDrawable.setCornerRadius(dp(16));
        textView.setBackground(gradientDrawable);
        linearLayout2.addView(textView);
        TextView textView2 = new TextView(this);
        textView2.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(j)));
        textView2.setTextColor(UiKit.C_44FFFFFF);
        textView2.setTextSize(10.0f);
        if (!z) {
            i = GravityCompat.START;
        }
        textView2.setGravity(i);
        textView2.setPadding(0, dp(2), 0, 0);
        linearLayout2.addView(textView2);
        linearLayout.addView(linearLayout2);
        if (z) {
            View makeAvatar2 = makeAvatar(dp(32), this.currentAccount);
            LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(-2, -2);
            layoutParams3.leftMargin = dp(8);
            layoutParams3.gravity = 48;
            linearLayout.addView(makeAvatar2, layoutParams3);
        }
        this.msgLayout.addView(linearLayout);
    }

    private void addImageBubble(boolean z, String str, long j) {
        addMediaBubble(z, str, UiKit.C_7C4DFF, j);
    }

    private void addFileBubble(boolean z, String str, long j) {
        addMediaBubble(z, str, UiKit.C_FF9100, j);
    }

    private void addMediaBubble(boolean z, String str, int i, long j) {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(z ? GravityCompat.END : GravityCompat.START);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.bottomMargin = dp(8);
        linearLayout.setLayoutParams(layoutParams);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setPadding(dp(12), dp(10), dp(14), dp(10));
        linearLayout2.setGravity(16);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(z ? this.myBubbleColor : this.friendBubbleColor);
        gradientDrawable.setCornerRadius(dp(16));
        gradientDrawable.setStroke(1, i);
        linearLayout2.setBackground(gradientDrawable);
        TextView textView = new TextView(this);
        textView.setText(str.substring(0, 2));
        textView.setTextSize(22.0f);
        linearLayout2.addView(textView);
        TextView textView2 = new TextView(this);
        textView2.setText(str.substring(3));
        textView2.setTextColor(z ? this.myTextColor : this.friendTextColor);
        textView2.setTextSize(13.0f);
        textView2.setPadding(dp(6), 0, 0, 0);
        linearLayout2.addView(textView2);
        linearLayout.addView(linearLayout2);
        this.msgLayout.addView(linearLayout);
    }

    private void sendMessage() {
        String trim = this.input.getText().toString().trim();
        if (trim.isEmpty()) {
            return;
        }
        try {
            DatabaseHelper.getInstance(this).insertMessage(this.currentAccount, this.friendId,
                    com.yuegchat.app.utils.MessageCodec.encode(trim), System.currentTimeMillis(), 1);
            this.input.setText("");
            loadMessages();
        } catch (Exception unused) {
            Toast.makeText(this, "加密失败", 0).show();
        }
    }

    private void sendImageOrFile() {
        new AlertDialog.Builder(this).setTitle("发送").setItems(new String[]{"📷 发送图片", "📁 发送文件", "取消"}, new DialogInterface.OnClickListener() { // from class: com.yuegchat.app.activities.ChatActivity$$ExternalSyntheticLambda0
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i) {
                ChatActivity.this.m48x2ebd78c(dialogInterface, i);
            }
        }).show();
    }

    /* renamed from: lambda$sendImageOrFile$7$com-yuegchat-app-activities-ChatActivity, reason: not valid java name */
    public /* synthetic */ void m48x2ebd78c(DialogInterface dialogInterface, int i) {
        if (i == 0) {
            startActivityForResult(new Intent("android.intent.action.PICK", MediaStore.Images.Media.EXTERNAL_CONTENT_URI), 100);
        } else if (i == 1) {
            Intent intent = new Intent("android.intent.action.GET_CONTENT");
            intent.setType("*/*");
            startActivityForResult(intent, ItemTouchHelper.Callback.DEFAULT_DRAG_ANIMATION_DURATION);
        }
    }

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, android.app.Activity
    protected void onActivityResult(int i, int i2, Intent intent) {
        super.onActivityResult(i, i2, intent);
        if (i2 != -1 || intent == null || intent.getData() == null) {
            return;
        }
        try {
            DatabaseHelper.getInstance(this).insertMessage(this.currentAccount, this.friendId,
                    com.yuegchat.app.utils.MessageCodec.encode(i == 100 ? "[图片]" : "[文件]"), System.currentTimeMillis(), 1);
            loadMessages();
        } catch (Exception unused) {
            Toast.makeText(this, "发送失败", 0).show();
        }
    }

    /** 会话管理：清空当前会话 / 查看对方资料 */
    private void showChatMenu() {
        new AlertDialog.Builder(this).setTitle("会话管理")
                .setItems(new String[]{"🧹 清空当前会话", "👤 查看对方资料"},
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                if (w == 0) confirmClear(); else showFriendProfile();
                            }
                        }).setNegativeButton("取消", null).show();
    }

    private void confirmClear() {
        new AlertDialog.Builder(this).setTitle("清空当前会话")
                .setMessage("只删除与 " + (friendName == null ? friendId : friendName)
                        + " 的本地聊天记录，不影响好友关系，不可恢复。")
                .setPositiveButton("确认清空", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        try {
                            DatabaseHelper.getInstance(ChatActivity.this).getWritableDatabase().delete(
                                    DatabaseHelper.TABLE_MESSAGES,
                                    "(sender_id=? AND receiver_id=?) OR (sender_id=? AND receiver_id=?)",
                                    new String[]{currentAccount, friendId, friendId, currentAccount});
                            loadMessages();
                            UiKit.toast(ChatActivity.this, "会话已清空");
                        } catch (Throwable t) { UiKit.toast(ChatActivity.this, "清空失败"); }
                    }
                }).setNegativeButton("取消", null).show();
    }

    private void showFriendProfile() {
        String str;
        Cursor userByAccount = DatabaseHelper.getInstance(this).getUserByAccount(this.friendId);
        String str2 = this.friendId;
        String str3 = "";
        if (userByAccount.moveToFirst()) {
            str2 = userByAccount.getString(userByAccount.getColumnIndex(DatabaseHelper.COL_USERNAME));
            str3 = userByAccount.getString(userByAccount.getColumnIndex(DatabaseHelper.COL_SIGNATURE));
            str = userByAccount.getString(userByAccount.getColumnIndex("email"));
        } else {
            str = "";
        }
        userByAccount.close();
        boolean z = getSharedPreferences("privacy_" + this.friendId, 0).getBoolean("show_email", false);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setGravity(17);
        linearLayout.setPadding(dp(30), dp(24), dp(30), dp(16));
        linearLayout.setBackgroundColor(UiKit.C_141A26);
        View makeAvatar = makeAvatar(dp(90), this.friendId);
        makeAvatar.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.ChatActivity$$ExternalSyntheticLambda10
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                ChatActivity.this.m50xe787dd4f(view);
            }
        });
        linearLayout.addView(makeAvatar);
        TextView textView = new TextView(this);
        textView.setText(str2);
        textView.setTextColor(-1);
        textView.setTextSize(18.0f);
        textView.setTypeface(null, 1);
        textView.setPadding(0, dp(12), 0, 0);
        linearLayout.addView(textView);
        TextView textView2 = new TextView(this);
        textView2.setText("账号: " + this.friendId);
        textView2.setTextColor(UiKit.C_66FFFFFF);
        textView2.setTextSize(12.0f);
        linearLayout.addView(textView2);
        if (!str3.isEmpty()) {
            TextView textView3 = new TextView(this);
            textView3.setText("「" + str3 + "」");
            textView3.setTextColor(UiKit.C_B3FFFFFF);
            textView3.setTextSize(14.0f);
            textView3.setPadding(0, dp(8), 0, 0);
            textView3.setGravity(17);
            linearLayout.addView(textView3);
        }
        if (z && !str.isEmpty()) {
            TextView textView4 = new TextView(this);
            textView4.setText("📧 " + str);
            textView4.setTextColor(UiKit.C_66FFFFFF);
            textView4.setTextSize(11.0f);
            textView4.setPadding(0, dp(8), 0, 0);
            linearLayout.addView(textView4);
        } else if (!z) {
            TextView textView5 = new TextView(this);
            textView5.setText("🔒 该用户隐藏了邮箱");
            textView5.setTextColor(UiKit.C_44FFFFFF);
            textView5.setTextSize(11.0f);
            textView5.setPadding(0, dp(4), 0, 0);
            linearLayout.addView(textView5);
        }
        final String finalStr2 = str2;
        new AlertDialog.Builder(this).setView(linearLayout).setPositiveButton("发消息", (DialogInterface.OnClickListener) null).setNeutralButton("🗑 删除好友", new DialogInterface.OnClickListener() { // from class: com.yuegchat.app.activities.ChatActivity$$ExternalSyntheticLambda3
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i) {
                ChatActivity.this.m49x680a3bc2(finalStr2, dialogInterface, i);
            }
        }).setNegativeButton("关闭", (DialogInterface.OnClickListener) null).show();
    }

    /* renamed from: lambda$showFriendProfile$8$com-yuegchat-app-activities-ChatActivity, reason: not valid java name */
    public /* synthetic */ void m50xe787dd4f(View view) {
        showAvatarFullScreen(this.friendId);
    }

    /* renamed from: lambda$showFriendProfile$10$com-yuegchat-app-activities-ChatActivity, reason: not valid java name */
    public /* synthetic */ void m49x680a3bc2(String str, DialogInterface dialogInterface, int i) {
        new AlertDialog.Builder(this).setTitle("删除好友").setMessage("确定删除 " + str + " 吗？").setPositiveButton("删除", new DialogInterface.OnClickListener() { // from class: com.yuegchat.app.activities.ChatActivity$$ExternalSyntheticLambda2
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface2, int i2) {
                ChatActivity.this.m51xeeed126e(dialogInterface2, i2);
            }
        }).setNegativeButton("取消", (DialogInterface.OnClickListener) null).show();
    }

    /* renamed from: lambda$showFriendProfile$9$com-yuegchat-app-activities-ChatActivity, reason: not valid java name */
    public /* synthetic */ void m51xeeed126e(DialogInterface dialogInterface, int i) {
        DatabaseHelper.getInstance(this).deleteFriend(this.currentAccount, this.friendId);
        Toast.makeText(this, "已删除", 0).show();
        finish();
    }

    private void showAvatarFullScreen(String str) {
        new AlertDialog.Builder(this).setView(makeAvatar(dp(ItemTouchHelper.Callback.DEFAULT_SWIPE_ANIMATION_DURATION), str)).setPositiveButton("关闭", (DialogInterface.OnClickListener) null).create().show();
    }

    private View makeAvatar(int i, String str) {
        String str2;
        str2 = "";
        try {
            Cursor userByAccount = DatabaseHelper.getInstance(this).getUserByAccount(str);
            str2 = userByAccount.moveToFirst() ? userByAccount.getString(userByAccount.getColumnIndex(DatabaseHelper.COL_AVATAR_PATH)) : "";
            userByAccount.close();
        } catch (Exception unused) {
        }
        if (!str2.isEmpty()) {
            ImageView imageView = new ImageView(this);
            imageView.setLayoutParams(new LinearLayout.LayoutParams(i, i));
            imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            imageView.setClipToOutline(true);
            imageView.setOutlineProvider(new ViewOutlineProvider() { // from class: com.yuegchat.app.activities.ChatActivity.2
                @Override // android.view.ViewOutlineProvider
                public void getOutline(View view, Outline outline) {
                    outline.setOval(0, 0, view.getWidth(), view.getHeight());
                }
            });
            try {
                imageView.setImageURI(Uri.parse(str2));
            } catch (Exception unused2) {
            }
            return imageView;
        }
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setLayoutParams(new LinearLayout.LayoutParams(i, i));
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColors(new int[]{UiKit.C_00E5FF, UiKit.C_7C4DFF});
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

    private Drawable makeInputBg() {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(UiKit.C_1E2838);
        gradientDrawable.setCornerRadius(dp(20));
        return gradientDrawable;
    }

    private int dp(int i) {
        return (int) (i * getResources().getDisplayMetrics().density);
    }
}
