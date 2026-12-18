package com.yuegchat.app.utils;

import android.content.Context;
import android.database.Cursor;
import com.yuegchat.app.database.DatabaseHelper;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class AccountGenerator {
    public static String generateNextAccountId(Context context) {
        String str;
        int i;
        Cursor rawQuery = DatabaseHelper.getInstance(context).getReadableDatabase().rawQuery("SELECT MAX(account_id) as max_id FROM users", null);
        if (!rawQuery.moveToFirst() || (str = rawQuery.getString(rawQuery.getColumnIndex("max_id"))) == null || str.isEmpty()) {
            str = "teg00000000";
        }
        rawQuery.close();
        if (str.startsWith("teg") && str.length() > 3) {
            try {
                i = Integer.parseInt(str.substring(3));
            } catch (NumberFormatException unused) {
            }
            return String.format("%s%08d", "teg", Integer.valueOf(i + 1));
        }
        i = 0;
        return String.format("%s%08d", "teg", Integer.valueOf(i + 1));
    }
}
