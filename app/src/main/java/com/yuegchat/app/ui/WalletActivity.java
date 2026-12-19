package com.yuegchat.app.ui;

import android.database.Cursor;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.yuegchat.app.core.BaseActivity;
import com.yuegchat.app.core.RefreshBus;
import com.yuegchat.app.utils.WalletStore;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 钱包中心（1.0.21）：余额 / 积分 / 充值 / 转账 / 收款码 / 扫码收款 / 账单明细。 */
public class WalletActivity extends BaseActivity implements RefreshBus.Client {

    private LinearLayout box, billBox;
    private TextView tvBalance, tvPoints, tvIn, tvOut, tvCount;
    private WalletStore ws;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { UiKit.applyImmersive(this); UiKit.applyTheme(this); } catch (Throwable ignored) {}
        ws = WalletStore.get(this);
        UiKit.Screen s = UiKit.screen(this, "钱包",
                "本机记账 · 充值/转账为离线信息交换，不产生真实资金往来");
        box = s.box;
        RefreshBus.register(this);
        build();
    }

    @Override protected void onDestroy() { RefreshBus.unregister(this); super.onDestroy(); }

    private void build() {
        // 余额大卡
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(UiKit.dp(this, 20), UiKit.dp(this, 20), UiKit.dp(this, 20), UiKit.dp(this, 18));
        GradientDrawable g = UiKit.gradient(UiKit.CYAN, UiKit.PURPLE, 18, this);
        head.setBackground(g);
        head.addView(UiKit.text(this, "账户余额（元）", 12, 0xFFE6F7FA));
        tvBalance = UiKit.text(this, "", 34, UiKit.C_FFFFFF);
        tvBalance.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvBalance.setPadding(0, UiKit.dp(this, 4), 0, UiKit.dp(this, 8));
        head.addView(tvBalance);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        tvPoints = UiKit.text(this, "", 12, 0xFFE6F7FA);
        tvIn = UiKit.text(this, "", 12, 0xFFE6F7FA);
        tvOut = UiKit.text(this, "", 12, 0xFFE6F7FA);
        row.addView(tvPoints, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(tvIn, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(tvOut, new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(row);
        box.addView(head);

        // 快捷操作 4 宫格
        box.addView(UiKit.section(this, "快捷操作"));
        LinearLayout quick = new LinearLayout(this);
        quick.setOrientation(LinearLayout.HORIZONTAL);
        quick.addView(quickBtn("充值", new Runnable() { @Override public void run() { askRecharge(); } }));
        quick.addView(quickBtn("转账", new Runnable() { @Override public void run() { askTransfer(); } }));
        quick.addView(quickBtn("收款码", new Runnable() { @Override public void run() {
            UiKit.go(WalletActivity.this, PayCodeActivity.class);
        } }));
        quick.addView(quickBtn("扫码收款", new Runnable() { @Override public void run() { askScanReceive(); } }));
        box.addView(quick);

        box.addView(UiKit.iconRow(this, "会员中心", "等级 / 积分兑换套餐 / 权益", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    com.yuegchat.app.core.Nav.go(WalletActivity.this, "会员中心");
                } }));
        box.addView(UiKit.iconRow(this, "云端数据", "把钱包与权益快照同步到云端", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    com.yuegchat.app.core.Nav.go(WalletActivity.this, "云端数据");
                } }));
        box.addView(UiKit.iconRow(this, "奖励入账", "本地奖励 1.00 元 + 10 积分（演示流水）", "领取",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    if (ws.transact(WalletStore.KIND_GIFT, 100, "", "每日奖励", "本地奖励", null)
                            && ws.addPoints(10)) { UiKit.toast(WalletActivity.this, "奖励已入账"); }
                    else UiKit.toast(WalletActivity.this, "领取失败");
                } }));

        box.addView(UiKit.section(this, "账单明细"));
        tvCount = UiKit.text(this, "", 11, UiKit.TEXT_MUTED);
        box.addView(tvCount);
        billBox = new LinearLayout(this);
        billBox.setOrientation(LinearLayout.VERTICAL);
        box.addView(billBox);

        LinearLayout note = UiKit.card(this);
        note.addView(UiKit.text(this,
                "· 金额以「分」为单位存储，流水事务保证余额不为负，同一单号只记一次\n"
              + "· 充值 / 转账 / 收款码都是离线信息交换，本地版没有支付与结算后端\n"
              + "· 账单可经「云端数据」备份，后端原样存快照，不解析也不结算", 11, UiKit.TEXT_SUB));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = UiKit.dp(this, 12);
        box.addView(note, lp);
        refresh();
    }

    private View quickBtn(final String label, final Runnable act) {
        TextView t = UiKit.text(this, label, 13, UiKit.C_00E5FF);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setBackground(UiKit.round(UiKit.C_1C2333, 12, this));
        t.setPadding(UiKit.dp(this, 6), UiKit.dp(this, 14), UiKit.dp(this, 6), UiKit.dp(this, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.setMargins(UiKit.dp(this, 4), UiKit.dp(this, 4), UiKit.dp(this, 4), UiKit.dp(this, 4));
        t.setLayoutParams(lp);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { try { act.run(); } catch (Throwable ignored) {} }
        });
        UiKit.press(t);
        return t;
    }

    private void refresh() {
        if (isFinishing()) return;
        tvBalance.setText("¥ " + ws.balanceText());
        tvPoints.setText("积分 " + ws.points());
        tvIn.setText("累计收入\n¥" + WalletStore.yuan(ws.totalIn()));
        tvOut.setText("累计支出\n¥" + WalletStore.yuan(ws.totalOut()));
        tvCount.setText("共 " + ws.billCount() + " 笔 · 最近 20 笔");
        billBox.removeAllViews();
        Cursor c = ws.bills(20);
        if (c != null) {
            try {
                SimpleDateFormat f = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());
                while (c.moveToNext()) {
                    String kind = c.getString(c.getColumnIndex("kind"));
                    long amt = c.getLong(c.getColumnIndex("amount"));
                    long ts = c.getLong(c.getColumnIndex("ts"));
                    String peer = c.getString(c.getColumnIndex("peer"));
                    String note = c.getString(c.getColumnIndex("note"));
                    LinearLayout item = UiKit.card(this);
                    item.setPadding(UiKit.dp(this, 14), UiKit.dp(this, 10), UiKit.dp(this, 14), UiKit.dp(this, 10));
                    LinearLayout line = new LinearLayout(this);
                    line.setOrientation(LinearLayout.HORIZONTAL);
                    TextView k = UiKit.text(this, kind, 14, UiKit.TEXT);
                    k.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                    line.addView(k, new LinearLayout.LayoutParams(0, -2, 1f));
                    TextView v = UiKit.text(this, (amt >= 0 ? "+" : "-") + "¥" + WalletStore.yuan(Math.abs(amt)),
                            15, amt >= 0 ? UiKit.SUCCESS : UiKit.DANGER);
                    v.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                    line.addView(v);
                    item.addView(line);
                    String sub = f.format(new Date(ts)) + " · " + (note == null ? "" : note)
                            + (peer == null || peer.isEmpty() ? "" : " · " + peer);
                    item.addView(UiKit.text(this, sub, 11, UiKit.TEXT_MUTED));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                    lp.bottomMargin = UiKit.dp(this, 8);
                    billBox.addView(item, lp);
                }
            } catch (Throwable ignored) {}
            finally { try { c.close(); } catch (Throwable ignored) {} }
        }
        if (billBox.getChildCount() == 0)
            billBox.addView(UiKit.empty(this, "", "暂无账单", "充值、转账或领取奖励后会出现在这里"));
    }

    // ---------------- 弹窗表单 ----------------
    private EditText amountEdit(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        return e;
    }
    private EditText textEdit(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        return e;
    }
    private LinearLayout form(EditText... es) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(UiKit.dp(this, 20), UiKit.dp(this, 12), UiKit.dp(this, 20), 0);
        for (EditText e : es) l.addView(e);
        return l;
    }

    private void askRecharge() {
        final EditText a = amountEdit("充值金额（元）");
        final EditText ch = textEdit("渠道备注（如：兑换码 / 本地记账）");
        ch.setText("本地充值");
        new CyberBuilder(this).setTitle("充值（本地记账）").setMessage("不会产生真实扣费，仅记一笔本机流水。")
                .setView(form(a, ch))
                .setPositiveButton("确认充值", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        long fen = WalletStore.parseYuan(a.getText().toString());
                        if (fen < 0) { UiKit.toast(WalletActivity.this, "金额无效"); return; }
                        String c = ch.getText().toString().trim();
                        UiKit.toast(WalletActivity.this, ws.recharge(fen, c.isEmpty() ? "本地充值" : c)
                                ? "已入账 ¥" + WalletStore.yuan(fen) : "充值失败");
                    }
                }).setNegativeButton("取消", null).show();
    }

    private void askTransfer() {
        final EditText p = textEdit("对方账号（yg…）");
        final EditText a = amountEdit("转账金额（元）");
        final EditText n = textEdit("备注（可选）");
        new CyberBuilder(this).setTitle("转账（本地记账）").setMessage("转账为离线信息交换，不产生真实资金往来。")
                .setView(form(p, a, n))
                .setPositiveButton("确认转账", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        long fen = WalletStore.parseYuan(a.getText().toString());
                        String peer = p.getText().toString().trim();
                        if (fen < 0 || peer.isEmpty()) { UiKit.toast(WalletActivity.this, "请填写完整"); return; }
                        if (peer.equals(ws.account())) { UiKit.toast(WalletActivity.this, "不能转给自己"); return; }
                        boolean ok = ws.transfer(peer, fen, n.getText().toString().trim());
                        UiKit.toast(WalletActivity.this, ok ? "已转账 ¥" + WalletStore.yuan(fen) : "余额不足或账号无效");
                        if (ok) {
                            String code = WalletStore.payCode(peer, fen, n.getText().toString().trim(), WalletStore.newTradeNo());
                            UiKit.copy(WalletActivity.this, "转账信息码", code);
                        }
                    }
                }).setNegativeButton("取消", null).show();
    }

    private void askScanReceive() {
        final EditText code = textEdit("粘贴对方 YUEGPAY:… 收款码内容");
        new CyberBuilder(this).setTitle("扫码 / 粘贴收款").setMessage("解析收款码后按信息码记一笔本机收入，不结算。")
                .setView(form(code))
                .setPositiveButton("确认收款", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        WalletStore.PayInfo p = WalletStore.parsePayCode(code.getText().toString().trim());
                        if (!p.valid()) { UiKit.toast(WalletActivity.this, p.error.isEmpty() ? "收款码无效" : p.error); return; }
                        if (p.account.equals(ws.account())) { UiKit.toast(WalletActivity.this, "不能向自己收款"); return; }
                        boolean ok = ws.receive(p.account, p.fen, p.note, p.tradeNo);
                        UiKit.toast(WalletActivity.this, ok ? "已记收入 ¥" + WalletStore.yuan(p.fen) : "重复单号或收款失败");
                    }
                }).setNegativeButton("取消", null).show();
    }

    @Override public void onRefresh(int type) { if (type == RefreshBus.ALL || type == RefreshBus.MESSAGE) refresh(); }
}
