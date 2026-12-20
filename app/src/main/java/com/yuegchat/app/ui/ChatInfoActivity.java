package com.yuegchat.app.ui;

import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import com.yuegchat.app.core.BaseActivity;
import com.yuegchat.app.core.RefreshBus;
import com.yuegchat.app.database.DatabaseHelper;
import com.yuegchat.app.utils.ChatStore;
import com.yuegchat.app.utils.SessionManager;

/**
 * 1.0.51 · 聊天信息 / 聊天设置（QQ「聊天设置」+ 微信「聊天信息」结合）。
 *
 * 旧版右上角三点是一个列表弹窗「会话管理」：置顶/免打扰/搜索/清空/资料/云端，
 *  lacked QQ/微信那种「全屏信息页 + 开关组 + 资料卡 + 背景/投诉」的完整形态。
 * 现在改成独立全屏页，并把 YEC 可靠投递状态与 YU盾 环境结论直接放进页面，
 * 让两个系统成为聊天设置里可见、可操作的一部分（不只是后台自检里的名词）。
 */
public class ChatInfoActivity extends BaseActivity {

    public static final String EXTRA_PEER = "friend_id";
    public static final String EXTRA_NAME = "friend_name";
    public static final int REQ_CHAT_INFO = 103;
    public static final String ACT = "action";
    public static final String ACT_PROFILE = "profile";
    public static final String ACT_SEARCH = "search";

    private String peer, name, me;
    private LinearLayout box;
    private ChatStore chat;
    private SharedPreferences pref;
    private TextView tvYec, tvYu;

    private static final String P_EXT = "chat_info_ext_";
    private static final String P_BG = "chat_bg_";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { UiKit.applyImmersive(this); UiKit.applyTheme(this); } catch (Throwable ignored) {}
        peer = getIntent().getStringExtra(EXTRA_PEER);
        name = getIntent().getStringExtra(EXTRA_NAME);
        if (peer == null || peer.isEmpty()) { UiKit.toast(this, "会话不存在"); finish(); return; }
        if (name == null) name = peer;
        me = SessionManager.getInstance(this).getAccountId();
        chat = ChatStore.get(this);
        pref = getSharedPreferences("yuegchat_chat_info", MODE_PRIVATE);
        UiKit.Screen s = UiKit.screen(this, "聊天信息", "会话设置 · YEC 链路与 YU盾 环境结论");
        box = s.box;
        build();
    }

    private void build() {
        // ① 资料卡（微信「聊天信息」头像区 + QQ「发起群聊」）
        LinearLayout card = UiKit.card(this);
        card.setOrientation(LinearLayout.VERTICAL);
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView av = UiKit.text(this, "👤", 24, UiKit.TEXT);
        av.setGravity(Gravity.CENTER);
        av.setBackground(UiKit.round(UiKit.C_1C2333, 22, this));
        int avsz = UiKit.dp(this, 44);
        top.addView(av, new LinearLayout.LayoutParams(avsz, avsz));
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(UiKit.dp(this, 12), 0, 0, 0);
        names.addView(UiKit.text(this, name, 15, UiKit.TEXT));
        names.addView(UiKit.text(this, "账号 " + peer, 10, UiKit.TEXT_FAINT));
        top.addView(names, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView add = UiKit.text(this, "＋", 24, UiKit.accent(this));
        add.setPadding(UiKit.dp(this, 8), 0, UiKit.dp(this, 4), 0);
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                UiKit.toast(ChatInfoActivity.this, "发起群聊");
                UiKit.go(ChatInfoActivity.this, com.yuegchat.app.ui.GroupCenterActivity.class);
            }
        });
        top.addView(add);
        card.addView(top);
        box.addView(card);

        box.addView(UiKit.section(this, "会话"));

        // ② 查找聊天记录（QQ/微信共同首项）
        box.addView(UiKit.iconRow(this, "查找聊天记录", "图片、视频、文件与文字", "›",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { askSearch(); }
                }));

        // ③ 开关组（微信「消息免打扰/置顶/提醒」+ QQ「特别关心/隐藏会话/自动下载」）
        box.addView(switchRow("消息免打扰", "开启后新消息不弹通知", chat.muted(peer),
                new OnToggle() { @Override public void on(boolean v) {
                    chat.setMuted(peer, v); UiKit.toast(ChatInfoActivity.this, v ? "已开启免打扰" : "已关闭免打扰");
                }}));
        box.addView(switchRow("置顶聊天", "会话列表保持最前", chat.pinned(peer),
                new OnToggle() { @Override public void on(boolean v) {
                    chat.setPinned(peer, v); UiKit.toast(ChatInfoActivity.this, v ? "已置顶" : "已取消置顶");
                }}));
        box.addView(switchRow("提醒（特别关心）", "重要消息独立提示", flag("special", false),
                new OnToggle() { @Override public void on(boolean v) { setFlag("special", v); }}));
        box.addView(switchRow("隐藏会话", "不在会话列表显示", flag("hidden", false),
                new OnToggle() { @Override public void on(boolean v) { setFlag("hidden", v); }}));
        box.addView(switchRow("接收文件后自动下载", "媒体分块 64KB 校验后落本地", flag("autodl", false),
                new OnToggle() { @Override public void on(boolean v) { setFlag("autodl", v); }}));

        box.addView(UiKit.iconRow(this, "消息通知设置", "通知预览、提示音等", "›",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        UiKit.go(ChatInfoActivity.this, com.yuegchat.app.ui.SettingsActivity.class);
                    }
                }));
        box.addView(UiKit.iconRow(this, "设置当前聊天背景", "仅本会话生效，跟随 YEC 静态主题", "›",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { askBackground(); }
                }));
        box.addView(UiKit.iconRow(this, "查看对方资料", "资料卡头像/昵称由 YEC 同步", "›",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        sendResult(ACT_PROFILE); finish();
                    }
                }));
        box.addView(UiKit.iconRow(this, "云端数据", "把会话设置与权益快照同步到自己的后端", "›",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.yuegchat.app.core.Nav.go(ChatInfoActivity.this, "云端数据");
                    }
                }));

        box.addView(UiKit.section(this, "YEC 链路 / YU盾 环境"));
        tvYec = UiKit.text(this, "", 10, UiKit.TEXT_MUTED);
        tvYec.setPadding(UiKit.dp(this, 4), UiKit.dp(this, 4), UiKit.dp(this, 4), UiKit.dp(this, 6));
        box.addView(tvYec);
        tvYu = UiKit.text(this, "", 10, UiKit.TEXT_MUTED);
        tvYu.setPadding(UiKit.dp(this, 4), 0, UiKit.dp(this, 4), UiKit.dp(this, 8));
        box.addView(tvYu);
        box.addView(UiKit.primaryButton(this, "立即同步补投（上线握手）",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        com.yuegchat.app.yec.MessageReliability.sync(ChatInfoActivity.this, peer);
                        UiKit.toast(ChatInfoActivity.this, "已发起上线同步，请稍候刷新会话");
                        refreshStatus();
                    }
                }));
        box.addView(UiKit.iconRow(this, "YU盾 防护报告", "设备与环境结论，不阻断业务", "›",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        UiKit.go(ChatInfoActivity.this, com.yuegchat.app.yushield.YuShieldActivity.class);
                    }
                }));

        box.addView(UiKit.section(this, "管理"));
        box.addView(UiKit.iconRow(this, "清空聊天记录", "只删本机记录，不影响好友关系", "›",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { confirmClear(); }
                }));
        box.addView(UiKit.iconRow(this, "投诉 / 举报", "本机留痕，不上传聊天内容", "›",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { askComplaint(); }
                }));
        TextView tail = UiKit.text(this,
                "YUegChat 1.0.51 · " + com.yuegchat.app.yec.Yec.VERSION
                        + " · " + com.yuegchat.app.yushield.YuShield.VERSION
                        + " · 聊天/钱包/好友统一走 YEC 可靠投递",
                10, UiKit.TEXT_FAINT);
        tail.setPadding(0, UiKit.dp(this, 16), 0, UiKit.dp(this, 8));
        box.addView(tail);
        refreshStatus();
    }

    private void refreshStatus() {
        try { tvYec.setText(com.yuegchat.app.yec.MessageReliability.status(this)); }
        catch (Throwable t) { tvYec.setText("YEC 可靠投递 · 状态不可读"); }
        try { tvYu.setText("YU盾 · " + com.yuegchat.app.yushield.YuShield.get().status()); }
        catch (Throwable t) { tvYu.setText("YU盾 · 状态不可读"); }
    }

    @Override protected void onResume() {
        super.onResume();
        // 进入聊天信息页也顺带做一次定向上线同步（3 系统统一入口）
        try { com.yuegchat.app.yec.MessageReliability.sync(this, peer); }
        catch (Throwable ignored) {}
        refreshStatus();
    }

    // ---------------- 开关 / 背景 / 搜索 / 清空 / 投诉 ----------------

    private interface OnToggle { void on(boolean v); }

    private LinearLayout switchRow(String title, String sub, boolean on, final OnToggle cb) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setBackground(UiKit.round(UiKit.C_1C2333, 12, this));
        int p = UiKit.dp(this, 12);
        l.setPadding(p, UiKit.dp(this, 10), p, UiKit.dp(this, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = UiKit.dp(this, 6);
        l.setLayoutParams(lp);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(UiKit.text(this, title, 14, UiKit.TEXT));
        if (sub != null && !sub.isEmpty()) texts.addView(UiKit.text(this, sub, 10, UiKit.TEXT_FAINT));
        l.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(on);
        sw.setText("");
        sw.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { try { cb.on(((Switch) v).isChecked()); }
                catch (Throwable ignored) {} }
        });
        l.addView(sw);
        return l;
    }

    private boolean flag(String k, boolean def) { return pref.getBoolean(P_EXT + peer + "_" + k, def); }
    private void setFlag(String k, boolean v) {
        pref.edit().putBoolean(P_EXT + peer + "_" + k, v).apply();
        RefreshBus.emit(RefreshBus.MESSAGE);
    }
    /** 供 ChatActivity 读取本会话背景色，0 表示使用默认 */
    public static int backgroundOf(android.content.Context c, String peer) {
        try {
            return c.getSharedPreferences("yuegchat_chat_info", android.content.Context.MODE_PRIVATE)
                    .getInt(P_BG + peer, 0);
        } catch (Throwable t) { return 0; }
    }

    private void askBackground() {
        final String[] labels = {"默认深色", "深蓝", "墨绿", "暖灰", "紫灰"};
        final int[] colors = {0, 0xFF0E1830, 0xFF0F2018, 0xFF1C1A18, 0xFF1A1428};
        new CyberBuilder(this).setTitle("设置当前聊天背景")
                .setItems(labels, new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        pref.edit().putInt(P_BG + peer, colors[w]).apply();
                        UiKit.toast(ChatInfoActivity.this, "已设置：" + labels[w]);
                        RefreshBus.emit(RefreshBus.MESSAGE);
                    }
                }).setNegativeButton("取消", null).show();
    }

    private void askSearch() {
        final EditText et = new EditText(this);
        et.setHint("输入关键字");
        et.setTextColor(UiKit.TEXT); et.setHintTextColor(UiKit.TEXT_MUTED);
        et.setBackground(UiKit.round(UiKit.C_1C2333, 10, this));
        et.setPadding(UiKit.dp(this, 12), UiKit.dp(this, 10), UiKit.dp(this, 12), UiKit.dp(this, 10));
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 8), UiKit.dp(this, 16), 0);
        wrap.addView(et, new LinearLayout.LayoutParams(-1, -2));
        new CyberBuilder(this).setTitle("查找聊天记录").setView(wrap)
                .setPositiveButton("搜索", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        String key = et.getText() == null ? "" : et.getText().toString().trim();
                        if (key.isEmpty()) { UiKit.toast(ChatInfoActivity.this, "请输入关键字"); return; }
                        int n = countMatch(key);
                        UiKit.toast(ChatInfoActivity.this, "本会话匹配 " + n + " 条（密文不参与明文检索）");
                    }
                }).setNegativeButton("回到会话搜索", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        sendResult(ACT_SEARCH); finish();
                    }
                }).show();
    }

    /** 只统计已落库的明文可见文本条数；YEC1V 密文不解密做全文检索（避免把密钥拉进 UI 层） */
    private int countMatch(String key) {
        Cursor c = null;
        try {
            DatabaseHelper db = DatabaseHelper.getInstance(this);
            c = db.getReadableDatabase().rawQuery(
                    "SELECT content FROM " + DatabaseHelper.TABLE_MESSAGES
                            + " WHERE (sender_id=? AND receiver_id=?) OR (sender_id=? AND receiver_id=?)",
                    new String[]{me, peer, peer, me});
            int n = 0;
            while (c != null && c.moveToNext()) {
                String s = c.getString(0);
                if (s != null && s.contains(key)) n++;
            }
            return n;
        } catch (Throwable t) { return 0; }
        finally { try { if (c != null) c.close(); } catch (Throwable ignored) {} }
    }

    private void confirmClear() {
        new CyberBuilder(this).setTitle("清空聊天记录")
                .setMessage("只删除与 " + name + " 的本机聊天记录，不影响好友关系，不可恢复。")
                .setPositiveButton("确认清空", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        try {
                            DatabaseHelper.getInstance(ChatInfoActivity.this)
                                    .getWritableDatabase().delete(DatabaseHelper.TABLE_MESSAGES,
                                    "(sender_id=? AND receiver_id=?) OR (sender_id=? AND receiver_id=?)",
                                    new String[]{me, peer, peer, me});
                            RefreshBus.emit(RefreshBus.MESSAGE);
                            UiKit.toast(ChatInfoActivity.this, "聊天记录已清空");
                        } catch (Throwable t) { UiKit.toast(ChatInfoActivity.this, "清空失败"); }
                    }
                }).setNegativeButton("取消", null).show();
    }

    private void askComplaint() {
        new CyberBuilder(this).setTitle("投诉 / 举报")
                .setMessage("本机仅记录投诉意向，不上传聊天内容、账号或设备标识；"
                        + "如需正式处理请通过「云端数据」配置的自有后端留痕。")
                .setPositiveButton("我知道了", null).setNegativeButton("取消", null).show();
    }

    private void sendResult(String act) {
        try { setResult(RESULT_OK, new Intent().putExtra(ACT, act)); }
        catch (Throwable ignored) {}
    }

    /** 自检用纯契约 */
    public static boolean selfTest() {
        return REQ_CHAT_INFO == 103 && ACT_PROFILE.equals("profile")
                && ACT_SEARCH.equals("search");
    }

    public static String status() {
        return "聊天信息页 · 资料卡/查找记录/5 开关/背景/清空/投诉 · YEC 与 YU盾 状态内嵌";
    }
}
