package com.example.pakredirect;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Space;
import android.widget.TextView;

import org.json.JSONException;
import org.json.JSONObject;

/** Native home. The summary and workbench read the same selected profile. */
final class RyluxHomeNavigationPolish {
    private static final int GOLD = RyluxDesignSystem.ACCENT;
    private static final int TEXT = RyluxDesignSystem.TEXT;
    private static final int MUTED = RyluxDesignSystem.MUTED;
    private static final int BG = RyluxDesignSystem.BACKGROUND;
    private static final int INK = 0xff302315;
    private final MainActivity activity;
    private final TextView map, coordinates, quality, membership;
    private final TextView sandbox;
    private final int side;

    RyluxHomeNavigationPolish(MainActivity owner, FrameLayout host, Runnable account, Runnable game) {
        activity = owner;
        side = px(RyluxViewport.widthDp(owner) < 360 ? 14 : 21);
        View.OnClickListener settings = v -> owner.openScriptWorkbench(null);
        View.OnClickListener logs = v -> owner.openScriptWorkbench(ScriptToolsActivity.EXTRA_SHOW_LOGS);
        View.OnClickListener myAccount = v -> account.run();
        View.OnClickListener gameDetails = v -> game.run();
        host.setBackgroundColor(BG);
        owner.getWindow().setStatusBarColor(BG);
        owner.getWindow().setNavigationBarColor(BG);
        host.setOnApplyWindowInsetsListener((v, insets) -> {
            if (android.os.Build.VERSION.SDK_INT >= 35) {
                android.graphics.Insets safe = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                        | android.view.WindowInsets.Type.displayCutout() | android.view.WindowInsets.Type.ime());
                v.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            }
            return insets;
        });
        LinearLayout screen = column();
        host.addView(screen, new FrameLayout.LayoutParams(-1, -1));
        ScrollView scroll = new ScrollView(owner);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        screen.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout body = column();
        scroll.addView(body, new ScrollView.LayoutParams(-1, -2));

        FrameLayout banner = new FrameLayout(owner);
        int height = Math.max(245, Math.min(340, Math.round(RyluxViewport.heightDp(owner) * .37f)));
        body.addView(banner, new LinearLayout.LayoutParams(-1, px(height)));
        ImageView art = new ImageView(owner);
        art.setImageResource(R.drawable.rylux_ink_hero);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams poster = new FrameLayout.LayoutParams(-1, -1);
        poster.topMargin = px(26);
        banner.addView(art, poster);
        art.setForeground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xbe08090a, 0x4008090a, Color.TRANSPARENT}));
        View shade = new View(owner);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{BG, 0x1a0e0f11, Color.TRANSPARENT, 0x650e0f11, BG}));
        banner.addView(shade, poster);
        banner.setOnClickListener(gameDetails);
        banner.setContentDescription("封神榜汉化版，打开游戏详情");

        LinearLayout header = row();
        header.setPadding(side, 0, side, 0);
        TextView brand = text("RYLUX", 21, TEXT, true);
        brand.setLetterSpacing(.10f);
        icon(brand, R.drawable.ic_ink_brand, GOLD, 32, false);
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView diagnostic = text("", 12, TEXT, false);
        icon(diagnostic, R.drawable.ic_ink_bell, TEXT, 21, false);
        diagnostic.setGravity(Gravity.CENTER);
        diagnostic.setContentDescription("上次运行诊断");
        diagnostic.setOnClickListener(v -> owner.openScriptWorkbench(ScriptToolsActivity.EXTRA_SHOW_RUNTIME_DIAGNOSTIC));
        header.addView(diagnostic, new LinearLayout.LayoutParams(px(44), px(48)));
        membership = text("", 12, GOLD, true);
        membership.setGravity(Gravity.CENTER);
        membership.setBackground(round(owner, 0xb91a1917, 22, 0x99e6c591, 1));
        membership.setOnClickListener(myAccount);
        header.addView(membership, new LinearLayout.LayoutParams(px(65), px(36)));
        banner.addView(header, new FrameLayout.LayoutParams(-1, px(64)));

        LinearLayout title = column();
        title.setPadding(side, 0, side, px(30));
        TextView name = text("封神榜", RyluxViewport.widthDp(owner) < 360 ? 44 : 55, 0xfffff3d9, false);
        name.setTypeface(owner.getResources().getFont(R.font.rylux_brush));
        name.setShadowLayer(px(5), 0, px(2), Color.BLACK);
        title.addView(name);
        TextView caption = text("汉化版   ·   游戏管理", 13, TEXT, false);
        caption.setPadding(0, 0, 0, px(16));
        title.addView(caption);
        TextView detail = text("启动游戏", 14, TEXT, true);
        detail.setGravity(Gravity.CENTER);
        detail.setBackground(round(owner, 0x993a3733, 24, 0x66f3dbac, 1));
        icon(detail, R.drawable.ic_ink_game, TEXT, 20, false);
        detail.setOnClickListener(gameDetails);
        detail.setContentDescription("打开游戏面板，确认启动或安装");
        title.addView(detail, new LinearLayout.LayoutParams(px(140), px(46)));
        banner.addView(title, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        LinearLayout contents = column();
        contents.setPadding(side, 0, side, 0);
        body.addView(contents);
        LinearLayout heading = row();
        heading.addView(text("挂机方案", 19, TEXT, true), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView edit = text("编辑方案  〉", 13, MUTED, false);
        edit.setGravity(Gravity.CENTER_VERTICAL);
        edit.setOnClickListener(settings);
        heading.addView(edit, new LinearLayout.LayoutParams(-2, px(48)));
        contents.addView(heading);
        LinearLayout plan = column();
        plan.setBackground(RyluxDesignSystem.card(owner, 18));
        plan.setClipToOutline(true);
        plan.setOnClickListener(settings);
        contents.addView(plan);
        LinearLayout destination = column();
        destination.setGravity(Gravity.CENTER_VERTICAL);
        destination.setPadding(px(18), px(18), px(18), px(18));
        destination.setMinimumHeight(px(106));
        map = text("", 21, TEXT, true);
        icon(map, R.drawable.ic_ink_pin, GOLD, 19, false);
        destination.addView(map);
        coordinates = text("", 15, TEXT, false);
        coordinates.setPadding(0, px(8), 0, 0);
        destination.addView(coordinates);
        plan.addView(RyluxDesignSystem.landscape(owner, destination));
        quality = text("", 14, TEXT, false);
        quality.setGravity(Gravity.CENTER_VERTICAL);
        quality.setPadding(px(18), px(12), px(18), px(12));
        quality.setMinimumHeight(px(56));
        plan.addView(quality);

        TextView check = text("运行环境与权限检查    〉", 14, TEXT, false);
        icon(check, R.drawable.ic_ink_check, GOLD, 20, false);
        check.setPadding(px(18), 0, px(18), 0);
        check.setGravity(Gravity.CENTER_VERTICAL);
        check.setBackground(RyluxDesignSystem.card(owner, 16));
        check.setOnClickListener(v -> owner.openScriptWorkbench(ScriptToolsActivity.EXTRA_PREFLIGHT));
        LinearLayout.LayoutParams environment = new LinearLayout.LayoutParams(-1, px(56));
        environment.topMargin = px(12);
        contents.addView(check, environment);

        sandbox = text("BlackBox 游戏沙箱 · 测试版", 13, GOLD, false);
        sandbox.setGravity(Gravity.CENTER);
        sandbox.setOnClickListener(v -> {
            if (SandboxAdminAccess.isAdminRole(MainActivity.currentRole))
                owner.startActivity(new Intent(owner, BlackBoxSandboxActivity.class));
        });
        contents.addView(sandbox, new LinearLayout.LayoutParams(-1, px(48)));
        body.addView(new Space(owner), new LinearLayout.LayoutParams(1, 0, 1f));

        TextView start = text("开始挂机", 17, INK, true);
        start.setGravity(Gravity.CENTER);
        icon(start, R.drawable.ic_ink_play, INK, 18, false);
        start.setPadding(px(16), 0, px(16), 0);
        start.setBackground(RyluxDesignSystem.goldButton(owner));
        start.setOnClickListener(v -> owner.openScriptWorkbench(ScriptToolsActivity.EXTRA_REQUEST_START));
        LinearLayout.LayoutParams startLp = new LinearLayout.LayoutParams(-1, px(55));
        startLp.setMargins(side, px(14), side, px(16));
        screen.addView(start, startLp);

        LinearLayout nav = row();
        nav.setBackgroundColor(0xff141517);
        nav.addView(navItem("首页", R.drawable.ic_ink_home, true, v -> scroll.smoothScrollTo(0, 0)));
        nav.addView(navItem("方案", R.drawable.ic_ink_plan, false, settings));
        nav.addView(navItem("日志", R.drawable.ic_ink_logs, false, logs));
        nav.addView(navItem("我的", R.drawable.ic_ink_me, false, myAccount));
        screen.addView(nav, new LinearLayout.LayoutParams(-1, px(68)));
        refresh();
    }

    void refresh() {
        boolean admin = SandboxAdminAccess.isAdminRole(MainActivity.currentRole);
        sandbox.setVisibility(admin ? View.VISIBLE : View.GONE);
        membership.setText(admin ? "Admin" : !activity.homeMembershipActive() ? "已过期"
                : "trial".equalsIgnoreCase(activity.homeMembershipKind()) ? "体验" : "VIP");
        SharedPreferences prefs = activity.getSharedPreferences(ScriptToolsActivity.PROFILES, Context.MODE_PRIVATE);
        String profile = prefs.getString("selected", "默认方案");
        try {
            JSONObject values = new JSONObject(prefs.getString("profile:" + profile, "{}"));
            int index = values.optInt("挂机点地图", 0);
            map.setText(index >= 0 && index < ScriptMapCatalog.MAPS.length
                    ? ScriptMapCatalog.MAPS[index] : "请检查地图");
            coordinates.setText("X   " + values.optString("挂机点x", "100") + "     │     Y   "
                    + values.optString("挂机点y", "200"));
            quality.setText("出售设置    ·    " + RyluxPlanSummary.equipment(values));
        } catch (JSONException invalid) {
            map.setText("方案读取失败");
            coordinates.setText("请打开方案并检查设置");
            quality.setText("未读取出售规则");
        }
    }

    private TextView navItem(String name, int glyph, boolean active, View.OnClickListener click) {
        TextView item = text(name, 12, active ? GOLD : MUTED, active);
        item.setGravity(Gravity.CENTER);
        item.setLayoutParams(new LinearLayout.LayoutParams(0, -1, 1f));
        item.setSelected(active);
        icon(item, glyph, active ? GOLD : MUTED, 22, true);
        item.setOnClickListener(click);
        return item;
    }

    private void icon(TextView view, int id, int color, int size, boolean above) {
        Drawable icon = activity.getDrawable(id).mutate();
        icon.setTint(color);
        icon.setBounds(0, 0, px(size), px(size));
        view.setCompoundDrawablePadding(px(above ? 3 : 8));
        view.setCompoundDrawables(above ? null : icon, above ? icon : null, null, null);
    }

    private LinearLayout column() {
        LinearLayout group = new LinearLayout(activity);
        group.setOrientation(LinearLayout.VERTICAL);
        return group;
    }

    private LinearLayout row() {
        LinearLayout group = new LinearLayout(activity);
        group.setGravity(Gravity.CENTER_VERTICAL);
        group.setBaselineAligned(false);
        return group;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        return label(activity, value, size, color, bold);
    }

    private int px(float value) { return dp(activity, value); }

    private static TextView label(Activity activity, String text, float size, int color, boolean bold) {
        TextView view = new TextView(activity);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setIncludeFontPadding(true);
        view.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        return view;
    }

    private static GradientDrawable round(Activity activity, int color, float radius, int stroke, float strokeWidth) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(activity, radius));
        drawable.setStroke(dp(activity, strokeWidth), stroke);
        return drawable;
    }

    private static int dp(Activity activity, float value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
