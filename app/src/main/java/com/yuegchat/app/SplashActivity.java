package com.yuegchat.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.ItemTouchHelper;
import com.yuegchat.app.SplashActivity;
import com.yuegchat.app.activities.HomeActivity;
import com.yuegchat.app.activities.LoginActivity;
import com.yuegchat.app.utils.SessionManager;
import java.lang.reflect.Array;
import java.util.Random;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class SplashActivity extends AppCompatActivity {
    private FrameLayout rootLayout;

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, androidx.core.app.ComponentActivity, android.app.Activity
    protected void onCreate(Bundle bundle) {
        LinearLayout linearLayout;
        super.onCreate(bundle);
        getWindow().setFlags(1024, 1024);
        getWindow().getDecorView().setSystemUiVisibility(1028);
        FrameLayout frameLayout = new FrameLayout(this);
        this.rootLayout = frameLayout;
        frameLayout.setBackgroundColor(Color.parseColor("#0A0E17"));
        this.rootLayout.addView(new ParticleView(this));
        LinearLayout linearLayout2 = new LinearLayout(this);
        int i = 1;
        linearLayout2.setOrientation(1);
        linearLayout2.setGravity(17);
        LinearLayout linearLayout3 = new LinearLayout(this);
        int dp = dp(100);
        linearLayout3.setLayoutParams(new LinearLayout.LayoutParams(dp, dp));
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColors(new int[]{Color.parseColor("#00E5FF"), Color.parseColor("#7C4DFF")});
        gradientDrawable.setShape(1);
        linearLayout3.setBackground(gradientDrawable);
        linearLayout3.setGravity(17);
        TextView textView = new TextView(this);
        textView.setText("🔒");
        textView.setTextSize(42.0f);
        textView.setGravity(17);
        linearLayout3.addView(textView);
        linearLayout2.addView(linearLayout3);
        LinearLayout linearLayout4 = new LinearLayout(this);
        int dp2 = dp(120);
        linearLayout4.setLayoutParams(new LinearLayout.LayoutParams(dp2, dp2));
        GradientDrawable gradientDrawable2 = new GradientDrawable();
        gradientDrawable2.setStroke(dp(2), Color.parseColor("#4400E5FF"));
        gradientDrawable2.setShape(1);
        gradientDrawable2.setColor(0);
        linearLayout4.setBackground(gradientDrawable2);
        linearLayout3.setScaleX(0.0f);
        linearLayout3.setScaleY(0.0f);
        linearLayout3.setAlpha(0.0f);
        linearLayout3.animate().scaleX(1.0f).scaleY(1.0f).alpha(1.0f).setDuration(800L).setInterpolator(new OvershootInterpolator(0.5f)).start();
        linearLayout4.setScaleX(0.0f);
        linearLayout4.setScaleY(0.0f);
        linearLayout4.setAlpha(0.0f);
        linearLayout4.setX(-dp(10));
        linearLayout4.setY(-dp(10));
        linearLayout4.animate().scaleX(1.0f).scaleY(1.0f).alpha(0.6f).setDuration(1000L).setStartDelay(200L).start();
        LinearLayout linearLayout5 = new LinearLayout(this);
        linearLayout5.setOrientation(0);
        linearLayout5.setGravity(17);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.topMargin = dp(16);
        linearLayout5.setLayoutParams(layoutParams);
        int i2 = 0;
        while (true) {
            linearLayout = linearLayout5;
            if (i2 >= 8) {
                break;
            }
            TextView textView2 = new TextView(this);
            textView2.setText(String.valueOf("YUegChat".charAt(i2)));
            textView2.setTextSize(36.0f);
            textView2.setTextColor(Color.parseColor("#00E5FF"));
            textView2.setTypeface(Typeface.create(Typeface.DEFAULT, i));
            textView2.setShadowLayer(20.0f, 0.0f, 0.0f, Color.parseColor("#4400E5FF"));
            textView2.setAlpha(0.0f);
            textView2.setScaleX(0.0f);
            textView2.setScaleY(0.0f);
            textView2.setTranslationY(dp(40));
            textView2.animate().alpha(1.0f).scaleX(1.0f).scaleY(1.0f).translationY(0.0f).setDuration(500L).setStartDelay((i2 * 80) + 500).setInterpolator(new OvershootInterpolator(0.8f)).start();
            linearLayout.addView(textView2);
            i2++;
            linearLayout5 = linearLayout;
            i = 1;
        }
        linearLayout2.addView(linearLayout);
        TextView textView3 = new TextView(this);
        textView3.setText("加密聊天 · 安全通信 · 科技连接");
        textView3.setTextSize(13.0f);
        textView3.setTextColor(Color.parseColor("#7C4DFF"));
        textView3.setLetterSpacing(0.1f);
        textView3.setAlpha(0.0f);
        textView3.setTranslationY(dp(20));
        textView3.animate().alpha(1.0f).translationY(0.0f).setDuration(500L).setStartDelay(1200L).start();
        View view = new View(this);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(dp(ItemTouchHelper.Callback.DEFAULT_DRAG_ANIMATION_DURATION), dp(2));
        layoutParams2.topMargin = dp(8);
        view.setLayoutParams(layoutParams2);
        GradientDrawable gradientDrawable3 = new GradientDrawable();
        gradientDrawable3.setColors(new int[]{0, Color.parseColor("#00E5FF"), Color.parseColor("#7C4DFF"), 0});
        gradientDrawable3.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        view.setBackground(gradientDrawable3);
        view.setAlpha(0.0f);
        view.animate().alpha(0.8f).setDuration(400L).setStartDelay(1400L).start();
        LinearLayout linearLayout6 = new LinearLayout(this);
        linearLayout6.setOrientation(0);
        linearLayout6.setGravity(17);
        LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(-2, -2);
        layoutParams3.topMargin = dp(24);
        linearLayout6.setLayoutParams(layoutParams3);
        int i3 = 0;
        while (i3 < 3) {
            View view2 = new View(this);
            int dp3 = dp(8);
            LinearLayout.LayoutParams layoutParams4 = new LinearLayout.LayoutParams(dp3, dp3);
            layoutParams4.setMargins(dp(6), 0, dp(6), 0);
            view2.setLayoutParams(layoutParams4);
            GradientDrawable gradientDrawable4 = new GradientDrawable();
            gradientDrawable4.setColor(i3 == 0 ? Color.parseColor("#00E5FF") : Color.parseColor("#44FFFFFF"));
            gradientDrawable4.setShape(1);
            view2.setBackground(gradientDrawable4);
            view2.setAlpha(0.0f);
            view2.animate().alpha(1.0f).setDuration(300L).setStartDelay((i3 * ItemTouchHelper.Callback.DEFAULT_DRAG_ANIMATION_DURATION) + 1500).start();
            linearLayout6.addView(view2);
            i3++;
        }
        linearLayout2.addView(linearLayout6);
        this.rootLayout.addView(linearLayout2);
        setContentView(this.rootLayout);
        new Handler().postDelayed(new Runnable() { // from class: com.yuegchat.app.SplashActivity$$ExternalSyntheticLambda0
            @Override // java.lang.Runnable
            public final void run() {
                SplashActivity.this.m10lambda$onCreate$0$comyuegchatappSplashActivity();
            }
        }, 3000L);
    }

    /* renamed from: lambda$onCreate$0$com-yuegchat-app-SplashActivity, reason: not valid java name */
    public /* synthetic */ void m10lambda$onCreate$0$comyuegchatappSplashActivity() {
        Intent intent;
        if (SessionManager.getInstance(this).isLoggedIn()) {
            intent = new Intent(this, (Class<?>) HomeActivity.class);
        } else {
            intent = new Intent(this, (Class<?>) LoginActivity.class);
        }
        startActivity(intent);
        finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int dp(int i) {
        return (int) (i * getResources().getDisplayMetrics().density);
    }

    class ParticleView extends View {
        private ValueAnimator animator;
        private int count;
        private Paint paint;
        private float[][] particles;
        private Random rnd;

        ParticleView(Context context) {
            super(context);
            this.paint = new Paint(1);
            this.rnd = new Random();
            this.count = 30;
            setAlpha(0.3f);
            this.particles = (float[][]) Array.newInstance((Class<?>) float.class, this.count, 4);
            for (int i = 0; i < this.count; i++) {
                this.particles[i][0] = this.rnd.nextFloat();
                this.particles[i][1] = this.rnd.nextFloat();
                this.particles[i][2] = SplashActivity.this.dp(1) + (this.rnd.nextFloat() * SplashActivity.this.dp(3));
                this.particles[i][3] = (this.rnd.nextFloat() * 0.8f) + 0.2f;
            }
            ValueAnimator ofFloat = ValueAnimator.ofFloat(0.0f, 1.0f);
            this.animator = ofFloat;
            ofFloat.setDuration(2000L);
            this.animator.setRepeatCount(-1);
            this.animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: com.yuegchat.app.SplashActivity$ParticleView$$ExternalSyntheticLambda0
                @Override // android.animation.ValueAnimator.AnimatorUpdateListener
                public final void onAnimationUpdate(ValueAnimator valueAnimator) {
                    SplashActivity.ParticleView.this.m11lambda$new$0$comyuegchatappSplashActivity$ParticleView(valueAnimator);
                }
            });
            this.animator.start();
        }

        /* renamed from: lambda$new$0$com-yuegchat-app-SplashActivity$ParticleView, reason: not valid java name */
        public /* synthetic */ void m11lambda$new$0$comyuegchatappSplashActivity$ParticleView(ValueAnimator valueAnimator) {
            for (int i = 0; i < this.count; i++) {
                float[][] fArr = this.particles;
                float[] fArr2 = fArr[i];
                fArr2[1] = fArr2[1] - 0.003f;
                if (fArr[i][1] < -0.1f) {
                    fArr[i][1] = 1.0f;
                    fArr[i][0] = this.rnd.nextFloat();
                }
            }
            invalidate();
        }

        @Override // android.view.View
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float width = getWidth();
            float height = getHeight();
            for (float[] fArr : this.particles) {
                this.paint.setColor(Color.argb((int) (fArr[3] * 255.0f), 0, 229, 255));
                canvas.drawCircle(fArr[0] * width, fArr[1] * height, fArr[2], this.paint);
            }
        }

        @Override // android.view.View
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            ValueAnimator valueAnimator = this.animator;
            if (valueAnimator != null) {
                valueAnimator.cancel();
            }
        }
    }
}
