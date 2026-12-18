package com.yuegchat.app.activities;

import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.yuegchat.app.database.DatabaseHelper;
import com.yuegchat.app.utils.SessionManager;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class EditProfileActivity extends AppCompatActivity {
    private static final int PICK_IMAGE = 100;
    private String avatarPath = "";
    private ImageView avatarPreview;
    private String currentAccount;
    private EditText nameInput;
    private EditText sigInput;

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, androidx.core.app.ComponentActivity, android.app.Activity
    protected void onCreate(Bundle bundle) {
        CharSequence charSequence;
        CharSequence charSequence2;
        super.onCreate(bundle);
        this.currentAccount = SessionManager.getInstance(this).getAccountId();
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setBackgroundColor(Color.parseColor("#0A0E17"));
        linearLayout.setPadding(40, 80, 40, 32);
        linearLayout.setGravity(1);
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(linearLayout);
        setContentView(scrollView);
        TextView textView = new TextView(this);
        textView.setText("编辑资料");
        textView.setTextSize(24.0f);
        textView.setTextColor(Color.parseColor("#00E5FF"));
        textView.setTypeface(null, 1);
        textView.setGravity(17);
        linearLayout.addView(textView);
        this.avatarPreview = new ImageView(this);
        int dp = dp(160);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(dp, dp);
        layoutParams.topMargin = 32;
        layoutParams.bottomMargin = 20;
        layoutParams.gravity = 17;
        this.avatarPreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        this.avatarPreview.setClipToOutline(true);
        this.avatarPreview.setOutlineProvider(new ViewOutlineProvider() { // from class: com.yuegchat.app.activities.EditProfileActivity.1
            @Override // android.view.ViewOutlineProvider
            public void getOutline(View view, Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColors(new int[]{Color.parseColor("#00E5FF"), Color.parseColor("#7C4DFF")});
        gradientDrawable.setShape(1);
        this.avatarPreview.setBackground(gradientDrawable);
        linearLayout.addView(this.avatarPreview, layoutParams);
        TextView textView2 = new TextView(this);
        textView2.setText("更换头像");
        textView2.setTextColor(Color.parseColor("#00E5FF"));
        textView2.setGravity(17);
        textView2.setTextSize(13.0f);
        textView2.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.EditProfileActivity$$ExternalSyntheticLambda0
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                EditProfileActivity.this.m52xe9f25b45(view);
            }
        });
        linearLayout.addView(textView2);
        final DatabaseHelper databaseHelper = DatabaseHelper.getInstance(this);
        Cursor userByAccount = databaseHelper.getUserByAccount(this.currentAccount);
        if (userByAccount.moveToFirst()) {
            charSequence = userByAccount.getString(userByAccount.getColumnIndex(DatabaseHelper.COL_USERNAME));
            charSequence2 = userByAccount.getString(userByAccount.getColumnIndex(DatabaseHelper.COL_SIGNATURE));
            this.avatarPath = userByAccount.getString(userByAccount.getColumnIndex(DatabaseHelper.COL_AVATAR_PATH));
        } else {
            charSequence = "";
            charSequence2 = charSequence;
        }
        userByAccount.close();
        if (!this.avatarPath.isEmpty()) {
            try {
                this.avatarPreview.setImageURI(Uri.parse(this.avatarPath));
            } catch (Exception unused) {
                this.avatarPath = "";
            }
        }
        EditText makeInput = makeInput("用户名字");
        this.nameInput = makeInput;
        makeInput.setText(charSequence);
        EditText makeInput2 = makeInput("个性签名");
        this.sigInput = makeInput2;
        makeInput2.setText(charSequence2);
        linearLayout.addView(this.nameInput);
        linearLayout.addView(this.sigInput);
        Button button = new Button(this);
        button.setText("保存");
        button.setTextColor(Color.parseColor("#0A0E17"));
        button.setTextSize(16.0f);
        button.setTypeface(null, 1);
        button.setBackground(makeGradient());
        button.setPadding(0, 32, 0, 32);
        button.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.activities.EditProfileActivity$$ExternalSyntheticLambda1
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                EditProfileActivity.this.m53xe97bf546(databaseHelper, view);
            }
        });
        linearLayout.addView(button, new LinearLayout.LayoutParams(-1, -2));
    }

    /* renamed from: lambda$onCreate$0$com-yuegchat-app-activities-EditProfileActivity, reason: not valid java name */
    public /* synthetic */ void m52xe9f25b45(View view) {
        startActivityForResult(new Intent("android.intent.action.PICK", MediaStore.Images.Media.EXTERNAL_CONTENT_URI), 100);
    }

    /* renamed from: lambda$onCreate$1$com-yuegchat-app-activities-EditProfileActivity, reason: not valid java name */
    public /* synthetic */ void m53xe97bf546(DatabaseHelper databaseHelper, View view) {
        String trim = this.nameInput.getText().toString().trim();
        String trim2 = this.sigInput.getText().toString().trim();
        if (trim.isEmpty()) {
            Toast.makeText(this, "用户名字不能为空", 0).show();
            return;
        }
        databaseHelper.updateUserProfile(this.currentAccount, trim, trim2, this.avatarPath);
        SessionManager.getInstance(this).updateUsername(trim);
        Toast.makeText(this, "保存成功", 0).show();
        finish();
    }

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, android.app.Activity
    protected void onActivityResult(int i, int i2, Intent intent) {
        Uri data;
        super.onActivityResult(i, i2, intent);
        if (i != 100 || i2 != -1 || intent == null || (data = intent.getData()) == null) {
            return;
        }
        this.avatarPath = data.toString();
        this.avatarPreview.setImageURI(data);
    }

    private EditText makeInput(String str) {
        EditText editText = new EditText(this);
        editText.setHint(str);
        editText.setHintTextColor(Color.parseColor("#44FFFFFF"));
        editText.setTextColor(-1);
        editText.setBackground(makeBg());
        editText.setPadding(32, 28, 32, 28);
        editText.setSingleLine(true);
        editText.setTextSize(15.0f);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.bottomMargin = 12;
        editText.setLayoutParams(layoutParams);
        return editText;
    }

    private Drawable makeBg() {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(Color.parseColor("#1E2838"));
        gradientDrawable.setCornerRadius(32.0f);
        gradientDrawable.setStroke(1, Color.parseColor("#3300E5FF"));
        return gradientDrawable;
    }

    private Drawable makeGradient() {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColors(new int[]{Color.parseColor("#00E5FF"), Color.parseColor("#7C4DFF")});
        gradientDrawable.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        gradientDrawable.setCornerRadius(32.0f);
        return gradientDrawable;
    }

    private Drawable makeCircle() {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColors(new int[]{Color.parseColor("#00E5FF"), Color.parseColor("#7C4DFF")});
        gradientDrawable.setShape(1);
        return gradientDrawable;
    }

    private int dp(int i) {
        return (int) (i * getResources().getDisplayMetrics().density);
    }
}
