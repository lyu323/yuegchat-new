package com.yuegchat.app.utils;

/**
 * 真正的 QR Code Model 2 编码器（byte 模式 / 纠错等级 H / 自动版本 / RS 纠错 / 8 种掩码选优）。
 * 纯 Java 实现，零第三方库、零联网，输出 boolean[y][x] 模块矩阵（含定位/校正/时序/格式图案）。
 *
 * 原先的 QRCodeGenerator.encodeMatrix 只是把字节逐位铺进方阵，没有 RS 纠错、格式信息、
 * 掩码与版本信息，任何标准扫码器都读不出来 —— 这就是「二维码功能不完整」的根因。
 */
public final class QRCode {

    private QRCode() {}

    /** 版本 1-10、纠错等级 H 的 (每块纠错码字数, 块数) */
    private static final int[][] EC_H = {
            {0, 0}, {17, 1}, {28, 1}, {22, 2}, {16, 4}, {22, 4},
            {28, 4}, {26, 5}, {26, 6}, {24, 8}, {28, 8}
    };
    private static final int EC_FORMAT_BITS = 2; // H = 0b10

    /** 上一次编码是否因超长被截断（供 UI 提示） */
    public static volatile boolean lastTruncated = false;

    /** 编码入口；失败返回 null */
    public static boolean[][] encode(String text) {
        lastTruncated = false;
        try {
            if (text == null || text.isEmpty()) text = " ";
            byte[] data = text.getBytes("UTF-8");
            int capacityBits, version = 0, dataCapacity = 0;
            for (int v = 1; v <= 10; v++) {
                int dc = dataCodewords(v);
                int bits = dc * 8;
                int needed = 4 + charCountBits(v) + 8L * data.length > Integer.MAX_VALUE
                        ? Integer.MAX_VALUE : (int) (4 + charCountBits(v) + 8L * data.length);
                if (needed <= bits) { version = v; dataCapacity = dc; capacityBits = bits; break; }
                capacityBits = bits;
            }
            if (version == 0) {
                // 超长内容截断到版本 10 的容量（避免直接崩）
                version = 10;
                dataCapacity = dataCodewords(10);
                int maxBytes = (dataCapacity * 8 - 4 - charCountBits(10)) / 8;
                if (maxBytes > 0 && data.length > maxBytes) {
                    lastTruncated = true;
                    byte[] cut = new byte[maxBytes];
                    System.arraycopy(data, 0, cut, 0, maxBytes);
                    data = cut;
                }
            }
            java.util.BitSet bits = new java.util.BitSet();
            int pos = 0;
            appendBits(bits, pos, 4, 4); pos += 4; // byte mode
            appendBits(bits, pos, data.length, charCountBits(version)); pos += charCountBits(version);
            for (byte b : data) { appendBits(bits, pos, b & 0xff, 8); pos += 8; }
            int totalBits = dataCapacity * 8;
            int terminator = Math.min(4, totalBits - pos);
            appendBits(bits, pos, 0, terminator); pos += terminator;
            appendBits(bits, pos, 0, (8 - (pos % 8)) % 8); pos += (8 - (pos % 8)) % 8;
            for (int pad = 0; pos < totalBits; pad ^= 1) {
                appendBits(bits, pos, pad == 0 ? 0xEC : 0x11, 8);
                pos += 8;
            }
            byte[] all = new byte[dataCapacity];
            for (int i = 0; i < dataCapacity; i++) {
                int v = 0;
                for (int j = 0; j < 8; j++) if (bits.get(i * 8 + j)) v |= 1 << (7 - j);
                all[i] = (byte) v;
            }
            return buildMatrix(version, dataCapacity, all);
        } catch (Throwable t) {
            com.yuegchat.app.core.AppLog.e("QRCode.encode", t);
            return null;
        }
    }

    private static int charCountBits(int v) { return v <= 9 ? 8 : 16; }

    private static void appendBits(java.util.BitSet b, int off, int val, int len) {
        for (int i = 0; i < len; i++) if (((val >>> (len - 1 - i)) & 1) != 0) b.set(off + i);
    }

    private static int rawModules(int ver) {
        int r = (16 * ver + 128) * ver + 64;
        if (ver >= 2) {
            int n = ver / 7 + 2;
            r -= (25 * n - 10) * n - 55;
            if (ver >= 7) r -= 36;
        }
        return r;
    }

    private static int dataCodewords(int ver) {
        return rawModules(ver) / 8 - EC_H[ver][0] * EC_H[ver][1];
    }

    /** 构造完整矩阵：分块 + RS + 交织 + 8 掩码选优 */
    private static boolean[][] buildMatrix(int ver, int dataCapacity, byte[] data) {
        int ecLen = EC_H[ver][0], blocks = EC_H[ver][1];
        int rawTotal = rawModules(ver) / 8;
        int shortBlockLen = rawTotal / blocks;
        int numLong = rawTotal % blocks;
        int shortDataLen = shortBlockLen - ecLen;
        byte[][] dc = new byte[blocks][], ec = new byte[blocks][];
        byte[] gen = rsGenerator(ecLen);
        int off = 0;
        for (int i = 0; i < blocks; i++) {
            int len = shortDataLen + (i >= blocks - numLong ? 1 : 0);
            dc[i] = new byte[len];
            System.arraycopy(data, off, dc[i], 0, len);
            off += len;
            ec[i] = rsRemainder(dc[i], gen);
        }
        byte[] codewords = new byte[rawTotal];
        int k = 0;
        for (int j = 0; j < shortDataLen + 1; j++) {
            for (int i = 0; i < blocks; i++) {
                if (j < dc[i].length) codewords[k++] = dc[i][j];
            }
        }
        for (int j = 0; j < ecLen; j++) {
            for (int i = 0; i < blocks; i++) codewords[k++] = ec[i][j];
        }
        int size = ver * 4 + 17;
        boolean[] best = null;
        int bestPenalty = Integer.MAX_VALUE;
        for (int mask = 0; mask < 8; mask++) {
            boolean[][] m = new boolean[size][size];
            boolean[][] func = new boolean[size][size];
            drawFunctionPatterns(m, func, ver);
            placeData(m, func, codewords);
            applyMask(m, func, mask);
            drawFormatBits(m, func, mask, ver);
            int p = penalty(m);
            if (best == null || p < bestPenalty) {
                bestPenalty = p;
                boolean[] flat = new boolean[size * size];
                for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) flat[y * size + x] = m[y][x];
                best = flat;
            }
        }
        boolean[][] out = new boolean[size][size];
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) out[y][x] = best[y * size + x];
        return out;
    }

    private static byte[] rsGenerator(int degree) {
        byte[] g = new byte[degree];
        g[degree - 1] = 1;
        int root = 1;
        for (int i = 0; i < degree; i++) {
            for (int j = 0; j < degree; j++) {
                g[j] = (byte) gfMul(g[j], root);
                if (j + 1 < degree) g[j] ^= g[j + 1];
            }
            root = gfMul(root, 0x02);
        }
        return g;
    }

    private static byte[] rsRemainder(byte[] data, byte[] gen) {
        byte[] r = new byte[gen.length];
        for (byte b : data) {
            byte factor = (byte) (b ^ r[0]);
            System.arraycopy(r, 1, r, 0, r.length - 1);
            r[r.length - 1] = 0;
            for (int i = 0; i < r.length; i++) r[i] ^= gfMul(gen[i], factor);
        }
        return r;
    }

    private static int gfMul(int x, int y) {
        int z = 0;
        for (int i = 7; i >= 0; i--) {
            z = (z << 1) ^ ((z >>> 7) * 0x11D);
            z ^= ((y >>> i) & 1) * x;
        }
        return z & 0xff;
    }

    private static void setFunc(boolean[][] m, boolean[][] f, int x, int y, boolean dark) {
        m[y][x] = dark; f[y][x] = true;
    }

    private static void drawFunctionPatterns(boolean[][] m, boolean[][] f, int ver) {
        int size = m.length;
        // 定位图案 + 分隔符（左上 / 右上 / 左下三处）
        for (int[] c : new int[][]{{3, 3}, {size - 4, 3}, {3, size - 4}}) {
            for (int dy = -4; dy <= 4; dy++) for (int dx = -4; dx <= 4; dx++) {
                int x = c[0] + dx, y = c[1] + dy;
                if (x < 0 || y < 0 || x >= size || y >= size) continue;
                int d = Math.max(Math.abs(dx), Math.abs(dy));
                setFunc(m, f, x, y, d != 2 && d != 4);
            }
        }
        // 时序图案
        for (int i = 0; i < size; i++) {
            if (!f[6][i]) setFunc(m, f, i, 6, i % 2 == 0);
            if (!f[i][6]) setFunc(m, f, 6, i, i % 2 == 0);
        }
        // 校正图案
        int n = ver / 7 + 2;
        int step = (ver == 32) ? 26 : (ver * 4 + n * 2 + 1) / (n * 2 - 2) * 2;
        int[] pos = new int[n];
        pos[0] = 6;
        for (int i = 1; i < n; i++) pos[i] = size - 7 - (n - 1 - i) * step;
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
            if ((i == 0 && j == 0) || (i == 0 && j == n - 1) || (i == n - 1 && j == 0)) continue;
            int cx = pos[j], cy = pos[i];
            for (int dy = -2; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++) {
                int d = Math.max(Math.abs(dx), Math.abs(dy));
                setFunc(m, f, cx + dx, cy + dy, d != 1);
            }
        }
        // 固定黑点（版本 1+）
        setFunc(m, f, 8, size - 8, true);
        // 格式信息区域先用 mask=0 占位，确保 placeData 不会把数据写进这些格子
        drawFormatBits(m, f, 0, ver);
        if (ver >= 7) drawVersionBits(m, f, ver);
    }

    private static void drawVersionBits(boolean[][] m, boolean[][] f, int ver) {
        int rem = ver;
        for (int i = 0; i < 12; i++) rem = (rem << 1) ^ ((rem >>> 11) * 0x1F25);
        int bits = ver << 12 | rem;
        int size = m.length;
        for (int i = 0; i < 18; i++) {
            boolean bit = ((bits >>> i) & 1) != 0;
            int a = size - 11 + i % 3, b = i / 3;
            setFunc(m, f, a, b, bit);
            setFunc(m, f, b, a, bit);
        }
    }

    private static void placeData(boolean[][] m, boolean[][] f, byte[] cw) {
        int size = m.length, idx = 0, bit = 0;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) right = 5;
            for (int vert = 0; vert < size; vert++) {
                for (int j = 0; j < 2; j++) {
                    int x = right - j;
                    boolean upward = ((right + 1) & 2) == 0;
                    int y = upward ? size - 1 - vert : vert;
                    if (!f[y][x] && idx < cw.length) {
                        m[y][x] = ((cw[idx] >>> (7 - bit)) & 1) != 0;
                        bit++;
                        if (bit == 8) { bit = 0; idx++; }
                    }
                }
            }
        }
    }

    private static boolean maskBit(int mask, int x, int y) {
        switch (mask) {
            case 0: return (x + y) % 2 == 0;
            case 1: return y % 2 == 0;
            case 2: return x % 3 == 0;
            case 3: return (x + y) % 3 == 0;
            case 4: return (x / 3 + y / 2) % 2 == 0;
            case 5: return x * y % 2 + x * y % 3 == 0;
            case 6: return (x * y % 2 + x * y % 3) % 2 == 0;
            default: return ((x + y) % 2 + x * y % 3) % 2 == 0;
        }
    }

    private static void applyMask(boolean[][] m, boolean[][] f, int mask) {
        for (int y = 0; y < m.length; y++) for (int x = 0; x < m.length; x++)
            if (!f[y][x] && maskBit(mask, x, y)) m[y][x] = !m[y][x];
    }

    private static void drawFormatBits(boolean[][] m, boolean[][] f, int mask, int ver) {
        int data = EC_FORMAT_BITS << 3 | mask;
        int rem = data;
        for (int i = 0; i < 10; i++) rem = (rem << 1) ^ ((rem >>> 9) * 0x537);
        int bits = (data << 10 | rem) ^ 0x5412;
        int size = m.length;
        for (int i = 0; i <= 5; i++) setFunc(m, f, 8, i, ((bits >>> i) & 1) != 0);
        setFunc(m, f, 8, 7, ((bits >>> 6) & 1) != 0);
        setFunc(m, f, 8, 8, ((bits >>> 7) & 1) != 0);
        setFunc(m, f, 7, 8, ((bits >>> 8) & 1) != 0);
        for (int i = 9; i < 15; i++) setFunc(m, f, 14 - i, 8, ((bits >>> i) & 1) != 0);
        for (int i = 0; i < 8; i++) setFunc(m, f, size - 1 - i, 8, ((bits >>> i) & 1) != 0);
        for (int i = 8; i < 15; i++) setFunc(m, f, 8, size - 15 + i, ((bits >>> i) & 1) != 0);
        setFunc(m, f, 8, size - 8, true);
    }

    /** 掩码惩罚分（N1/N2/N3/N4 简化但有效） */
    private static int penalty(boolean[][] m) {
        int n = m.length, p = 0;
        for (int y = 0; y < n; y++) {
            int run = 1, last = m[y][0] ? 1 : 0;
            for (int x = 1; x < n; x++) {
                int v = m[y][x] ? 1 : 0;
                if (v == last) run++; else { if (run >= 5) p += 3 + run - 5; run = 1; last = v; }
            }
            if (run >= 5) p += 3 + run - 5;
        }
        for (int x = 0; x < n; x++) {
            int run = 1, last = m[0][x] ? 1 : 0;
            for (int y = 1; y < n; y++) {
                int v = m[y][x] ? 1 : 0;
                if (v == last) run++; else { if (run >= 5) p += 3 + run - 5; run = 1; last = v; }
            }
            if (run >= 5) p += 3 + run - 5;
        }
        for (int y = 0; y < n - 1; y++) for (int x = 0; x < n - 1; x++) {
            boolean v = m[y][x];
            if (m[y][x + 1] == v && m[y + 1][x] == v && m[y + 1][x + 1] == v) p += 3;
        }
        for (int y = 0; y < n; y++) for (int x = 0; x < n - 6; x++) {
            if (m[y][x] && !m[y][x + 1] && m[y][x + 2] && m[y][x + 3] && m[y][x + 4]
                    && !m[y][x + 5] && m[y][x + 6]) p += 40;
        }
        for (int x = 0; x < n; x++) for (int y = 0; y < n - 6; y++) {
            if (m[y][x] && !m[y + 1][x] && m[y + 2][x] && m[y + 3][x] && m[y + 4][x]
                    && !m[y + 5][x] && m[y + 6][x]) p += 40;
        }
        int dark = 0;
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) if (m[y][x]) dark++;
        int ratio = Math.abs(dark * 20 - n * n * 10) / (n * n);
        p += ratio * 10;
        return p;
    }
}
