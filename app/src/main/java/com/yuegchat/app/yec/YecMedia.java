package com.yuegchat.app.yec;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.util.Base64;

import com.yuegchat.app.core.AppLog;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;

/**
 * YEC 1.0.42 · 统一媒体管线（图片 / 视频 / 文件）。
 *
 * 旧版 ChatActivity 的「发送图片/文件」只是把 "[图片]" / "[文件]" 两个占位字符串
 * 写进消息库，既不复制文件、不带名称/大小/类型，也不能点开预览；视频干脆没有入口。
 * FileTransferActivity 另写了一套复制逻辑，两处口径不一致、上限也不同。
 *
 * 现在所有媒体入口收敛到本类：
 *  · URI → 私有目录 yec_media/ 安全复制，按类型限额，计算 SHA-256 去重指纹
 *  · 本机媒体索引用 YEC1V 保管库密文落盘（设备主密钥 + GCM 认证），
 *    root 也读不到明文清单，篡改索引直接拒绝加载
 *  · 结构化消息体 YECF1:<base64url(JSON)>，可走既有 DataHub/Envelope/TransportHub
 *    纯文本链路投递；接收方解析成媒体卡片，不显示成乱码
 *  · 点开走 FileProvider + ACTION_VIEW，绝不把私有路径外发
 *
 * 边界：本版投递的是「媒体元数据 + 本机留存」，不跨设备搬运文件字节
 * （既有传输层是纯文本信封，没有二进制通道）；接收方卡片会明确标注这一点。
 */
public final class YecMedia {

    public static final String PREFIX = "YECF1:";
    public static final int IMAGE = 1, VIDEO = 2, FILE = 3;
    public static final String DIR = "yec_media", INDEX = "index.yec";

    /** 媒体消息解析失败 / 限额 / 校验异常 */
    public static final class MediaException extends Exception {
        public MediaException(String m) { super(m); }
    }

    public static final class Info {
        public final int kind;
        public final String name, mime, sha, path;
        public final long size, ts;
        public final boolean local;
        Info(int k, String n, String m, String h, String p, long s, long t, boolean l) {
            kind = k; name = n; mime = m; sha = h; path = p; size = s; ts = t; local = l;
        }
        public String kindName() {
            switch (kind) { case IMAGE: return "图片"; case VIDEO: return "视频"; default: return "文件"; }
        }
        public String sizeText() {
            if (size >= 1024L * 1024L) return String.format(java.util.Locale.getDefault(),
                    "%.1f MB", size / (1024f * 1024f));
            return (size / 1024L) + " KB";
        }
    }

    private static volatile File dir;
    private static volatile long imports = 0, rejects = 0, opened = 0;
    private static final Object LOCK = new Object();

    private YecMedia() {}

    /** 由 YecRuntime 安装：创建私有目录并校验加密索引可读 */
    public static void init(Context c) {
        if (c == null) return;
        try {
            dir = new File(c.getApplicationContext().getFilesDir(), DIR);
            if (!dir.exists() && !dir.mkdirs())
                throw new MediaException("媒体目录不可创建");
            try { loadIndex(c); }
            catch (Throwable bad) {
                // 密文索引被篡改/密钥轮换：拒绝加载旧索引，备份后重建空索引，
                // 不让一次损坏导致媒体功能永久不可用（同时埋点留痕）
                try { AppLog.e("YecMedia.indexRejected", bad); } catch (Throwable ignored) {}
                try { YecMetrics.get().mediaRejected(); } catch (Throwable ignored) {}
                try {
                    File f = indexFile();
                    if (f != null && f.exists()) {
                        File bak = new File(f.getParentFile(), INDEX + ".bad");
                        bak.delete(); f.renameTo(bak);
                    }
                    saveIndex(c, new JSONArray());
                } catch (Throwable ignored) {}
            }
        } catch (Throwable t) {
            try { AppLog.e("YecMedia.init", t); } catch (Throwable ignored) {}
            try { YecMetrics.get().mediaRejected(); } catch (Throwable ignored) {}
        }
    }

    private static File indexFile() { return new File(dir, INDEX); }

    private static String vaultKey() {
        try { String k = com.yuegchat.app.utils.CryptoUtils.getMasterKey();
            return k == null || k.isEmpty() ? "" : k; }
        catch (Throwable t) { return ""; }
    }

    /** 索引明文是一个 JSON 数组，整体封进 YEC1V；读不出来就说明被篡改或密钥失效 */
    private static JSONArray loadIndex(Context c) {
        synchronized (LOCK) {
            File f = indexFile();
            if (f == null || !f.exists()) return new JSONArray();
            String k = vaultKey();
            if (k.isEmpty()) throw new IllegalStateException("设备主密钥不可用");
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            FileInputStream in = null;
            try {
                in = new FileInputStream(f);
                byte[] b = new byte[8192]; int n;
                while ((n = in.read(b)) > 0) bos.write(b, 0, n);
                String raw = new String(bos.toByteArray(), java.nio.charset.Charset.forName("UTF-8")).trim();
                if (raw.isEmpty()) return new JSONArray();
                String plain = YecCipher.vaultOpen(k, raw);
                return new JSONArray(plain);
            } catch (Throwable t) {
                try { AppLog.e("YecMedia.index", t); } catch (Throwable ignored) {}
                throw new IllegalStateException("媒体索引校验失败");
            } finally {
                if (in != null) try { in.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static void saveIndex(Context c, JSONArray arr) {
        synchronized (LOCK) {
            String k = vaultKey();
            if (k.isEmpty()) throw new IllegalStateException("设备主密钥不可用");
            File f = indexFile();
            if (f == null) return;
            FileOutputStream out = null;
            try {
                String sealed = YecCipher.vaultSeal(k, arr.toString());
                File tmp = new File(f.getParentFile(), INDEX + ".tmp");
                out = new FileOutputStream(tmp);
                out.write(sealed.getBytes(java.nio.charset.Charset.forName("UTF-8")));
                out.flush(); out.close(); out = null;
                if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f); }
            } catch (Throwable t) {
                try { AppLog.e("YecMedia.saveIndex", t); } catch (Throwable ignored) {}
            } finally {
                if (out != null) try { out.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static void appendIndex(Context c, Info i) {
        JSONArray arr = loadIndex(c);
        try {
            JSONObject o = new JSONObject();
            o.put("k", i.kind).put("n", i.name).put("m", i.mime)
             .put("h", i.sha).put("p", i.path).put("s", i.size).put("t", i.ts);
            arr.put(o);
            while (arr.length() > 500) arr.remove(0);   // 索引只保留最近 500 条
        } catch (Throwable ignored) {}
        saveIndex(c, arr);
    }

    /** 按类型限额（常量收敛在 YecConstants） */
    public static long limit(int kind) {
        switch (kind) {
            case IMAGE: return YecConstants.MEDIA_MAX_IMAGE;
            case VIDEO: return YecConstants.MEDIA_MAX_VIDEO;
            default: return YecConstants.MEDIA_MAX_FILE;
        }
    }

    /** 从系统选择器 URI 导入到私有目录；任何失败都抛 MediaException，由调用方提示 */
    public static Info importUri(Context c, Uri uri, int kind) throws MediaException {
        if (c == null || uri == null) throw new MediaException("未选择文件");
        if (dir == null) init(c);
        if (dir == null) throw new MediaException("媒体目录未就绪");
        String name = displayName(c, uri);
        String mime = mimeOf(c, uri, kind);
        long limit = limit(kind);
        File dst = new File(dir, System.currentTimeMillis() + "_" + safe(name));
        InputStream in = null; FileOutputStream out = null;
        MessageDigest md;
        try { md = MessageDigest.getInstance("SHA-256"); }
        catch (Throwable t) { throw new MediaException("SHA-256 不可用"); }
        long total = 0L;
        try {
            in = c.getContentResolver().openInputStream(uri);
            if (in == null) throw new MediaException("无法读取所选内容");
            out = new FileOutputStream(dst);
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > limit) throw new MediaException(
                        "超过" + kindName(kind) + "上限 " + (limit / 1024L / 1024L) + " MB");
                out.write(buf, 0, n); md.update(buf, 0, n);
            }
            out.flush(); out.close(); out = null;
            if (in != null) { in.close(); in = null; }
            if (total <= 0L) { dst.delete(); throw new MediaException("文件为空"); }
            String sha = hex(md.digest());
            Info i = new Info(kind, name, mime, sha, dst.getAbsolutePath(), total,
                    System.currentTimeMillis(), true);
            appendIndex(c, i);
            imports++;
            try { YecMetrics.get().mediaImported(); } catch (Throwable ignored) {}
            return i;
        } catch (MediaException e) {
            if (dst != null) try { dst.delete(); } catch (Throwable ignored) {}
            rejects++;
            try { YecMetrics.get().mediaRejected(); } catch (Throwable ignored) {}
            throw e;
        } catch (Throwable t) {
            if (dst != null) try { dst.delete(); } catch (Throwable ignored) {}
            rejects++;
            try { YecMetrics.get().mediaRejected(); } catch (Throwable ignored) {}
            throw new MediaException("导入失败：" + t.getClass().getSimpleName());
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) {}
            if (out != null) try { out.close(); } catch (Throwable ignored) {}
        }
    }

    /**
     * 1.0.43：跨设备接收侧落盘。
     * 分块传输已把字节写到临时文件，这里做「整文件 SHA-256 指纹 + 大小 + 限额」
     * 三重校验，通过后移入私有目录并写 YEC1V 加密索引；任何一项不符都删除临时文件。
     * 返回 Info 供调用方刷新 UI；失败抛 MediaException。
     */
    public static Info adopt(Context c, File tmp, String name, String mime,
                             String expectSha, long expectSize, int kind) throws MediaException {
        if (c == null || tmp == null || !tmp.exists()) throw new MediaException("接收文件不存在");
        if (dir == null) init(c);
        if (dir == null) throw new MediaException("媒体目录未就绪");
        if (expectSha == null || expectSha.length() < 16) throw new MediaException("指纹无效");
        if (expectSize <= 0L || expectSize > limit(kind))
            throw new MediaException("接收大小超出" + kindName(kind) + "上限");
        FileInputStream in = null;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            in = new FileInputStream(tmp);
            byte[] b = new byte[32768];
            long total = 0L; int n;
            while ((n = in.read(b)) > 0) { md.update(b, 0, n); total += n; }
            in.close(); in = null;
            if (total != expectSize) throw new MediaException("接收大小不一致");
            String sha = hex(md.digest());
            if (!sha.equalsIgnoreCase(expectSha)) throw new MediaException("指纹校验失败，已丢弃");
            // 同一指纹本机已留存：去重，不重复占空间
            String existing = findLocal(sha);
            if (!existing.isEmpty()) {
                tmp.delete();
                return new Info(kind, name, mime, sha, existing, total,
                        System.currentTimeMillis(), true);
            }
            File dst = new File(dir, System.currentTimeMillis() + "_" + safe(name));
            if (!tmp.renameTo(dst)) throw new MediaException("落盘失败");
            Info i = new Info(kind, name, mime, sha, dst.getAbsolutePath(), total,
                    System.currentTimeMillis(), true);
            appendIndex(c, i);
            imports++;
            try { YecMetrics.get().mediaImported(); } catch (Throwable ignored) {}
            return i;
        } catch (MediaException e) {
            tmp.delete(); rejects++;
            try { YecMetrics.get().mediaRejected(); } catch (Throwable ignored) {}
            throw e;
        } catch (Throwable t) {
            tmp.delete(); rejects++;
            throw new MediaException("接收失败：" + t.getClass().getSimpleName());
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) {}
        }
    }

    /** 1.0.43：接收侧临时文件统一目录（不在私有媒体目录里留半成品） */
    public static File tempFile(Context c, String sha) throws MediaException {
        if (c == null || sha == null || sha.length() < 16)
            throw new MediaException("指纹无效");
        File d = new File(c.getApplicationContext().getCacheDir(), "yec_incoming");
        if (!d.exists() && !d.mkdirs()) throw new MediaException("临时目录不可创建");
        return new File(d, sha.replaceAll("[^A-Za-z0-9]", "_") + ".part");
    }

    /** 结构化消息体：纯 ASCII，可安全经过 JSON 信封与离线队列 */
    public static String encode(Info i) {
        if (i == null) return "";
        try {
            JSONObject o = new JSONObject();
            o.put("k", i.kind).put("n", i.name).put("m", i.mime)
             .put("h", i.sha).put("s", i.size);
            return PREFIX + Base64.encodeToString(
                    o.toString().getBytes(java.nio.charset.Charset.forName("UTF-8")),
                    Base64.URL_SAFE | Base64.NO_WRAP);
        } catch (Throwable t) { return ""; }
    }

    /** 解析媒体消息体；非法/被篡改内容一律返回 null，不渲染成乱码 */
    public static Info decode(String body) {
        if (body == null || !body.startsWith(PREFIX)) return null;
        try {
            byte[] b = Base64.decode(body.substring(PREFIX.length()), Base64.URL_SAFE);
            JSONObject o = new JSONObject(new String(b, java.nio.charset.Charset.forName("UTF-8")));
            int k = o.optInt("k", FILE);
            if (k != IMAGE && k != VIDEO && k != FILE) return null;
            String n = o.optString("n", "文件");
            String h = o.optString("h", "");
            long s = o.optLong("s", 0L);
            if (n.isEmpty() || h.length() < 16 || s <= 0L || s > limit(k)) return null;
            String local = findLocal(h);
            return new Info(k, n, o.optString("m", "application/octet-stream"), h,
                    local == null ? "" : local, s, 0L, local != null);
        } catch (Throwable t) { rejects++; return null; }
    }

    /** 1.0.42：UI 层用「已留存路径」打开（无需构造 Info、不暴露私有构造器） */
    public static boolean openPath(Context c, String path, String mime) {
        return open(c, new Info(FILE, "", mime == null || mime.isEmpty()
                ? "application/octet-stream" : mime, "", path, 0L, 0L, true));
    }

    /** 1.0.42：把本机已留存文件编码成可投递的媒体消息体（从加密索引取指纹） */
    public static String encodeLocal(String path, String name, String mime, long size) {
        if (path == null || path.isEmpty() || name == null || name.isEmpty() || size <= 0L) return "";
        String sha = shaFromIndex(path);
        if (sha.isEmpty()) sha = digestHex((name + "|" + size).getBytes(
                java.nio.charset.Charset.forName("UTF-8")));
        return encode(new Info(FILE, name, mime == null || mime.isEmpty()
                ? "application/octet-stream" : mime, sha, path, size,
                System.currentTimeMillis(), true));
    }

    /** 从 YEC1V 加密索引里按路径反查 SHA-256 指纹 */
    private static String shaFromIndex(String path) {
        if (path == null || dir == null) return "";
        try {
            String k = vaultKey();
            if (k.isEmpty()) return "";
            File f = indexFile();
            if (f == null || !f.exists()) return "";
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            FileInputStream in = null;
            try {
                in = new FileInputStream(f);
                byte[] b = new byte[8192]; int n;
                while ((n = in.read(b)) > 0) bos.write(b, 0, n);
                JSONArray arr = new JSONArray(YecCipher.vaultOpen(k,
                        new String(bos.toByteArray(), java.nio.charset.Charset.forName("UTF-8")).trim()));
                for (int i = arr.length() - 1; i >= 0; i--) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null && path.equals(o.optString("p", "")))
                        return o.optString("h", "");
                }
            } finally { if (in != null) try { in.close(); } catch (Throwable ignored) {} }
        } catch (Throwable ignored) {}
        return "";
    }

    private static String digestHex(byte[] b) {
        try { return hex(MessageDigest.getInstance("SHA-256").digest(b)); }
        catch (Throwable t) { return ""; }
    }

    /** 按 SHA-256 指纹在本机加密索引里找已留存文件（不重算大文件摘要） */
    public static String findLocal(String sha) {
        if (sha == null || sha.isEmpty() || dir == null) return "";
        try {
            String k = vaultKey();
            if (k.isEmpty()) return "";
            File f = indexFile();
            if (f == null || !f.exists()) return "";
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            FileInputStream in = null;
            try {
                in = new FileInputStream(f);
                byte[] b = new byte[8192]; int n;
                while ((n = in.read(b)) > 0) bos.write(b, 0, n);
                JSONArray arr = new JSONArray(YecCipher.vaultOpen(k,
                        new String(bos.toByteArray(), java.nio.charset.Charset.forName("UTF-8")).trim()));
                for (int i = arr.length() - 1; i >= 0; i--) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null || !sha.equals(o.optString("h", ""))) continue;
                    File p = new File(o.optString("p", ""));
                    if (p.exists() && p.isFile()) return p.getAbsolutePath();
                }
            } finally { if (in != null) try { in.close(); } catch (Throwable ignored) {} }
        } catch (Throwable ignored) {}
        return "";
    }

    /** 图片缩略图（采样解码，避免大图 OOM）；非图片或失败返回 null */
    public static Bitmap thumbnail(String path, int targetPx) {
        if (path == null || path.isEmpty() || targetPx <= 0) return null;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            if (o.outWidth <= 0 || o.outHeight <= 0) return null;
            int scale = 1;
            while (o.outWidth / scale > targetPx * 2 && o.outHeight / scale > targetPx * 2) scale *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = scale;
            o2.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(path, o2);
        } catch (Throwable t) { return null; }
    }

    /** 用 FileProvider 打开本机留存文件；远端媒体（无本机文件）返回 false */
    public static boolean open(Context c, Info i) {
        if (c == null || i == null || !i.local || i.path.isEmpty()) return false;
        try {
            File f = new File(i.path);
            if (!f.exists()) return false;
            Uri u = androidx.core.content.FileProvider.getUriForFile(
                    c, c.getPackageName() + ".yecmedia", f);
            Intent v = new Intent(Intent.ACTION_VIEW);
            v.setDataAndType(u, i.mime == null || i.mime.isEmpty()
                    ? "application/octet-stream" : i.mime);
            v.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            v.setClipData(android.content.ClipData.newUri(c.getContentResolver(), "媒体", u));
            c.startActivity(v);
            opened++;
            return true;
        } catch (Throwable t) {
            try { AppLog.e("YecMedia.open", t); } catch (Throwable ignored) {}
            return false;
        }
    }

    public static String kindName(int k) {
        switch (k) { case IMAGE: return "图片"; case VIDEO: return "视频"; default: return "文件"; }
    }

    public static String status() {
        return "YEC 媒体管线 · 导入 " + imports + " / 拒绝 " + rejects + " / 打开 " + opened
                + " · 上限 图片" + (YecConstants.MEDIA_MAX_IMAGE / 1024L / 1024L) + "MB"
                + "/视频" + (YecConstants.MEDIA_MAX_VIDEO / 1024L / 1024L) + "MB"
                + "/文件" + (YecConstants.MEDIA_MAX_FILE / 1024L / 1024L) + "MB"
                + " · 索引 YEC1V 加密";
    }

    public static long imports() { return imports; }
    public static long rejects() { return rejects; }
    public static long opened() { return opened; }

    /** 自检用：信封往返与篡改拒绝，不落盘真实文件 */
    public static boolean selfTest() {
        try {
            Info i = new Info(IMAGE, "自检.png", "image/png",
                    "0123456789abcdef0123456789abcdef", "", 4096L, 0L, false);
            String s = encode(i);
            Info back = decode(s);
            boolean roundTrip = back != null && back.kind == IMAGE && "自检.png".equals(back.name)
                    && back.size == 4096L && back.sha.equals(i.sha);
            char last = s.charAt(s.length() - 1);
            String flipped = s.substring(0, s.length() - 1) + (last == 'A' ? 'B' : 'A');
            boolean tampered = decode(flipped) == null
                    && decode(PREFIX + "!!!!") == null
                    && decode("YECF1:" + Base64.encodeToString(
                            "{\"k\":9,\"n\":\"x\",\"h\":\"0123456789abcdef\",\"s\":1}".getBytes("UTF-8"),
                            Base64.URL_SAFE | Base64.NO_WRAP)) == null;
            boolean limits = limit(IMAGE) < limit(VIDEO) && limit(FILE) > 0
                    && YecConstants.consistent() && YecConstants.MEDIA_CHUNK > 0;
            return roundTrip && tampered && limits;
        } catch (Throwable t) { return false; }
    }

    private static String displayName(Context c, Uri u) {
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(u, null, null, null, null);
            if (cur != null && cur.moveToFirst()) {
                int i = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) { String s = cur.getString(i); if (s != null && !s.isEmpty()) return s; }
            }
        } catch (Throwable ignored) {}
        finally { if (cur != null) try { cur.close(); } catch (Throwable ignored) {} }
        String s = u.getLastPathSegment();
        return s == null || s.isEmpty() ? "file" : s;
    }

    private static String mimeOf(Context c, Uri u, int kind) {
        try { String m = c.getContentResolver().getType(u);
            if (m != null && !m.isEmpty()) return m; } catch (Throwable ignored) {}
        switch (kind) { case IMAGE: return "image/*"; case VIDEO: return "video/*";
            default: return "application/octet-stream"; }
    }

    private static String safe(String s) {
        String t = s.replaceAll("[^A-Za-z0-9._-]", "_");
        return t.length() > 80 ? t.substring(t.length() - 80) : t;
    }

    private static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02x", x & 0xFF));
        return s.toString();
    }
}
