package com.yuegchat.app.plugins;

/**
 * 插件通道标记：哪些插件依赖 Shizuku / ADB / 内置无线调试，安装后怎么用。
 * 解决「装完插件没有效果、不知道怎么用、看不出依赖哪个通道」的问题。
 */
public final class PluginChannels {

    private PluginChannels() {}

    /** 返回通道标签数组，至少含「本地」 */
    public static String[] tags(String id) {
        if (id == null) return new String[]{"本地"};
        if (id.endsWith("terminal") || id.endsWith("scripts") || id.endsWith("perf")
                || id.endsWith("deviceinfo") || id.endsWith("shizuku") || id.endsWith("logger"))
            return new String[]{"Shizuku", "ADB", "内置无线调试"};
        if (id.endsWith("backup") || id.endsWith("privacy") || id.endsWith("notify"))
            return new String[]{"本地", "Shizuku"};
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

    /** 安装后怎么用：按通道给出具体路径 */
    public static String usage(String id, String name) {
        StringBuilder sb = new StringBuilder();
        sb.append("「").append(name).append("」使用说明\n\n");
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
          .append("  2. 插件管理页可启用 / 禁用 / 卸载 / 导出 .ycplugin\n")
          .append("  3. 需要执行命令的插件：到「终端工具箱 → 运维脚本库」执行只读命令，\n")
          .append("     或在插件管理点「使用」查看该插件的脚本入口\n\n")
          .append("注意：本版插件框架没有 JS 运行时引擎，会读取 main.js 做入口检查与状态输出，\n")
          .append("桥接 execShell 经 ShellHub 真执行只读命令；危险命令一律拦截。");
        return sb.toString();
    }
}
