package com.yuegchat.app.utils;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.yuegchat.app.core.RefreshBus;
import com.yuegchat.app.database.DatabaseHelper;

import java.text.DecimalFormat;
import java.util.Locale;

/**
 * 钱包系统业务层（1.0.21）：余额、积分、账单、充值、转账、消费、收款码解析。
 *
 * 金额一律用 long「分」存储，避免浮点误差；开户与流水在同一事务完成，余额永不为负。
 * 本地版没有真实支付通道：充值/转账都是本机记账与二维码信息交换，不产生真实资金往来；
 * 云端后端只同步记账快照，同样不做结算。
 */
public final class WalletStore {

    public static final String KIND_RECHARGE = "充值";
    public static final String KIND_TRANSFER_OUT = "转账";
    public static final String KIND_TRANSFER_IN = "收款";
    public static final String KIND_REDPACKET = "红包";
    public static final String KIND_CONSUME = "消费";
    public static final String KIND_REFUND = "退款";
    public static final String KIND_GIFT = "奖励";

    private final Context ctx;
    private final DatabaseHelper db;
    private final String account;
    private static final DecimalFormat F = new DecimalFormat("0.00");

    private WalletStore(Context c) {
        ctx = c.getApplicationContext();
        db = DatabaseHelper.getInstance(ctx);
        account = SessionManager.getInstance(ctx).getAccountId();
        ensure();
    }

    private static volatile WalletStore INSTANCE;
    public static WalletStore get(Context c) {
        if (INSTANCE == null) synchronized (WalletStore.class) {
            if (INSTANCE == null) INSTANCE = new WalletStore(c);
        }
        return INSTANCE;
    }

    public String account() { return account; }

    private SQLiteDatabase w() { return db.getWritableDatabase(); }
    private SQLiteDatabase r() { return db.getReadableDatabase(); }

    /** 幂等开户：任何钱包操作前先保证该账号有一行 */
    public void ensure() {
        if (account == null || account.isEmpty()) return;
        try {
            ContentValues cv = new ContentValues();
            cv.put("balance", 0); cv.put("points", 0);
            cv.put("total_in", 0); cv.put("total_out", 0);
            cv.put("created_at", System.currentTimeMillis());
            cv.put("updated_at", System.currentTimeMillis());
            w().insertWithOnConflict("wallet_accounts", null, cv, SQLiteDatabase.CONFLICT_IGNORE);
        } catch (Throwable ignored) {}
    }

    public long balance() {
        Cursor c = r().rawQuery("SELECT balance FROM wallet_accounts WHERE account=?", new String[]{account});
        try {
            return c.moveToFirst() ? c.getLong(0) : 0L;
        } catch (Throwable t) { return 0L; }
        finally { try { c.close(); } catch (Throwable ignored) {} }
    }

    public long points() {
        Cursor c = r().rawQuery("SELECT points FROM wallet_accounts WHERE account=?", new String[]{account});
        try {
            return c.moveToFirst() ? c.getLong(0) : 0L;
        } catch (Throwable t) { return 0L; }
        finally { try { c.close(); } catch (Throwable ignored) {} }
    }

    public String balanceText() { return yuan(balance()); }
    public static String yuan(long fen) { return F.format(fen / 100.0); }

    /** "12.34" → 1234 分；非法输入返回 -1 */
    public static long parseYuan(String s) {
        if (s == null) return -1;
        try {
            String t = s.trim().replace("¥", "").replace("￥", "");
            if (t.isEmpty()) return -1;
            java.math.BigDecimal v = new java.math.BigDecimal(t);
            long fen = v.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact();
            return fen > 0 && fen <= 100000000L ? fen : -1;
        } catch (Throwable t) { return -1; }
    }

    /**
     * 原子流水：校验余额 → 更新账户 → 写账单。delta 为负表示支出。
     * 同一 tradeNo 只记一次（扫码重复确认、多通道重放都不会重复扣款）。
     */
    public synchronized boolean transact(String kind, long delta, String peer, String note,
                                         String channel, String tradeNo) {
        if (delta == 0 || account == null) return false;
        SQLiteDatabase d = w();
        try {
            d.beginTransaction();
            if (tradeNo != null && !tradeNo.isEmpty()) {
                Cursor dup = d.rawQuery("SELECT 1 FROM wallet_bills WHERE trade_no=?", new String[]{tradeNo});
                boolean exists = false;
                try { exists = dup.moveToFirst(); }
                finally { try { dup.close(); } catch (Throwable ignored) {} }
                if (exists) return false;   // 幂等：finally 会 endTransaction
            }
            long cur = 0, in = 0, out = 0;
            Cursor acc = d.rawQuery("SELECT balance,total_in,total_out FROM wallet_accounts WHERE account=?",
                    new String[]{account});
            try {
                if (!acc.moveToFirst()) ensure();
                else { cur = acc.getLong(0); in = acc.getLong(1); out = acc.getLong(2); }
            } finally { try { acc.close(); } catch (Throwable ignored) {} }
            long after = cur + delta;
            if (after < 0) return false;                  // 余额不足
            ContentValues a = new ContentValues();
            a.put("balance", after);
            a.put("total_in", delta > 0 ? in + delta : in);
            a.put("total_out", delta < 0 ? out - delta : out);
            a.put("updated_at", System.currentTimeMillis());
            d.update("wallet_accounts", a, "account=?", new String[]{account});

            ContentValues b = new ContentValues();
            b.put("account", account);
            b.put("trade_no", tradeNo == null || tradeNo.isEmpty() ? newTradeNo() : tradeNo);
            b.put("kind", kind == null ? KIND_CONSUME : kind);
            b.put("amount", delta);
            b.put("balance_after", after);
            b.put("peer", peer == null ? "" : peer);
            b.put("note", note == null ? "" : note);
            b.put("channel", channel == null ? "本地" : channel);
            b.put("ts", System.currentTimeMillis());
            b.put("status", "完成");
            d.insert("wallet_bills", null, b);
            d.setTransactionSuccessful();
            RefreshBus.emit(RefreshBus.ALL);
            return true;
        } catch (Throwable t) { return false; }
        finally { try { d.endTransaction(); } catch (Throwable ignored) {} }
    }

    public static String newTradeNo() {
        return "W" + Long.toString(System.currentTimeMillis(), 36).toUpperCase(Locale.US)
                + Integer.toString((int) (Math.random() * 46656), 36).toUpperCase(Locale.US);
    }

    /** 充值（本地模拟：兑换码 / 本地记账，不连接任何支付渠道） */
    public boolean recharge(long fen, String channel) {
        if (fen <= 0) return false;
        return transact(KIND_RECHARGE, fen, "", channel + " 充值", channel, null);
    }

    /** 消费：余额不足返回 false */
    public boolean consume(long fen, String note) {
        if (fen <= 0) return false;
        return transact(KIND_CONSUME, -fen, "", note, "本地消费", null);
    }

    /** 转账给账号：本机记账 + 对方账户入账（同机多账号可见），并生成可扫码传递的信息码 */
    public boolean transfer(String peer, long fen, String note) {
        if (peer == null || peer.trim().isEmpty() || fen <= 0) return false;
        String p = peer.trim();
        if (p.equals(account)) return false;
        String no = newTradeNo();
        if (!transact(KIND_TRANSFER_OUT, -fen, p, note, "转账", no)) return false;
        try {
            ContentValues b = new ContentValues();
            b.put("account", p); b.put("trade_no", no + "-IN");
            b.put("kind", KIND_TRANSFER_IN); b.put("amount", fen);
            b.put("balance_after", balanceOf(p) + fen);
            b.put("peer", account); b.put("note", note == null ? "" : note);
            b.put("channel", "转账"); b.put("ts", System.currentTimeMillis());
            b.put("status", "完成");
            w().insert("wallet_bills", null, b);
        } catch (Throwable ignored) {}
        return true;
    }

    /** 收款：扫到别人的 YUEGPAY 码后，把信息码当作收款确认记一笔收入（不结算） */
    public boolean receive(String peer, long fen, String note, String tradeNo) {
        if (fen <= 0) return false;
        return transact(KIND_TRANSFER_IN, fen, peer, note, "扫码收款", tradeNo);
    }

    public long balanceOf(String acc) {
        Cursor c = r().rawQuery("SELECT balance FROM wallet_accounts WHERE account=?", new String[]{acc});
        try {
            return c.moveToFirst() ? c.getLong(0) : 0L;
        } catch (Throwable t) { return 0L; }
        finally { try { c.close(); } catch (Throwable ignored) {} }
    }

    /** 积分变动：签到、会员兑换共用，独立于余额 */
    public synchronized boolean addPoints(long delta) {
        if (delta == 0) return false;
        try {
            ensure();
            long p = points();
            if (p + delta < 0) return false;
            ContentValues cv = new ContentValues();
            cv.put("points", p + delta);
            cv.put("updated_at", System.currentTimeMillis());
            w().update("wallet_accounts", cv, "account=?", new String[]{account});
            RefreshBus.emit(RefreshBus.ALL);
            return true;
        } catch (Throwable t) { return false; }
    }

    public Cursor bills(int limit) {
        try {
            return r().rawQuery("SELECT * FROM wallet_bills WHERE account=? OR peer=? ORDER BY ts DESC LIMIT ?",
                    new String[]{account, account, String.valueOf(Math.max(1, Math.min(limit, 500)))});
        } catch (Throwable t) { return null; }
    }

    public int billCount() {
        Cursor c = r().rawQuery("SELECT COUNT(*) FROM wallet_bills WHERE account=?", new String[]{account});
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } catch (Throwable t) { return 0; }
        finally { try { c.close(); } catch (Throwable ignored) {} }
    }

    public long totalIn() { return total("total_in"); }
    public long totalOut() { return total("total_out"); }
    private long total(String col) {
        Cursor c = r().rawQuery("SELECT " + col + " FROM wallet_accounts WHERE account=?", new String[]{account});
        try {
            return c.moveToFirst() ? c.getLong(0) : 0L;
        } catch (Throwable t) { return 0L; }
        finally { try { c.close(); } catch (Throwable ignored) {} }
    }

    /** 收款码 / 付款码内容：YUEGPAY:账号:金额:备注:时间戳[:单号] */
    public static String payCode(String account, long fen, String note, String tradeNo) {
        String n = (note == null ? "" : note).replaceAll("[:\n]", " ");
        return "YUEGPAY:" + account + ":" + (fen / 100.0) + ":" + n + ":"
                + System.currentTimeMillis() + (tradeNo == null ? "" : ":" + tradeNo);
    }

    public static class PayInfo {
        public String account = "", note = "", tradeNo = "", error = "";
        public long fen = 0;
        public boolean valid() { return error.isEmpty() && !account.isEmpty(); }
    }

    /** 严格解析收款码，任何字段异常都返回 error，不抛异常 */
    public static PayInfo parsePayCode(String raw) {
        PayInfo p = new PayInfo();
        if (raw == null || !raw.startsWith("YUEGPAY:")) { p.error = "不是 YUEGPAY 收款码"; return p; }
        String[] a = raw.split(":", 6);
        if (a.length < 5) { p.error = "收款码字段不完整"; return p; }
        p.account = a[1];
        long fen = parseYuan(a[2]);
        if (fen < 0) { p.error = "金额无效"; return p; }
        p.fen = fen; p.note = a[3];
        if (a.length >= 6) p.tradeNo = a[5];
        if (p.account.isEmpty()) p.error = "缺少收款账号";
        return p;
    }
}
