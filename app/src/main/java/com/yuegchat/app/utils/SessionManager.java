package com.yuegchat.app.utils;

import android.content.Context;
import android.content.SharedPreferences;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class SessionManager {
    private static final String KEY_ACCOUNT_ID = "account_id";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_IS_LOGGED_IN = "is_logged_in";
    private static final String KEY_LAST_ACCOUNT_ID = "last_account_id";
    private static final String KEY_PASSWORD_HASH = "password_hash";
    private static final String KEY_USERNAME = "username";
    private static final String PREF_NAME = "yuegchat_session";
    private static SessionManager instance;
    private SharedPreferences.Editor editor;
    private SharedPreferences prefs;

    private SessionManager(Context context) {
        SharedPreferences sharedPreferences = context.getSharedPreferences(PREF_NAME, 0);
        this.prefs = sharedPreferences;
        this.editor = sharedPreferences.edit();
    }

    public static synchronized SessionManager getInstance(Context context) {
        SessionManager sessionManager;
        synchronized (SessionManager.class) {
            if (instance == null) {
                instance = new SessionManager(context.getApplicationContext());
            }
            sessionManager = instance;
        }
        return sessionManager;
    }

    public void createLoginSession(String str, String str2, String str3, String str4) {
        this.editor.putBoolean(KEY_IS_LOGGED_IN, true);
        this.editor.putString("account_id", str);
        this.editor.putString("email", str2);
        this.editor.putString("username", str3);
        this.editor.putString("password_hash", str4);
        this.editor.putString(KEY_LAST_ACCOUNT_ID, str);
        this.editor.apply();
    }

    public void logout() {
        String accountId = getAccountId();
        this.editor.clear();
        this.editor.putString(KEY_LAST_ACCOUNT_ID, accountId);
        this.editor.apply();
    }

    public boolean isLoggedIn() {
        return true;  // 本地免注册：恒为已登录
    }

    public String getAccountId() {
        return this.prefs.getString("account_id", "teg00000000");
    }

    public String getEmail() {
        return this.prefs.getString("email", "");
    }

    public String getUsername() {
        return this.prefs.getString("username", "YUegChat");
    }

    public String getPasswordHash() {
        return this.prefs.getString("password_hash", "");
    }

    public String getLastAccountId() {
        return this.prefs.getString(KEY_LAST_ACCOUNT_ID, "");
    }

    public void updateUsername(String str) {
        this.editor.putString("username", str);
        this.editor.apply();
    }

    public void updatePasswordHash(String str) {
        this.editor.putString("password_hash", str);
        this.editor.apply();
    }

    public void updateEmail(String str) {
        this.editor.putString("email", str);
        this.editor.apply();
    }
}
