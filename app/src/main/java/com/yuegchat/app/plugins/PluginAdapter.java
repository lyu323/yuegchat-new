package com.yuegchat.app.plugins;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import com.yuegchat.app.R;
import java.util.List;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class PluginAdapter extends BaseAdapter {
    private final Context context;
    private final LayoutInflater inflater;
    private final List<PluginInfo> plugins;

    @Override // android.widget.Adapter
    public long getItemId(int i) {
        return i;
    }

    public PluginAdapter(Context context, List<PluginInfo> list) {
        this.context = context;
        this.plugins = list;
        this.inflater = LayoutInflater.from(context);
    }

    @Override // android.widget.Adapter
    public int getCount() {
        return this.plugins.size();
    }

    @Override // android.widget.Adapter
    public Object getItem(int i) {
        return this.plugins.get(i);
    }

    @Override // android.widget.Adapter
    public View getView(int i, View view, ViewGroup viewGroup) {
        ViewHolder viewHolder;
        if (view == null) {
            view = this.inflater.inflate(R.layout.item_plugin, viewGroup, false);
            viewHolder = new ViewHolder();
            viewHolder.tvName = (TextView) view.findViewById(R.id.tv_plugin_name);
            viewHolder.tvVersion = (TextView) view.findViewById(R.id.tv_plugin_version);
            viewHolder.tvStatus = (TextView) view.findViewById(R.id.tv_plugin_status);
            viewHolder.btnEnable = (Button) view.findViewById(R.id.btn_enable);
            viewHolder.btnDisable = (Button) view.findViewById(R.id.btn_disable);
            viewHolder.btnUninstall = (Button) view.findViewById(R.id.btn_uninstall);
            view.setTag(viewHolder);
        } else {
            viewHolder = (ViewHolder) view.getTag();
        }
        final PluginInfo pluginInfo = this.plugins.get(i);
        viewHolder.tvName.setText(pluginInfo.name);
        viewHolder.tvVersion.setText("版本: " + pluginInfo.version);
        viewHolder.tvStatus.setText(pluginInfo.enable ? "✓ 已启用" : "○ 已禁用");
        viewHolder.tvStatus.setTextColor(pluginInfo.enable ? -11751600 : -6381922);
        viewHolder.btnEnable.setEnabled(!pluginInfo.enable);
        viewHolder.btnDisable.setEnabled(pluginInfo.enable);
        viewHolder.btnEnable.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.plugins.PluginAdapter$$ExternalSyntheticLambda1
            @Override // android.view.View.OnClickListener
            public final void onClick(View view2) {
                PluginAdapter.this.m151lambda$getView$0$comyuegchatapppluginsPluginAdapter(pluginInfo, view2);
            }
        });
        viewHolder.btnDisable.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.plugins.PluginAdapter$$ExternalSyntheticLambda2
            @Override // android.view.View.OnClickListener
            public final void onClick(View view2) {
                PluginAdapter.this.m152lambda$getView$1$comyuegchatapppluginsPluginAdapter(pluginInfo, view2);
            }
        });
        viewHolder.btnUninstall.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.plugins.PluginAdapter$$ExternalSyntheticLambda3
            @Override // android.view.View.OnClickListener
            public final void onClick(View view2) {
                PluginAdapter.this.m153lambda$getView$2$comyuegchatapppluginsPluginAdapter(pluginInfo, view2);
            }
        });
        return view;
    }

    /* renamed from: lambda$getView$0$com-yuegchat-app-plugins-PluginAdapter, reason: not valid java name */
    public /* synthetic */ void m151lambda$getView$0$comyuegchatapppluginsPluginAdapter(PluginInfo pluginInfo, View view) {
        PluginManager.getInstance(this.context).enablePlugin(pluginInfo.id);
        notifyDataSetChanged();
        Toast.makeText(this.context, "已启用: " + pluginInfo.name, 0).show();
    }

    /* renamed from: lambda$getView$1$com-yuegchat-app-plugins-PluginAdapter, reason: not valid java name */
    public /* synthetic */ void m152lambda$getView$1$comyuegchatapppluginsPluginAdapter(PluginInfo pluginInfo, View view) {
        PluginManager.getInstance(this.context).disablePlugin(pluginInfo.id);
        notifyDataSetChanged();
        Toast.makeText(this.context, "已禁用: " + pluginInfo.name, 0).show();
    }

    /* renamed from: lambda$getView$2$com-yuegchat-app-plugins-PluginAdapter, reason: not valid java name */
    public /* synthetic */ void m153lambda$getView$2$comyuegchatapppluginsPluginAdapter(PluginInfo pluginInfo, View view) {
        showUninstallDialog(pluginInfo);
    }

    private void showUninstallDialog(final PluginInfo pluginInfo) {
        new AlertDialog.Builder(this.context).setTitle("确认卸载").setMessage("确定要卸载插件 \"" + pluginInfo.name + "\" 吗？").setPositiveButton("卸载", new DialogInterface.OnClickListener() { // from class: com.yuegchat.app.plugins.PluginAdapter$$ExternalSyntheticLambda0
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i) {
                PluginAdapter.this.m154xcc31d83d(pluginInfo, dialogInterface, i);
            }
        }).setNegativeButton("取消", (DialogInterface.OnClickListener) null).show();
    }

    /* renamed from: lambda$showUninstallDialog$3$com-yuegchat-app-plugins-PluginAdapter, reason: not valid java name */
    public /* synthetic */ void m154xcc31d83d(PluginInfo pluginInfo, DialogInterface dialogInterface, int i) {
        PluginManager.getInstance(this.context).uninstallPlugin(pluginInfo.id);
        this.plugins.remove(pluginInfo);
        notifyDataSetChanged();
        Toast.makeText(this.context, "已卸载: " + pluginInfo.name, 0).show();
    }

    private static class ViewHolder {
        Button btnDisable;
        Button btnEnable;
        Button btnUninstall;
        TextView tvName;
        TextView tvStatus;
        TextView tvVersion;

        private ViewHolder() {
        }
    }
}
