package com.example.koochejava;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity implements Game.Listener {
    private static final String[][] CHARS = {{"رضا کوچه", "همیشه دیر می‌رسه ولی تند می‌دوئه"}, {"نیلی خانوم", "رکورددار مسابقات محله"},
            {"کاپیتان نقاب", "هیچکی نمی‌دونه واقعا کیه"}, {"استاد کلاهی", "همیشه یه نقشه توی سرشه"},
            {"سایه‌ی کوچه", "تو تاریکی هم دیده نمی‌شه"}, {"دکتر اختراع", "یه معجون عجیب خورده"}};
    private static final int[] CHAR_PRICE = {0, 150, 300, 500, 750, 1000};
    private static final String[][] LOCS = {{"کوچه‌های تهرون", "شلوغ، پرسروصدا، پر از مانع"}, {"بیابون کویر", "گرم، خشک، پر از خار"},
            {"جنگل مه‌آلود", "ساکت و رازآلود"}, {"دشت یخی", "سرد و لغزنده"}, {"کره‌ی ماه", "بی‌صدا و پر از ستاره"}};
    private static final int[] LOC_PRICE = {0, 200, 400, 600, 800};

    private SharedPreferences prefs;
    private Game game;
    private GLSurfaceView gl;
    private FrameLayout root;
    private View screen;
    private TextView hud, countdown;
    private final Runnable[] count = new Runnable[1];

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("kooche", MODE_PRIVATE);
        game = new Game(this, getResources().getDisplayMetrics().density);
        game.chr = prefs.getInt("char_index", 0);
        game.loc = prefs.getInt("loc_index", 0);
        gl = new GLSurfaceView(this);
        gl.setRenderer(game);
        gl.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) game.jumpRequest = true;
            return true;
        });
        root = new FrameLayout(this);
        root.addView(gl);
        hud = text("", 15, Color.WHITE);
        hud.setBackground(shape(0xAA241536, 20));
        hud.setPadding(dp(18), dp(8), dp(18), dp(8));
        FrameLayout.LayoutParams top = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        top.topMargin = dp(16);
        root.addView(hud, top);
        countdown = text("", 96, 0xFFFFCF4D);
        root.addView(countdown, new FrameLayout.LayoutParams(-1, -1));
        countdown.setClickable(false);
        setContentView(root);
        menu();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private TextView text(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private TextView add(LinearLayout l, String s, int size, int color, int bg, Runnable action) {
        TextView t = text(s, size, color);
        t.setPadding(dp(14), dp(8), dp(14), dp(8));
        if (bg != 0) t.setBackground(shape(bg, 16));
        if (action != null) t.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(300), -2);
        lp.setMargins(0, dp(5), 0, dp(5));
        l.addView(t, lp);
        return t;
    }

    private LinearLayout show() {
        if (screen != null) root.removeView(screen);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setPadding(dp(12), dp(20), dp(12), dp(20));
        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        s.setBackgroundColor(0xEE180F28);
        s.addView(l);
        screen = s;
        root.addView(s);
        hud.setVisibility(View.GONE);
        return l;
    }

    private int num(String key) {
        return prefs.getInt(key, 0);
    }

    private void menu() {
        game.running = false;
        LinearLayout l = show();
        add(l, "دونده‌ی کوچه", 38, 0xFFFFCF4D, 0, null);
        add(l, "فرار کن، بپر، سکه جمع کن، رکورد بزن!", 15, 0xFFB7A8CF, 0, null);
        add(l, "🏆 رکورد: " + num("highscore") + "     🪙 سکه: " + num("totalcoins"), 16, Color.WHITE, 0xFF2A1A42, null);
        add(l, "کاراکتر: " + CHARS[game.chr][0], 16, Color.WHITE, 0xFF402A5E, () -> pick(true));
        add(l, "لوکیشن: " + LOCS[game.loc][0], 16, Color.WHITE, 0xFF402A5E, () -> pick(false));
        add(l, "شروع بازی ▶", 22, 0xFF1A0E2C, 0xFF2BE3E0, this::start);
        add(l, "با لمس صفحه می‌پری. از موانع رد شو و سکه جمع کن.", 13, 0xFFB7A8CF, 0, null);
    }

    private void pick(boolean isChar) {
        String[][] list = isChar ? CHARS : LOCS;
        int[] price = isChar ? CHAR_PRICE : LOC_PRICE;
        String key = isChar ? "chars_unlocked" : "locs_unlocked";
        LinearLayout l = show();
        add(l, isChar ? "کاراکترت رو انتخاب کن" : "لوکیشن رو انتخاب کن", 24, 0xFFFFCF4D, 0, null);
        add(l, "🪙 " + num("totalcoins"), 16, Color.WHITE, 0, null);
        for (int i = 0; i < list.length; i++) {
            final int n = i;
            boolean open = n == 0 || (num(key) & 1 << n) != 0, selected = n == (isChar ? game.chr : game.loc);
            String state = selected ? "✓ انتخاب شده" : open ? "" : "🔒 " + price[n];
            add(l, list[n][0] + "\n" + list[n][1] + "\n" + state, 15, Color.WHITE, selected ? 0xFF2F7D5A : 0xFF2A1A42, () -> {
                if (!open) {
                    int coins = num("totalcoins");
                    if (coins < price[n]) {
                        Toast.makeText(this, (price[n] - coins) + " سکه دیگه لازم داری", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    prefs.edit().putInt(key, num(key) | 1 << n).putInt("totalcoins", coins - price[n]).apply();
                    Toast.makeText(this, "باز شد: " + list[n][0], Toast.LENGTH_SHORT).show();
                }
                if (isChar) game.chr = n;
                else game.loc = n;
                prefs.edit().putInt(isChar ? "char_index" : "loc_index", n).apply();
                menu();
            });
        }
        add(l, "بازگشت به منو", 16, Color.WHITE, 0xFF402A5E, this::menu);
    }

    private void start() {
        if (screen != null) root.removeView(screen);
        screen = null;
        hud.setVisibility(View.VISIBLE);
        game.running = false;
        game.reset();
        countdown.removeCallbacks(count[0]);
        final int[] n = {3};
        count[0] = () -> {
            if (n[0] > 0) {
                countdown.setText(String.valueOf(n[0]--));
                countdown.postDelayed(count[0], 550);
            } else if (n[0] == 0) {
                n[0] = -1;
                countdown.setText("برو!");
                countdown.postDelayed(count[0], 380);
            } else {
                countdown.setText("");
                game.running = true;
            }
        };
        count[0].run();
    }

    @Override
    public void hud(int coins, int score) {
        runOnUiThread(() -> hud.setText("🪙 " + coins + "    امتیاز: " + score + "    🏆 " + num("highscore")));
    }

    @Override
    public void over(int score, int coins) {
        runOnUiThread(() -> {
            boolean record = score > num("highscore");
            int earned = coins + score / 50;
            prefs.edit().putInt("highscore", Math.max(score, num("highscore")))
                    .putInt("totalcoins", num("totalcoins") + earned).apply();
            LinearLayout l = show();
            add(l, "دخلت اومد!", 30, 0xFFFF5F5F, 0, null);
            add(l, String.valueOf(score), 48, Color.WHITE, 0, null);
            if (record) add(l, "رکورد جدید!", 18, 0xFFFFCF4D, 0, null);
            add(l, "🪙 +" + earned + "     🏆 " + num("highscore"), 16, Color.WHITE, 0xFF2A1A42, null);
            add(l, "دوباره بدو ↻", 20, 0xFF1A0E2C, 0xFF2BE3E0, this::start);
            add(l, "منوی اصلی", 16, Color.WHITE, 0xFF402A5E, this::menu);
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        gl.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        gl.onResume();
    }
}
