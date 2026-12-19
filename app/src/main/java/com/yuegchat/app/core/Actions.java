package com.yuegchat.app.core;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;

import com.yuegchat.app.ui.UiKit;

/**
 * 统一动作分发：快捷菜单、通信中心、工具箱、插件快捷动作共用的动作表。
 * 旧版动作逻辑塞在 HomeActivity 的 switch 里，别的入口只能复制粘贴 / 错跳。
 */
public final class Actions {

    public static final int CREATE_GROUP = 0, CREATE_TOPIC = 1, ADD_FRIEND_OR_GROUP = 2,
            SCAN = 3, SEND_FILE = 4, PAY = 5, SECURE_CALL = 6, NEW_TERMINAL = 7,
            INVITE = 8, SETTINGS = 9;

    private Actions() {}

    public static String[] labels() {
        return new String[]{"创建群聊", "创建社区话题", "加好友 / 群", "扫一扫", "传文件",
                "收付款", "发起加密通话", "新建终端会话", "分享邀请链接", "设置中心"};
    }

    public static String[] icons() {
        return new String[]{Icons.GROUP, Icons.TOPIC, Icons.ADD, Icons.SCAN, Icons.FILE,
                Icons.PAY, Icons.SECURE, Icons.TERMINAL, Icons.INVITE, Icons.SETTINGS};
    }

    /** 按语义名执行，供路由/插件/工具箱复用 */
    public static void run(Activity a, String route) {
        if (a == null || route == null) return;
        run(a, routeIndex(route));
    }

    public static int routeIndex(String route) {
        if ("group".equals(route)) return CREATE_GROUP;
        if ("topic".equals(route)) return CREATE_TOPIC;
        if ("add_friend".equals(route)) return ADD_FRIEND_OR_GROUP;
        if ("scan".equals(route)) return SCAN;
        if ("file".equals(route)) return SEND_FILE;
        if ("pay".equals(route)) return PAY;
        if ("secure".equals(route)) return SECURE_CALL;
        if ("terminal".equals(route)) return NEW_TERMINAL;
        if ("invite".equals(route)) return INVITE;
        if ("settings".equals(route)) return SETTINGS;
        return -1;
    }

    public static void run(Activity a, int id) {
        if (a == null || a.isFinishing()) return;
        try {
            switch (id) {
                case CREATE_GROUP: {
                    Bundle b = new Bundle(); b.putBoolean("action_create", true);
                    Router.go(a, "group", b); break;
                }
                case CREATE_TOPIC: {
                    Bundle b = new Bundle(); b.putBoolean("action_create", true);
                    Router.go(a, "topic", b); break;
                }
                case ADD_FRIEND_OR_GROUP: {
                    new AlertDialog.Builder(a).setTitle("加好友 / 群")
                            .setItems(new String[]{"➕ 添加好友（按账号）", "👥 加入本地群（按群号）", "📋 群聊中心"},
                                    new DialogInterface.OnClickListener() {
                                        @Override public void onClick(DialogInterface d, int w) {
                                            if (w == 0) Router.go(a, "add_friend");
                                            else {
                                                Bundle b = new Bundle();
                                                if (w == 1) b.putBoolean("action_join", true);
                                                Router.go(a, "group", b);
                                            }
                                        }
                                    }).setNegativeButton("取消", null).show();
                    break;
                }
                case SCAN: {
                    Bundle b = new Bundle(); b.putBoolean("auto_scan", true);
                    Router.go(a, "scan", b); break;
                }
                case SEND_FILE: Router.go(a, "file"); break;
                case PAY: Router.go(a, "pay"); break;
                case SECURE_CALL: Router.go(a, "secure"); break;
                case NEW_TERMINAL: {
                    Bundle b = new Bundle(); b.putBoolean("new_session", true);
                    Router.go(a, "terminal", b); break;
                }
                case INVITE: Router.go(a, "invite"); break;
                case SETTINGS: Router.go(a, "settings"); break;
                default: UiKit.toast(a, "未知动作");
            }
        } catch (Throwable t) {
            AppLog.e("Actions.run", t);
            UiKit.toast(a, "打开失败：" + t.getClass().getSimpleName());
        }
    }
}
