package com.yuegchat.app.plugins;

/**
 * 插件通道标记与使用场景：说明每个插件依赖哪条 shell 通道、该在哪个页面用。
 * 解决「装完插件没有效果、不知道怎么用、看不出依赖哪个通道」的问题。
 */
public final class PluginChannels {

    private PluginChannels() {}

    private static final String[] TERMINAL = {
            "com.yuegchat.terminal", "com.yuegchat.scripts", "com.yuegchat.deviceinfo",
            "com.yuegchat.perf", "com.yuegchat.shizuku", "com.yuegchat.logger",
            "com.yuegchat.wireless", "com.yuegchat.shellsafe"
    };
    private static final String[] CHAT = {
            "com.yuegchat.quickreply", "com.yuegchat.chatstats", "com.yuegchat.sticker",
            "com.yuegchat.mention", "com.yuegchat.wordcount", "com.yuegchat.chatbackup"
    };
    private static final String[] PROFILE = {
            "com.yuegchat.theme", "com.yuegchat.avatar", "com.yuegchat.member",
            "com.yuegchat.backup", "com.yuegchat.privacy", "com.yuegchat.notify",
            "com.yuegchat.profilecard", "com.yuegchat.hello"
    };
    private static final String[] MOMENTS = {
            "com.yuegchat.contacts", "com.yuegchat.moments", "com.yuegchat.mood",
            "com.yuegchat.community"
    };
    private static final String[] NETWORK = {
            "com.yuegchat.qrcode", "com.yuegchat.qrlogin", "com.yuegchat.paycode",
            "com.yuegchat.netstatus", "com.yuegchat.nearby", "com.yuegchat.netmsg"
    };

    private static boolean in(String[] arr, String id) {
        if (id == null) return false;
        for (String s : arr) if (s.equals(id)) return true;
        return false;
    }

    /** 使用场景：终端 / 聊天 / 我的 / 动态 / 二维码与联网 / 全局 */
    public static String scene(String id) {
        if (in(TERMINAL, id)) return "终端";
        if (in(CHAT, id)) return "聊天";
        if (in(PROFILE, id)) return "我的";
        if (in(MOMENTS, id)) return "动态";
        if (in(NETWORK, id)) return "二维码/联网";
        return "全局";
    }

    public static String sceneTag(String id) { return "[" + scene(id) + "]"; }

    /** 返回通道标签数组，至少含「本地」 */
    public static String[] tags(String id) {
        if (id == null) return new String[]{"本地"};
        if (in(TERMINAL, id)) return new String[]{"Shizuku", "ADB", "内置无线调试"};
        if (id.equals("com.yuegchat.backup") || id.equals("com.yuegchat.privacy")
                || id.equals("com.yuegchat.notify") || id.equals("com.yuegchat.netstatus")
                || id.equals("com.yuegchat.nearby") || id.equals("com.yuegchat.netmsg"))
            return new String[]{"本地", "联网"};
        return new String[]{"本地"};
    }

    /** 是否依赖任一 shell 通道 */
    public static boolean needsShell(String id) {
        String[] t = tags(id);
        for (String s : t) if (s.equals("Shizuku") || s.equals("ADB") || s.equals("内置无线调试")) return true;
        return false;
    }

    public static String tagLine(String id) {
        StringBuilder sb = new StringBuilder();
        for (String t : tags(id)) sb.append("[").append(t).append("] ");
        return sb.toString().trim();
    }

    /** 安装后怎么用：按通道与场景给出具体路径 */
    public static String usage(String id, String name) {
        StringBuilder sb = new StringBuilder();
        sb.append("「").append(name).append("」使用说明\n\n");
        sb.append("使用场景：").append(scene(id)).append('\n');
        sb.append("通道标记：").append(tagLine(id)).append('\n');
        if (needsShell(id)) {
            sb.append("依赖 shell 通道，请先任选一条获取权限：\n")
              .append("  · 终端工具箱 → 内置无线调试 → 通知栏输码 / App 内直接输码\n")
              .append("  · 终端工具箱 → Shizuku 增强 → 一键申请授权\n")
              .append("  · 已有 root 可在工具箱「已有 root 通道」手动开启\n\n");
        } else {
            sb.append("只需要本地数据，不依赖任何提权通道。\n\n");
        }
        sb.append("操作步骤：\n")
          .append("  1. 插件市场点「安装」→ 自动生成 plugin.json + main.js 并启用\n")
          .append("  2. 在「我的 → 我的插件」或聊天页 🧩 按钮打开插件快捷动作，点一下立即生效\n")
          .append("  3. 插件管理页可启用 / 禁用 / 卸载 / 导出 .ycplugin\n\n")
          .append("本版插件框架没有 JS 运行时引擎：插件的 main.js 只做入口检查，\n")
          .append("实际效果由 App 内的动作引擎按插件 ID 执行（写本地库 / 切主题 / 生成码 /\n")
          .append("经 ShellHub 执行只读命令），危险命令一律拦截。");
        return sb.toString();
    }
}
