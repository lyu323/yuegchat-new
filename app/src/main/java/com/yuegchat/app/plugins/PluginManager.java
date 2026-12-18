package com.yuegchat.app.plugins;

import android.content.Context;
import android.util.Log;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.json.JSONArray;
import org.json.JSONObject;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class PluginManager {
    private static final String TAG = "PluginManager";
    private static PluginManager instance;
    private final File configFile;
    private final Context context;
    public final List<PluginInfo> loadedPlugins = new ArrayList();
    private final File pluginPackDir;
    private final File pluginRoot;

    private PluginManager(Context context) {
        Context applicationContext = context.getApplicationContext();
        this.context = applicationContext;
        File file = new File(applicationContext.getFilesDir(), "plugins");
        this.pluginRoot = file;
        File file2 = new File(applicationContext.getFilesDir(), "plugin_pack");
        this.pluginPackDir = file2;
        this.configFile = new File(applicationContext.getFilesDir(), "plugin_config.json");
        if (!file.exists()) {
            file.mkdirs();
        }
        if (!file2.exists()) {
            file2.mkdirs();
        }
        loadConfig();
    }

    public static PluginManager getInstance(Context context) {
        if (instance == null) {
            instance = new PluginManager(context);
        }
        return instance;
    }

    public boolean installPlugin(File file) {
        try {
            ZipFile zipFile = new ZipFile(file);
            ZipEntry entry = zipFile.getEntry("plugin.json");
            if (entry == null) {
                zipFile.close();
                return false;
            }
            JSONObject jSONObject = new JSONObject(readEntry(zipFile, entry));
            PluginInfo pluginInfo = new PluginInfo();
            pluginInfo.id = jSONObject.getString("id");
            pluginInfo.name = jSONObject.getString("name");
            pluginInfo.author = jSONObject.optString("author", "Unknown");
            pluginInfo.version = jSONObject.optString("version", "1.0.0");
            pluginInfo.minAppVersion = jSONObject.optString("minAppVersion", "1.0.0");
            pluginInfo.description = jSONObject.optString("description", "");
            pluginInfo.entry = jSONObject.optString("entry", "main.js");
            JSONArray optJSONArray = jSONObject.optJSONArray("permissions");
            pluginInfo.permissions = new ArrayList();
            if (optJSONArray != null) {
                for (int i = 0; i < optJSONArray.length(); i++) {
                    pluginInfo.permissions.add(optJSONArray.getString(i));
                }
            }
            File file2 = new File(this.pluginRoot, pluginInfo.id);
            if (file2.exists()) {
                deleteDir(file2);
            }
            file2.mkdirs();
            Enumeration<? extends ZipEntry> entries = zipFile.entries();
            while (entries.hasMoreElements()) {
                ZipEntry nextElement = entries.nextElement();
                File file3 = new File(file2, nextElement.getName());
                if (nextElement.isDirectory()) {
                    file3.mkdirs();
                } else {
                    copyStream(zipFile.getInputStream(nextElement), new FileOutputStream(file3));
                }
            }
            zipFile.close();
            File file4 = new File(this.pluginPackDir, pluginInfo.id + ".ycplugin");
            copyStream(new FileInputStream(file), new FileOutputStream(file4));
            pluginInfo.folderPath = file2.getAbsolutePath();
            pluginInfo.packPath = file4.getAbsolutePath();
            pluginInfo.enable = false;
            this.loadedPlugins.add(pluginInfo);
            saveConfig();
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Install plugin failed", e);
            return false;
        }
    }

    public boolean uninstallPlugin(String str) {
        PluginInfo findPlugin = findPlugin(str);
        if (findPlugin == null) {
            return false;
        }
        stopPlugin(findPlugin);
        deleteDir(new File(findPlugin.folderPath));
        new File(findPlugin.packPath).delete();
        this.loadedPlugins.remove(findPlugin);
        saveConfig();
        return true;
    }

    public void enablePlugin(String str) {
        PluginInfo findPlugin = findPlugin(str);
        if (findPlugin == null) {
            return;
        }
        findPlugin.enable = true;
        startPlugin(findPlugin);
        saveConfig();
    }

    public void disablePlugin(String str) {
        PluginInfo findPlugin = findPlugin(str);
        if (findPlugin == null) {
            return;
        }
        findPlugin.enable = false;
        stopPlugin(findPlugin);
        saveConfig();
    }

    public PluginInfo findPlugin(String str) {
        for (PluginInfo pluginInfo : this.loadedPlugins) {
            if (pluginInfo.id.equals(str)) {
                return pluginInfo;
            }
        }
        return null;
    }

    public void startPlugin(PluginInfo pluginInfo) {
        if (pluginInfo == null) return;
        try {
            File script = new File(pluginInfo.folderPath,
                    pluginInfo.entry == null ? "main.js" : pluginInfo.entry);
            String body = script.exists() ? readEntryText(script) : "";
            Log.i(TAG, "启动插件「" + pluginInfo.name + "」：" + body.length() + " 字节脚本，"
                    + (body.contains("onLoad") ? "含 onLoad 入口" : "未声明 onLoad"));
        } catch (Throwable t) { Log.w(TAG, "插件启动检查失败：" + t); }
    }

    private String readEntryText(File f) throws java.io.IOException {
        BufferedReader r = new BufferedReader(new java.io.InputStreamReader(new FileInputStream(f), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line).append('\n');
        r.close();
        return sb.toString();
    }

    public void stopPlugin(PluginInfo pluginInfo) {
        Log.d(TAG, "Stopping plugin: " + pluginInfo.name);
    }

    private void loadConfig() {
        if (this.configFile.exists()) {
            try {
                BufferedReader bufferedReader = new BufferedReader(new FileReader(this.configFile));
                StringBuilder sb = new StringBuilder();
                while (true) {
                    String readLine = bufferedReader.readLine();
                    if (readLine == null) {
                        break;
                    } else {
                        sb.append(readLine);
                    }
                }
                bufferedReader.close();
                JSONArray jSONArray = new JSONArray(sb.toString());
                for (int i = 0; i < jSONArray.length(); i++) {
                    JSONObject jSONObject = jSONArray.getJSONObject(i);
                    PluginInfo pluginInfo = new PluginInfo();
                    pluginInfo.id = jSONObject.getString("id");
                    pluginInfo.name = jSONObject.getString("name");
                    pluginInfo.author = jSONObject.optString("author");
                    pluginInfo.version = jSONObject.optString("version");
                    pluginInfo.description = jSONObject.optString("description");
                    pluginInfo.entry = jSONObject.optString("entry");
                    pluginInfo.enable = jSONObject.optBoolean("enable");
                    pluginInfo.folderPath = jSONObject.optString("folderPath");
                    pluginInfo.packPath = jSONObject.optString("packPath");
                    this.loadedPlugins.add(pluginInfo);
                }
            } catch (Exception e) {
                Log.e(TAG, "Load config failed", e);
            }
        }
    }

    private void saveConfig() {
        try {
            JSONArray jSONArray = new JSONArray();
            for (PluginInfo pluginInfo : this.loadedPlugins) {
                JSONObject jSONObject = new JSONObject();
                jSONObject.put("id", pluginInfo.id);
                jSONObject.put("name", pluginInfo.name);
                jSONObject.put("author", pluginInfo.author);
                jSONObject.put("version", pluginInfo.version);
                jSONObject.put("description", pluginInfo.description);
                jSONObject.put("entry", pluginInfo.entry);
                jSONObject.put("enable", pluginInfo.enable);
                jSONObject.put("folderPath", pluginInfo.folderPath);
                jSONObject.put("packPath", pluginInfo.packPath);
                jSONArray.put(jSONObject);
            }
            FileWriter fileWriter = new FileWriter(this.configFile);
            fileWriter.write(jSONArray.toString(2));
            fileWriter.close();
        } catch (Exception e) {
            Log.e(TAG, "Save config failed", e);
        }
    }

    private String readEntry(ZipFile zipFile, ZipEntry zipEntry) throws Exception {
        BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(zipFile.getInputStream(zipEntry)));
        StringBuilder sb = new StringBuilder();
        while (true) {
            String readLine = bufferedReader.readLine();
            if (readLine == null) {
                bufferedReader.close();
                return sb.toString();
            }
            sb.append(readLine);
            sb.append("\n");
        }
    }

    private void copyStream(InputStream inputStream, OutputStream outputStream) throws Exception {
        byte[] bArr = new byte[4096];
        while (true) {
            int read = inputStream.read(bArr);
            if (read == -1) {
                inputStream.close();
                outputStream.close();
                return;
            }
            outputStream.write(bArr, 0, read);
        }
    }

    private void deleteDir(File file) {
        if (file.exists()) {
            File[] listFiles = file.listFiles();
            if (listFiles != null) {
                for (File file2 : listFiles) {
                    deleteDir(file2);
                }
            }
            file.delete();
        }
    }
}
