package com.example.pakredirect;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.content.ComponentName;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import android.provider.Settings;
import android.content.pm.PackageManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;

import top.niunaijun.blackbox.BlackBoxCore;

/** Configuration workbench only. There is no script runtime or game input path here. */
public final class ScriptToolsActivity extends Activity {
    static final String PROFILES = "script_workbench_profiles_v1";
    static final String EXTRA_PREFLIGHT = "show_preflight";
    static final String EXTRA_SHOW_LOGS = "show_runtime_logs";
    static final String EXTRA_SHOW_RUNTIME_DIAGNOSTIC = "show_runtime_diagnostic";
    static final String EXTRA_REQUEST_START = "request_confirmed_runtime_start";
    static final String EXTRA_TARGET_MODE = "script_workbench_target_mode";
    private static final String RUNTIME_DIAGNOSTICS = "script_runtime_diagnostics";
    private static final String GAME = "com.tepaylink.tamgioiphantranhmobile";
    private static final String SCRIPT = "脚本/封神榜.lua";
    private static final String[] REQUIRED_ASSETS = {
            SCRIPT, "脚本/挂机模式.lua", "脚本/网页路线.lua", "脚本/通用数据.lua", "脚本/中控.lua",
            "脚本/tomocr.lua", "脚本/TURING_VIP.lua", "脚本/w.lua",
            "插件/opPlugin.lua", "插件/自定义库.lua", "脚本/空格子0.png",
            "脚本/素材库/汉化条款同意按钮.png",
            "脚本/素材库/汉化服务器确认按钮.png",
            "脚本/素材库/汉化登录按钮.png", "脚本/素材库/汉化角色确认按钮.png",
            "脚本/素材库/汉化登录返回按钮.png",
            "脚本/素材库/服务器进入游戏按钮.png",
            "脚本/素材库/活动页面标题.png"
    };
    // The same allowlisted set is used by the local Lua route bridge.
    private static final String[] MAPS = ScriptMapCatalog.MAPS;
    private static final int BG = RyluxDesignSystem.BACKGROUND;
    private static final int CARD = RyluxDesignSystem.CARD;
    private static final int SOFT = RyluxDesignSystem.SOFT;
    private static final int TEXT = RyluxDesignSystem.TEXT;
    private static final int MUTED = RyluxDesignSystem.MUTED;
    private static final int BLUE = RyluxDesignSystem.ACCENT;
    private static final int BORDER = RyluxDesignSystem.BORDER;
    private static final String TARGET_MODE_KEY = "目标运行环境";
    static final String TARGET_MODE_SANDBOX = "sandbox";
    static final String TARGET_MODE_DESKTOP = "desktop";

    private SharedPreferences preferences;
    private JSONObject values;
    private String profileName;
    private String entryTargetMode;
    private boolean adminRoleConfirmed;
    private LinearLayout root;
    private TextView environment;
    private TextView accessibilityState;
    private TextView targetSummary;
    private TextView runtimeLogText;
    private ScrollView runtimeLogScroll;
    private Dialog runtimeLogDialog;
    private boolean logScreenActive;
    private volatile boolean workflowPreflightRunning;
    private final Handler logHandler = new Handler(Looper.getMainLooper());
    private final Runnable refreshRuntimeLog = new Runnable() {
        @Override public void run() {
            if (!isRuntimeLogViewerActive()) return;
            new Thread(() -> {
                String result = readRecentRuntimeLog();
                logHandler.post(() -> {
                    if (!isRuntimeLogViewerActive()) return;
                    if (!result.contentEquals(runtimeLogText.getText())) {
                        boolean wasAtBottom = runtimeLogScroll.getScrollY()
                                + runtimeLogScroll.getHeight() >= runtimeLogText.getHeight() - dp(24);
                        runtimeLogText.setText(result);
                        if (wasAtBottom) {
                            runtimeLogScroll.post(() -> runtimeLogScroll.fullScroll(View.FOCUS_DOWN));
                        }
                    }
                    logHandler.postDelayed(this, 2000L);
                });
            }, "rylux-workbench-log-reader").start();
        }
    };

    private String readRecentRuntimeLog() {
        java.io.File file = new java.io.File(new java.io.File(getFilesDir(), "logs"), ScriptRuntimeLog.FILE_NAME);
        if (!file.isFile()) return "暂无运行日志";
        java.util.ArrayDeque<String> lines = new java.util.ArrayDeque<>();
        try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(
                new java.io.FileInputStream(file), java.nio.charset.StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (lines.size() == 100) lines.removeFirst();
                lines.addLast(line);
            }
        } catch (IOException error) { return "读取日志失败：" + error.getMessage(); }
        return lines.isEmpty() ? "暂无运行日志" : android.text.TextUtils.join("\n", lines);
    }

    private boolean isRuntimeLogViewerActive() {
        return logScreenActive && runtimeLogDialog != null && runtimeLogDialog.isShowing()
                && runtimeLogText != null && runtimeLogScroll != null;
    }

    private void showRuntimeLogViewer() {
        Dialog dialog = new Dialog(this);
        runtimeLogDialog = dialog;

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(14), dp(12), dp(14), dp(12));
        panel.setBackground(RyluxDesignSystem.card(this, 22));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout heading = new LinearLayout(this);
        heading.setOrientation(LinearLayout.VERTICAL);
        heading.addView(label("运行日志", 19, TEXT, true));
        TextView hint = label("显示最新 100 行，可复制后粘贴分享", 12, MUTED, false);
        hint.setPadding(0, dp(2), 0, 0);
        heading.addView(hint);
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        Button close = button("×", SOFT);
        close.setTextSize(22);
        header.addView(close, new LinearLayout.LayoutParams(dp(46), dp(44)));
        close.setOnClickListener(v -> dialog.dismiss());
        panel.addView(header);

        runtimeLogScroll = new ScrollView(this);
        runtimeLogScroll.setFillViewport(true);
        runtimeLogScroll.setBackground(RyluxDesignSystem.card(this, 14));
        runtimeLogText = label("正在读取日志…", 11, TEXT, false);
        runtimeLogText.setTypeface(Typeface.MONOSPACE);
        runtimeLogText.setTextIsSelectable(true);
        runtimeLogText.setPadding(dp(12), dp(10), dp(12), dp(10));
        runtimeLogScroll.addView(runtimeLogText, new ScrollView.LayoutParams(-1, -2));
        LinearLayout.LayoutParams logLp = new LinearLayout.LayoutParams(-1, 0, 1);
        logLp.topMargin = dp(10);
        logLp.bottomMargin = dp(10);
        panel.addView(runtimeLogScroll, logLp);

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        Button refresh = button("刷新", SOFT);
        Button copy = button("复制全部", BLUE);
        LinearLayout.LayoutParams actionLp = new LinearLayout.LayoutParams(dp(92), dp(44));
        actionLp.rightMargin = dp(8);
        actions.addView(refresh, actionLp);
        actions.addView(copy, new LinearLayout.LayoutParams(dp(112), dp(44)));
        panel.addView(actions);
        refresh.setOnClickListener(v -> {
            logHandler.removeCallbacks(refreshRuntimeLog);
            refreshRuntimeLog.run();
        });
        copy.setOnClickListener(v -> {
            CharSequence content = runtimeLogText == null ? "" : runtimeLogText.getText();
            android.content.ClipboardManager clipboard = (android.content.ClipboardManager)
                    getSystemService(CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("RYLUX 运行日志", content));
                Toast.makeText(this, "最近 100 行日志已复制", Toast.LENGTH_SHORT).show();
            }
        });

        dialog.setContentView(panel);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnShowListener(ignored -> {
            logHandler.removeCallbacks(refreshRuntimeLog);
            refreshRuntimeLog.run();
        });
        dialog.setOnDismissListener(ignored -> {
            logHandler.removeCallbacks(refreshRuntimeLog);
            if (runtimeLogDialog == dialog) {
                runtimeLogDialog = null;
                runtimeLogText = null;
                runtimeLogScroll = null;
            }
        });
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenWidth = getResources().getDisplayMetrics().widthPixels;
            int screenHeight = getResources().getDisplayMetrics().heightPixels;
            window.setLayout(Math.min(dp(640), screenWidth - dp(32)),
                    Math.min(Math.round(screenHeight * 0.82f), screenHeight - dp(64)));
            window.setGravity(Gravity.CENTER);
        }
    }
    private boolean workbenchReady;
    private boolean entitlementCheckPending;
    private Intent entitlementPendingIntent;
    private final Handler entitlementHandler = new Handler(Looper.getMainLooper());
    private final Runnable entitlementWatchdog = new Runnable() {
        @Override public void run() {
            if (!workbenchReady) return;
            if (!MembershipAccess.hasCachedAccess(ScriptToolsActivity.this)) {
                closeWorkbenchForExpiredMembership();
                return;
            }
            entitlementHandler.postDelayed(this, 5_000L);
        }
    };
    private int selectedTab;
    private final ArrayList<ScrollView> tabPages = new ArrayList<>();
    private final ArrayList<Button> tabButtons = new ArrayList<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        entryTargetMode = requestedTargetMode(getIntent());
        showMembershipCheck();
        verifyMembershipAndOpen(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        entryTargetMode = requestedTargetMode(intent);
        verifyMembershipAndOpen(intent);
    }

    private void showRuntimeDiagnostic() {
        String detail = getSharedPreferences(RUNTIME_DIAGNOSTICS, MODE_PRIVATE)
                .getString("last_error", "尚无脚本失败诊断记录。下次失败后，点击悬浮窗顶部状态查看完整错误。" );
        TextView content = label(detail, 12, TEXT, false);
        content.setTextIsSelectable(true);
        content.setTypeface(Typeface.MONOSPACE);
        content.setPadding(dp(12), dp(8), dp(12), dp(8));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        alertDialog().setTitle("脚本运行诊断").setView(scroll)
                .setPositiveButton("复制", (dialog, which) -> {
                    android.content.ClipboardManager clipboard = (android.content.ClipboardManager)
                            getSystemService(CLIPBOARD_SERVICE);
                    if (clipboard != null) clipboard.setPrimaryClip(
                            android.content.ClipData.newPlainText("RYLUX Lua diagnostic", detail));
                    Toast.makeText(this, "诊断已复制", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("关闭", null).show();
    }

    @Override protected void onResume() {
        super.onResume();
        logScreenActive = true;
        logHandler.removeCallbacks(refreshRuntimeLog);
        logHandler.post(refreshRuntimeLog);
        if (workbenchReady && !MembershipAccess.hasCachedAccess(this)) {
            closeWorkbenchForExpiredMembership();
            return;
        }
        if (workbenchReady) entitlementHandler.postDelayed(entitlementWatchdog, 5_000L);
        if (environment != null) environment.setText(environmentText());
        if (accessibilityState != null) accessibilityState.setText(accessibilityStatus());
        if (targetSummary != null) targetSummary.setText(targetSummaryText());
    }

    @Override protected void onPause() {
        logScreenActive = false;
        logHandler.removeCallbacks(refreshRuntimeLog);
        entitlementHandler.removeCallbacks(entitlementWatchdog);
        super.onPause();
    }

    @Override protected void onDestroy() {
        logScreenActive = false;
        logHandler.removeCallbacksAndMessages(null);
        entitlementHandler.removeCallbacks(entitlementWatchdog);
        super.onDestroy();
    }

    private void showMembershipCheck() {
        FrameLayout host = new FrameLayout(this);
        RyluxDesignSystem.installHomeBackdrop(this, host);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        TextView message = label("正在验证 VIP / 体验会员权限…", 15, TEXT, true);
        message.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -1);
        lp.setMargins(dp(24), dp(24), dp(24), dp(24));
        host.addView(message, lp);
        setContentView(host);
    }

    private void verifyMembershipAndOpen(Intent intent) {
        entitlementPendingIntent = intent;
        if (entitlementCheckPending) return;
        entitlementCheckPending = true;
        MembershipAccess.refresh(this, result -> runOnUiThread(() -> {
            entitlementCheckPending = false;
            Intent requestedIntent = entitlementPendingIntent;
            entitlementPendingIntent = null;
            if (isFinishing() || isDestroyed()) return;
            if (result == null || !result.allowed) {
                showMembershipBlocked(result);
                return;
            }
            adminRoleConfirmed = SandboxAdminAccess.isAdminProfile(result.profile);
            if (!adminRoleConfirmed) entryTargetMode = TARGET_MODE_DESKTOP;
            if (!workbenchReady) {
                preferences = getSharedPreferences(PROFILES, MODE_PRIVATE);
                profileName = preferences.getString("selected", "默认方案");
                loadProfile();
                if (!adminRoleConfirmed && TARGET_MODE_SANDBOX.equals(values.optString(TARGET_MODE_KEY, ""))) {
                    put(TARGET_MODE_KEY, TARGET_MODE_DESKTOP);
                }
                buildUi();
                workbenchReady = true;
                entitlementHandler.postDelayed(entitlementWatchdog, 5_000L);
            }
            handleWorkbenchIntent(requestedIntent);
        }));
    }

    private void handleWorkbenchIntent(Intent intent) {
        if (intent == null) return;
        if (intent.getBooleanExtra(EXTRA_SHOW_RUNTIME_DIAGNOSTIC, false)) showRuntimeDiagnostic();
        else if (intent.getBooleanExtra(EXTRA_SHOW_LOGS, false)) showRuntimeLogViewer();
        else if (intent.getBooleanExtra(EXTRA_PREFLIGHT, false)) showPreflight();
        else if (intent.getBooleanExtra(EXTRA_REQUEST_START, false)) {
            intent.removeExtra(EXTRA_REQUEST_START);
            selectTab(0);
            confirmAndStart();
        }
    }

    private void showMembershipBlocked(MembershipAccess.CheckResult result) {
        String message = result == null ? "无法验证会员状态，请联网后重试。" : result.message;
        boolean canRenew = result != null && result.requestOk && result.success && !result.allowed;
        if (canRenew) {
            workbenchReady = false;
            LocalizationSettings.setEnabled(this, false);
            stopService(new Intent(this, ScriptRuntimeService.class));
            stopService(new Intent(this, ScriptControlOverlayService.class));
            stopService(new Intent(this, InterceptService.class));
        }
        new AlertDialog.Builder(this)
                .setTitle(canRenew ? "需要有效会员" : "会员状态验证失败")
                .setMessage(message + (canRenew ? "\n\n脚本工作台仅向有效 VIP 或体验会员开放。" : ""))
                .setPositiveButton(canRenew ? "开通 VIP" : "知道了", (dialog, which) -> {
                    if (canRenew) startActivity(new Intent(this, PaymentActivity.class));
                    finish();
                })
                .setNegativeButton(canRenew ? "返回" : "重试", (dialog, which) -> {
                    if (canRenew) finish();
                    else {
                        showMembershipCheck();
                        verifyMembershipAndOpen(getIntent());
                    }
                })
                .setOnCancelListener(dialog -> finish())
                .show();
    }

    private void closeWorkbenchForExpiredMembership() {
        if (isFinishing()) return;
        workbenchReady = false;
        Intent stop = new Intent(this, ScriptRuntimeService.class)
                .setAction(ScriptRuntimeService.ACTION_STOP);
        try { startService(stop); } catch (RuntimeException ignored) { }
        stopService(new Intent(this, ScriptControlOverlayService.class));
        LocalizationSettings.setEnabled(this, false);
        stopService(new Intent(this, InterceptService.class));
        Toast.makeText(this, "VIP / 体验会员已到期，脚本工作台和汉化已停用", Toast.LENGTH_LONG).show();
        finish();
    }

    private void buildUi() {
        RemoteLuaScriptStore.refreshInBackground(this);
        tabPages.clear();
        tabButtons.clear();
        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setBackgroundColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 35) {
            screen.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets safe = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                        | android.view.WindowInsets.Type.displayCutout() | android.view.WindowInsets.Type.ime());
                v.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return insets;
            });
        }
        screen.setClipChildren(false);
        screen.setClipToPadding(false);

        FrameLayout host = new FrameLayout(this);
        RyluxDesignSystem.installHomeBackdrop(this, host);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(18), dp(12), dp(18), dp(8));
        screen.addView(header, new LinearLayout.LayoutParams(-1, -2));
        Button back = button("‹", SOFT);
        back.setTextSize(23);
        back.setContentDescription("返回");
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(42)));
        TextView title = label("挂机方案", 20, TEXT, true);
        title.setGravity(Gravity.CENTER);
        header.addView(title, new LinearLayout.LayoutParams(0, dp(42), 1));
        Button settings = button("⚙", SOFT);
        settings.setTextSize(24);
        settings.setContentDescription("设置");
        settings.setOnClickListener(v -> showSettings());
        header.addView(settings, new LinearLayout.LayoutParams(dp(44), dp(42)));

        targetSummary = label(targetSummaryText(), 12, MUTED, false);
        targetSummary.setPadding(dp(18), 0, dp(18), dp(8));
        screen.addView(targetSummary);

        HorizontalScrollView tabs = new HorizontalScrollView(this);
        tabs.setHorizontalScrollBarEnabled(false);
        tabs.setFillViewport(false);
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setPadding(dp(14), dp(4), dp(14), dp(8));
        tabs.addView(tabRow);
        screen.addView(tabs, new LinearLayout.LayoutParams(-1, dp(54)));

        FrameLayout content = new FrameLayout(this);
        screen.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        String[] names = {"方案", "路线", "战斗", "背包", "队伍", "交易"};
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            Button tab = button(names[i], SOFT);
            tab.setOnClickListener(v -> selectTab(index));
            LinearLayout.LayoutParams tabLp = new LinearLayout.LayoutParams(-2, dp(40));
            tabLp.leftMargin = dp(4);
            tabLp.rightMargin = dp(4);
            tabRow.addView(tab, tabLp);
            tabButtons.add(tab);

            ScrollView page = new ScrollView(this);
            page.setFillViewport(true);
            page.setVisibility(View.GONE);
            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(18), dp(4), dp(18), dp(28));
            page.addView(body, new ScrollView.LayoutParams(-1, -2));
            content.addView(page, new FrameLayout.LayoutParams(-1, -1));
            tabPages.add(page);
        }

        root = (LinearLayout) tabPages.get(0).getChildAt(0);

        LinearLayout routeCard = section("目标路线", "本机自动保存。固定路线的脚本不随这里的设置改变，启动前请核对脚本提示。");
        Button destination = button(mapName(values.optInt("挂机点地图", 0)), SOFT);
        destination.setBackgroundColor(Color.TRANSPARENT);
        destination.setTextSize(21);
        destination.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        destination.setPadding(dp(16), 0, dp(16), 0);
        destination.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.ic_rylux_chevron_gold, 0);
        destination.setMinHeight(dp(88));
        destination.setOnClickListener(v -> chooseMap("挂机点地图", destination));
        FrameLayout art = RyluxDesignSystem.landscape(this, destination);
        art.setBackground(RyluxDesignSystem.card(this, 14));
        art.setClipToOutline(true);
        routeCard.addView(art);
        LinearLayout axes = new LinearLayout(this);
        addAxis(axes, "挂机点x", "X", "100");
        addAxis(axes, "挂机点y", "Y", "200");
        routeCard.addView(axes);
        LinearLayout workflow = section("背包清理", "任一阈值触发清包。仅支持已绑定这些参数的工作流。");
        addSwitch(workflow, "coraflow.equipment.sellWhite", "出售白色装备", true);
        addSwitch(workflow, "coraflow.equipment.sellBlue", "出售蓝色装备", true);
        addSwitch(workflow, "coraflow.equipment.keepBlueRecovery", "保留带回血/回内词条的蓝装", true);
        addNumber(workflow, "coraflow.inventory.freeSlotsAtOrBelow", "剩余格子达到或低于此数时清包", "4", "格", 0, 35);
        addNumber(workflow, "coraflow.inventory.remainingWeightAtOrBelow", "剩余负重达到或低于此数时清包", "28", "重量", 0, 200);
        addNumber(workflow, "coraflow.medicine.refillBelow", "红蓝药低于此数量时补充", "2", "个", 0, 20);
        addNumber(workflow, "coraflow.medicine.maxTotal", "红蓝药目标数量上限", "20", "个", 2, 20);
        addNumber(workflow, "coraflow.medicine.batchMax", "单次最多购买数量", "5", "个", 1, 5);

        LinearLayout profiles = section("配置方案", "在本机自动保存。");
        profiles.addView(label("当前方案  " + profileName, 15, TEXT, true));
        Button choose = button("切换方案", SOFT);
        choose.setOnClickListener(v -> chooseProfile());
        addButton(profiles, choose);
        Button saveAs = button("另存为命名方案", BLUE);
        saveAs.setOnClickListener(v -> saveAsProfile());
        addButton(profiles, saveAs);

        LinearLayout run = section("运行与状态", "检查客户端、悬浮窗和无障碍权限。");
        addSwitch(run, "自动登录", "识别到崩溃后最多重启 5 次/15 分钟；桌面版依赖系统显示该游戏的崩溃/无响应提示", true);
        Button preflight = button("查看配置与运行前检查", BLUE);
        preflight.setOnClickListener(v -> showPreflight());
        addButton(run, preflight);
        Button previewOverlay = button("预览 RYLUX 脚本悬浮窗", SOFT);
        previewOverlay.setOnClickListener(v -> showOverlayPreview());
        addButton(run, previewOverlay);
        run.addView(label("运行宿主直接执行已签名的 CoraFlow JSON 工作流；截图、OCR 与触控由 Android 端完成。", 12, MUTED, false));



        root = (LinearLayout) tabPages.get(1).getChildAt(0);
        LinearLayout route = section("路线选项", "地图和坐标已移到「方案」顶部。");
        addNumber(route, "挂机不移动秒", "无移动后返回挂机点", "60", "秒", 1, 86400);
        addNumber(route, "队员找不到队长组队就回家次数", "找不到队长后返回", "2", "次", 1, 999);

        root = (LinearLayout) tabPages.get(2).getChildAt(0);
        LinearLayout supplies = section("战斗与补给", "自动战斗与药品补给按方案交给 Lua；战斗技能和装备耐久阈值暂只保存在本机，当前 Lua 没有对应执行逻辑。");
        addSwitch(supplies, "自动战斗", "自动战斗", false);
        addNumber(supplies, "战斗技能阈值", "技能触发阈值", "15", "%", 0, 100);
        addNumber(supplies, "装备耐久阈值", "装备耐久低于此值时处理", "15", "%", 0, 100);
        addSwitch(supplies, "自动使用红药", "生命低于阈值时使用红药", false);
        addNumber(supplies, "生命药触发阈值", "红药触发阈值", "30", "%", 0, 100);
        addSwitch(supplies, "自动使用蓝药", "法力低于阈值时使用蓝药", false);
        addNumber(supplies, "法力药触发阈值", "蓝药触发阈值", "20", "%", 0, 100);
        addSwitch(supplies, "出售全部红", "红药超过阈值时出售", false);
        addNumber(supplies, "红的数量高于", "红药出售阈值", "10", "个", 0, 99999);
        addSwitch(supplies, "出售全部蓝", "蓝药超过阈值时出售", false);
        addNumber(supplies, "蓝的数量高于", "蓝药出售阈值", "10", "个", 0, 99999);
        addSwitch(supplies, "购买小红", "红药不足时购买小红", false);
        addNumber(supplies, "红的数量低于", "红药购买阈值", "10", "个", 0, 99999);
        addNumber(supplies, "购买红的数量", "每次购买红药", "10", "个", 1, 99999);
        addSwitch(supplies, "购买小蓝", "蓝药不足时购买小蓝", false);
        addNumber(supplies, "蓝的数量低于", "蓝药购买阈值", "10", "个", 0, 99999);
        addNumber(supplies, "购买蓝的数量", "每次购买蓝药", "10", "个", 1, 99999);

        root = (LinearLayout) tabPages.get(3).getChildAt(0);
        LinearLayout inventory = section("背包与装备", "空格不足、剩余负重不足，或已启用购买的红/蓝药低于阈值，任一满足就去大夫处清理并补给。若已超重，保留已有的原地减重保护流程。默认出售白、蓝装备；回红/回内达到保留值、属性无法确认时保留。");
        addSwitch(inventory, "保护装备不出售", "总保护开关；开启后不出售任何装备（不影响超重时原地减重）", false);
        addSwitch(inventory, "检测修理装备", "检测并修理装备", true);
        addNumber(inventory, "背包保留重量", "剩余负重达到此值时卖垃圾", "3", "重量", 0, 99999);
        addNumber(inventory, "背包保留格子", "可用空格达到此值时卖垃圾（默认 2 格，即低于 3 格）", "2", "格", 0, 99999);
        addSwitch(inventory, "超重时原地丢弃低品质装备", "只在超重时清理；按下方白/蓝/绿/黄/橙勾选，白/蓝默认开启", true);
        addNumber(inventory, "背包检测间隔秒", "药品按此间隔检测；负重和空格空闲时约 15 秒检测，接近阈值或识别失败约 5 秒后重试", "60", "秒", 1, 86400);
        addSwitch(inventory, "出售装备", "允许出售装备", false);
        addSwitch(inventory, "出售装备品质_白色", "清理白色装备", true);
        addSwitch(inventory, "出售装备品质_蓝色", "清理蓝色装备", true);
        addSwitch(inventory, "出售装备品质_绿色", "清理绿色装备", false);
        addSwitch(inventory, "出售装备品质_黄色", "清理黄色装备", false);
        addSwitch(inventory, "出售装备品质_橙色", "清理橙色装备", false);
        addSwitch(inventory, "出售装备二次确认", "每次出售装备前再次确认", true);
        addNumber(inventory, "保留蓝条数量", "保留蓝条数量", "4", "条", 0, 99999);
        addChoice(inventory, "蓝条筛选模式", "蓝条筛选条件（单选）",
                new String[]{"不筛选", "回蓝 ≥", "魔法出招 ≥", "武器出招 ≥"}, 1);
        addNumber(inventory, "保留回蓝数值", "回蓝最低值", "10", "点", 0, 99999);
        addNumber(inventory, "保留回红数值", "回红最低值", "10", "点", 0, 99999);
        addNumber(inventory, "保留回内数值", "回内最低值", "10", "点", 0, 99999);
        addNumber(inventory, "保留魔法出招数值", "魔法出招最低值", "15", "点", 0, 99999);
        addNumber(inventory, "保留武器出招数值", "武器出招最低值", "15", "点", 0, 99999);

        root = (LinearLayout) tabPages.get(4).getChildAt(0);
        LinearLayout party = section("队伍", "队长、队员和不组队互斥；名称可按行填写多个。");
        addChoice(party, "是否队长", "组队角色", new String[]{"队长", "队员", "不组队"}, 0);
        addText(party, "队长名", "队长名（每行一个）", true);
        addText(party, "队员名", "队员名（每行一个）", true);
        addNumber(party, "检测队长名字频率秒", "检测队长名字间隔", "180", "秒", 1, 86400);
        addNumber(party, "检测是否有队伍频率秒", "检测队伍间隔", "180", "秒", 1, 86400);

        root = (LinearLayout) tabPages.get(5).getChildAt(0);
        LinearLayout trade = section("交易", "普通物品须同时命中出售开关、名称清单和数量阈值；OCR 不确定时保留物品。商店页仍需设备校准。");
        addMap(trade, "卖货地图");
        addSwitch(trade, "允许出售物品", "允许出售普通物品", false);
        addText(trade, "出售物品清单", "出售物品名称（每行一个）", true);
        addNumber(trade, "出售物品数量阈值", "物品数量超过阈值才出售", "10", "个", 1, 99999);
        addSwitch(trade, "允许购买物品", "允许购买补给物品", false);
        addText(trade, "购买物品清单", "购买物品名称（每行一个）", true);
        addNumber(trade, "购买物品数量阈值", "物品数量低于阈值才购买", "10", "个", 0, 99999);
        addNumber(trade, "每次购买数量", "每次购买数量", "10", "个", 1, 99999);

        Button start = button("开始挂机", BLUE);
        start.setTextSize(16);
        start.setTypeface(Typeface.DEFAULT_BOLD);
        start.setOnClickListener(v -> confirmAndStart());
        LinearLayout.LayoutParams action = new LinearLayout.LayoutParams(-1, dp(54));
        action.setMargins(dp(18), dp(8), dp(18), dp(16));
        screen.addView(start, action);
        host.addView(screen, new FrameLayout.LayoutParams(-1, -1));
        setContentView(host);
        selectTab(Math.max(0, Math.min(tabPages.size() - 1, selectedTab)));
    }

    private void selectTab(int index) {
        selectedTab = index;
        for (int i = 0; i < tabPages.size(); i++) {
            boolean active = i == index;
            tabPages.get(i).setVisibility(active ? View.VISIBLE : View.GONE);
            Button tab = tabButtons.get(i);
            tab.setBackground(active ? RyluxDesignSystem.goldButton(this)
                    : RyluxDesignSystem.secondaryButton(this, 12));
            tab.setTextColor(active ? 0xff302315 : MUTED);
            tab.setTypeface(Typeface.DEFAULT, active ? Typeface.BOLD : Typeface.NORMAL);
            tab.setSelected(active);
        }
    }

    private void showSettings() {
        ScrollView page = new ScrollView(this);
        page.setFillViewport(true);
        page.setBackgroundColor(Color.TRANSPARENT);
        LinearLayout previousRoot = root;
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(4), dp(18), dp(28));
        page.addView(root, new ScrollView.LayoutParams(-1, -2));

        LinearLayout logs = section("运行日志", "打开后查看最新 100 行，并可一键复制全部内容。日志仅保存在本机。 ");
        Button openLogs = button("打开日志查看器", BLUE);
        addButton(logs, openLogs);
        openLogs.setOnClickListener(v -> showRuntimeLogViewer());

        String targetDescription = adminRoleConfirmed
                ? "工作台会按打开入口预选运行目标，可在桌面客户端与 Admin 专用沙箱之间切换。运行前会再次确认。"
                : "普通账号仅支持桌面客户端；BlackBox 沙箱为 Admin 专用内测功能。";
        LinearLayout selection = section("目标游戏", targetDescription
                + " Android 不允许 RYLUX 可靠强制结束桌面客户端，桌面版重启时会退回桌面并尝试重新打开。");
        RadioGroup targets = new RadioGroup(this);
        targets.setOrientation(RadioGroup.VERTICAL);
        RadioButton desktopTarget = targetModeOption("桌面客户端\n"
                + (desktopGameAvailable()
                        ? "已检测到封神榜手游 · 强制重启受 Android 限制" : "未检测到桌面安装版"));
        RadioButton sandboxTarget = targetModeOption("RYLUX 沙箱副本\n"
                + (sandboxGameAvailable() ? "已导入到沙箱" : "尚未导入到沙箱"));
        desktopTarget.setId(View.generateViewId());
        sandboxTarget.setId(View.generateViewId());
        targets.addView(desktopTarget);
        if (adminRoleConfirmed) {
            targets.addView(sandboxTarget);
        } else {
            sandboxTarget.setEnabled(false);
        }
        String selectedMode = targetMode();
        targets.check(TARGET_MODE_DESKTOP.equals(selectedMode)
                ? desktopTarget.getId() : sandboxTarget.getId());
        selection.addView(targets);
        TextView availability = label(gameStatus(), 12, MUTED, false);
        availability.setPadding(0, dp(8), 0, 0);
        selection.addView(availability);
        targets.setOnCheckedChangeListener((group, checkedId) -> {
            String mode = checkedId == desktopTarget.getId() ? TARGET_MODE_DESKTOP : TARGET_MODE_SANDBOX;
            put(TARGET_MODE_KEY, mode);
            availability.setText(gameStatus());
        });

        LinearLayout advanced = section("运行环境与诊断", "权限仍由你在系统页面手动开启；进入工作台不会启动游戏或脚本。");
        environment = label(environmentText(), 12, MUTED, false);
        advanced.addView(environment);
        accessibilityState = label(accessibilityStatus(), 13, TEXT, true);
        accessibilityState.setPadding(0, dp(10), 0, 0);
        advanced.addView(accessibilityState);
        Button enableAccessibility = button("打开无障碍服务设置", SOFT);
        enableAccessibility.setOnClickListener(v -> openAccessibilitySettings());
        addButton(advanced, enableAccessibility);
        addChoice(advanced, "引擎模式", "引擎模式（首次运行选择）",
                new String[]{"手动截图与无障碍", "Root", "无障碍服务"}, 0);
        advanced.addView(label("Android 11 及以上通过无障碍服务读取画面；此权限必须由你在系统设置中启用。", 12, MUTED, false));

        LinearLayout options = section("高级设置", "虚拟屏幕 DPI 会提供给 Lua 的显示信息接口。运行状态与失败日志可自动保存到应用私有 files/logs，最多保留 3 个 512 KiB 文件。日志上下文包含时间、线程及可用的真实来源；远程调试只保存在本机。");
        addText(options, "远程调试主机", "远程调试主机", false);
        addNumber(options, "远程调试端口", "远程调试端口", "10192", "端口", 1, 65535);
        addSwitch(options, "自动保存调试日志", "自动保存调试日志", true);
        addSwitch(options, "日志行号文件名", "日志附带时间、线程和可用文件行号", true);
        addNumber(options, "虚拟屏幕宽度", "虚拟屏幕宽度", "720", "像素", 1, 16384);
        addNumber(options, "虚拟屏幕高度", "虚拟屏幕高度", "1280", "像素", 1, 16384);
        addNumber(options, "虚拟屏幕DPI", "虚拟屏幕 DPI", LegacyLuaConfig.defaults().get("虚拟屏幕DPI"), "DPI", 1, 2000);
        addText(options, "手机编号", "手机编号", false);
        addSwitch(options, "开启vpn", "原脚本 VPN 偏好", false);

        root = previousRoot;
        Dialog dialog = new Dialog(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(14), dp(12), dp(14), dp(12));
        panel.setBackground(RyluxDesignSystem.card(this, 22));
        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label("脚本设置", 19, TEXT, true);
        heading.addView(title, new LinearLayout.LayoutParams(0, dp(48), 1));
        Button close = button("×", SOFT);
        close.setTextSize(22);
        heading.addView(close, new LinearLayout.LayoutParams(dp(46), dp(44)));
        close.setOnClickListener(v -> dialog.dismiss());
        panel.addView(heading);
        panel.addView(page, new LinearLayout.LayoutParams(-1, 0, 1));
        Button done = button("完成", BLUE);
        LinearLayout.LayoutParams doneLp = new LinearLayout.LayoutParams(-1, dp(46));
        doneLp.topMargin = dp(8);
        panel.addView(done, doneLp);
        done.setOnClickListener(v -> dialog.dismiss());
        dialog.setContentView(panel);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnDismissListener(ignored -> {
            if (targetSummary != null) targetSummary.setText(targetSummaryText());
            if (environment != null) environment.setText(environmentText());
        });
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenWidth = getResources().getDisplayMetrics().widthPixels;
            int screenHeight = getResources().getDisplayMetrics().heightPixels;
            window.setLayout(Math.min(dp(560), screenWidth - dp(32)),
                    Math.min(Math.round(screenHeight * 0.86f), screenHeight - dp(64)));
            window.setGravity(Gravity.CENTER);
        }
    }

    private RadioButton targetModeOption(String text) {
        RadioButton option = new RadioButton(this);
        option.setText(text);
        option.setTextColor(TEXT);
        option.setTextSize(13);
        option.setLineSpacing(dp(2), 1f);
        option.setPadding(dp(12), dp(6), dp(10), dp(6));
        if (Build.VERSION.SDK_INT >= 21) {
            option.setButtonTintList(android.content.res.ColorStateList.valueOf(BLUE));
        }
        option.setBackground(RyluxDesignSystem.secondaryButton(this, 14));
        RadioGroup.LayoutParams lp = new RadioGroup.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        option.setLayoutParams(lp);
        return option;
    }

    private void showOverlayPreview() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            alertDialog().setTitle("需要悬浮窗权限")
                    .setMessage("启用权限后才能显示脚本控制悬浮窗。预览只显示界面，不会启动游戏或脚本。")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("前往设置", (dialog, which) -> {
                        Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + getPackageName()));
                        startActivityForResult(intent, 417);
                    }).show();
            return;
        }
        startOverlayPreviewService();
    }

    private void startOverlayPreviewService() {
        Intent intent = new Intent(this, ScriptControlOverlayService.class)
                .setAction(ScriptControlOverlayService.ACTION_PREVIEW);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent);
        else startService(intent);
        Toast.makeText(this, "悬浮窗预览已打开；预览不会启动游戏或脚本", Toast.LENGTH_LONG).show();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 417 && Build.VERSION.SDK_INT >= 23 && Settings.canDrawOverlays(this)) {
            startOverlayPreviewService();
        }
    }

    private LinearLayout section(String title, String description) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        card.setBackground(RyluxDesignSystem.card(this, 16));
        card.addView(label(title, 16, TEXT, true));
        TextView note = label(description, 12, MUTED, false);
        note.setPadding(0, dp(5), 0, dp(12));
        card.addView(note);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(14);
        root.addView(card, lp);
        return card;
    }

    private void addAxis(LinearLayout parent, String key, String axis, String fallback) {
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(label(axis + "  ", 14, BLUE, true));
        EditText input = field(values.optString(key, fallback), false);
        input.setContentDescription("挂机点 " + axis + " 坐标");
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(5)});
        input.addTextChangedListener(watcher(() -> put(key, input.getText().toString())));
        box.addView(input, new LinearLayout.LayoutParams(0, dp(48), 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.setMargins(dp(4), dp(12), dp(4), 0);
        parent.addView(box, lp);
    }

    private void addMap(LinearLayout parent, String key) {
        parent.addView(fieldLabel(key));
        Button picker = button(mapName(values.optInt(key, 0)), SOFT);
        picker.setOnClickListener(v -> chooseMap(key, picker));
        addButton(parent, picker);
    }

    private void chooseMap(String key, Button picker) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(10), dp(16), 0);
        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setHint("搜索中文地图名或越南语旧名");
        search.setTextColor(TEXT);
        search.setHintTextColor(MUTED);
        panel.addView(search);
        ListView list = new ListView(this);
        ArrayList<String> visible = new ArrayList<>();
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, visible);
        list.setAdapter(adapter);
        panel.addView(list, new LinearLayout.LayoutParams(-1, dp(380)));
        AlertDialog dialog = alertDialog().setTitle(key).setView(panel)
                .setNegativeButton("取消", null).create();
        Runnable filter = () -> {
            String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
            visible.clear();
            for (String map : MAPS) if (map.toLowerCase(Locale.ROOT).contains(query)) visible.add(map);
            adapter.notifyDataSetChanged();
        };
        search.addTextChangedListener(watcher(filter));
        filter.run();
        list.setOnItemClickListener((listView, view, position, id) -> {
            int index = Arrays.asList(MAPS).indexOf(visible.get(position));
            put(key, index);
            picker.setText(mapName(index));
            dialog.dismiss();
        });
        dialog.show();
    }

    private void addNumber(LinearLayout parent, String key, String title, String fallback,
                           String unit, int min, int max) {
        parent.addView(fieldLabel(title + " · " + unit));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        Button minus = button("−", SOFT);
        row.addView(minus, new LinearLayout.LayoutParams(dp(48), dp(44)));
        EditText input = field(values.optString(key, fallback), false);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(46), 1);
        lp.leftMargin = dp(8);
        lp.rightMargin = dp(8);
        row.addView(input, lp);
        Button plus = button("+", SOFT);
        row.addView(plus, new LinearLayout.LayoutParams(dp(48), dp(44)));
        minus.setOnClickListener(v -> step(input, -1, min, max));
        plus.setOnClickListener(v -> step(input, 1, min, max));
        input.addTextChangedListener(watcher(() -> put(key, input.getText().toString())));
        input.setOnFocusChangeListener((v, focused) -> {
            if (!focused) input.setText(String.valueOf(Math.max(min,
                    Math.min(max, parseNumber(input.getText().toString(), min)))));
        });
        parent.addView(row);
    }

    private void step(EditText input, int delta, int min, int max) {
        int value = parseNumber(input.getText().toString(), min);
        input.setText(String.valueOf(Math.max(min, Math.min(max, value + delta))));
    }

    private void addText(LinearLayout parent, String key, String title, boolean multiline) {
        parent.addView(fieldLabel(title));
        EditText input = field(values.optString(key, ""), multiline);
        input.setHint(title);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(300)});
        input.addTextChangedListener(watcher(() -> put(key, input.getText().toString())));
        parent.addView(input, new LinearLayout.LayoutParams(-1, multiline ? dp(86) : dp(46)));
    }

    private void addSwitch(LinearLayout parent, String key, String title, boolean fallback) {
        Switch control = new Switch(this);
        control.setText(title);
        control.setTextColor(TEXT);
        control.setTextSize(13);
        control.setPadding(0, dp(8), 0, dp(8));
        control.setChecked(values.optBoolean(key, fallback));
        control.setOnCheckedChangeListener((button, checked) -> {
            if ("保护装备不出售".equals(key) && !checked) {
                alertDialog().setTitle("关闭装备保护？")
                        .setMessage("关闭后，脚本仍只出售已勾选品质；回红/回内及无法识别的词条会保留。请同时确认“允许出售装备”和品质勾选。")
                        .setNegativeButton("保持保护", (dialog, which) -> control.setChecked(true))
                        .setPositiveButton("仍要关闭", (dialog, which) -> put(key, false))
                        .setOnCancelListener(dialog -> control.setChecked(true)).show();
            } else put(key, checked);
        });
        parent.addView(control);
    }

    private void addChoice(LinearLayout parent, String key, String title, String[] options, int fallback) {
        parent.addView(fieldLabel(title));
        RadioGroup group = new RadioGroup(this);
        group.setOrientation(RadioGroup.VERTICAL);
        int selected = values.optInt(key, fallback);
        for (int i = 0; i < options.length; i++) {
            RadioButton choice = new RadioButton(this);
            choice.setId(android.view.View.generateViewId());
            choice.setText(options[i]);
            choice.setTextColor(TEXT);
            choice.setTextSize(13);
            group.addView(choice);
            if (i == selected) choice.setChecked(true);
            final int index = i;
            choice.setOnClickListener(v -> put(key, index));
        }
        parent.addView(group);
    }

    private String environmentText() {
        return "游戏环境：" + gameStatus()
                + "\n运行引擎：RYLUX 原生 CoraFlow JSON 节点执行器\n截图/OCR/触控：" + accessibilityStatus()
                + "\nOCR 使用设备端 ML Kit";
    }

    private String accessibilityStatus() {
        if (Build.VERSION.SDK_INT < 30) return "系统版本不支持无障碍截图（需要 Android 11+）";
        return isAccessibilityServiceEnabled() ? "游戏输入服务：已启用" : "游戏输入服务：未启用";
    }

    private String targetMode() {
        if (!adminRoleConfirmed) return TARGET_MODE_DESKTOP;
        String fallback = entryTargetMode == null ? TARGET_MODE_DESKTOP : entryTargetMode;
        return TARGET_MODE_SANDBOX.equals(values.optString(TARGET_MODE_KEY, fallback))
                ? TARGET_MODE_SANDBOX : TARGET_MODE_DESKTOP;
    }

    private String runtimeConfigSnapshot() {
        try {
            JSONObject snapshot = new JSONObject(values.toString());
            snapshot.put(TARGET_MODE_KEY, targetMode());
            return snapshot.toString();
        } catch (JSONException invalid) {
            return values.toString();
        }
    }

    private String requestedTargetMode(Intent intent) {
        if (intent == null) return null;
        String requested = intent.getStringExtra(EXTRA_TARGET_MODE);
        return TARGET_MODE_DESKTOP.equals(requested) || TARGET_MODE_SANDBOX.equals(requested)
                ? requested : null;
    }

    private boolean desktopGameAvailable() {
        try {
            getPackageManager().getApplicationInfo(GAME, 0);
            return true;
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            return false;
        }
    }

    private boolean sandboxGameAvailable() {
        if (!adminRoleConfirmed) return false;
        RyluxApplication app = (RyluxApplication) getApplication();
        if (!app.isBlackBoxReady()) return false;
        try {
            for (ApplicationInfo info : BlackBoxCore.get().getInstalledApplications(0, 0)) {
                if (info != null && GAME.equals(info.packageName)) return true;
            }
        } catch (Throwable ignored) { }
        return false;
    }

    private boolean selectedTargetAvailable() {
        return TARGET_MODE_DESKTOP.equals(targetMode())
                ? desktopGameAvailable() : sandboxGameAvailable();
    }

    private boolean isAccessibilityServiceEnabled() {
        if (Build.VERSION.SDK_INT < 30) return false;
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        String expected = new ComponentName(this, ScriptGameAdapter.class).flattenToString();
        return enabled != null && enabled.toLowerCase(Locale.ROOT)
                .contains(expected.toLowerCase(Locale.ROOT));
    }

    private void openAccessibilitySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (RuntimeException error) {
            Toast.makeText(this, "无法打开系统无障碍设置", Toast.LENGTH_SHORT).show();
        }
    }

    private String gameStatus() {
        String desktop = desktopGameAvailable() ? "已安装" : "未检测到";
        String sandbox = !adminRoleConfirmed ? "仅限 Admin"
                : sandboxGameAvailable() ? "已导入" : "未导入 / 沙箱未就绪";
        String mode = TARGET_MODE_DESKTOP.equals(targetMode()) ? "桌面客户端" : "RYLUX 沙箱副本";
        String selected = selectedTargetAvailable() ? "可用" : "不可用，请检查安装状态";
        return "桌面客户端：" + desktop + "\n沙箱副本：" + sandbox
                + "\n当前目标：" + mode + "（" + selected + "）";
    }

    private void showPreflight() {
        String[] roles = {"队长", "队员", "不组队"};
        String[] modes = {"不筛选", "回蓝 ≥", "魔法出招 ≥", "武器出招 ≥"};
        boolean canOpenAccessibilitySettings = Build.VERSION.SDK_INT >= 30 && !isAccessibilityServiceEnabled();
        boolean canStart = scriptCompatibilityBlockers().isEmpty()
                && ScriptGameAdapter.isConnected()
                && selectedTargetAvailable()
                && (Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this));
        String summary = "方案：" + profileName + "\n游戏：" + GAME
                + "\n运行来源：" + targetModeCaption() + "\n脚本：封神榜"
                + "\n挂机点：" + mapName(values.optInt("挂机点地图", 0))
                + " (" + values.optString("挂机点x", "100") + ", " + values.optString("挂机点y", "200") + ")"
                + "\n自动登录与崩溃恢复：" + onOff("自动登录")
                + "\n卖货地图：" + mapName(values.optInt("卖货地图", 0))
                + "\n自动战斗：" + onOff("自动战斗")
                + " · 装备耐久阈值：" + values.optString("装备耐久阈值", "15") + "%"
                + "\n队伍：" + roles[Math.max(0, Math.min(2, values.optInt("是否队长", 0)))]
                + "\n蓝条筛选：" + modes[Math.max(0, Math.min(3, values.optInt("蓝条筛选模式", 1)))]
                + "\n补给：买小红 " + (values.optBoolean("购买小红", false) ? "开" : "关")
                + " / 买小蓝 " + (values.optBoolean("购买小蓝", false) ? "开" : "关")
                + "\n背包：保留 " + values.optString("背包保留格子", "2") + " 格、"
                + values.optString("背包保留重量", "3") + " 重量"
                + "\n装备保护：" + (values.optBoolean("保护装备不出售", true) ? "开启" : "关闭")
                + "\n出售红药 / 蓝药：" + (values.optBoolean("出售全部红", false) ? "开" : "关")
                + " / " + (values.optBoolean("出售全部蓝", false) ? "开" : "关")
                + "\n出售装备：" + onOff("出售装备")
                + " · 二次确认：" + onOff("出售装备二次确认")
                + "\n交易物品清单：出售 " + values.optString("出售物品清单", "（未设置）").replace("\n", "、")
                + "；购买 " + values.optString("购买物品清单", "（未设置）").replace("\n", "、")
                + "\n\n游戏检查：" + gameStatus()
                + "\n脚本与模板资源：" + (assetsComplete()
                        ? REQUIRED_ASSETS.length + "/" + REQUIRED_ASSETS.length + " 已打包" : "资源不完整")
                + "\n配置检查：" + configurationIssues()
                + "\n运行引擎：RYLUX 原生 CoraFlow JSON\n游戏输入适配器：" + accessibilityStatus()
                + "\n工作流：运行时验证加密清单与包摘要，解密后在内存中载入 JSON 和素材"
                + "\nCoraFlow 执行阻塞项：" + scriptCompatibilityBlockers()
                + "\n悬浮窗权限：" + (Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this) ? "已就绪" : "未开启")
                + (canStart
                        ? "\n\n检查已通过。点击下方按钮继续到启动确认。"
                        : "\n\n请先完成未就绪项目，再返回启动脚本。点击下方按钮可前往开启游戏输入服务。" );
        String actionLabel = canStart ? "继续到启动确认"
                : canOpenAccessibilitySettings ? "开启游戏输入服务" : "返回工作台";
        Runnable action = canStart ? this::confirmAndStart
                : canOpenAccessibilitySettings ? this::openAccessibilitySettings : null;
        showRyluxDialog("运行前检查", summary, null, actionLabel, action);
    }

    private void confirmAndStart() {
        if (TARGET_MODE_SANDBOX.equals(targetMode()) && !adminRoleConfirmed) {
            showRyluxDialog("Admin 专用沙箱", "BlackBox 沙箱仅限 Admin。请选择桌面客户端。",
                    null, "知道了", null);
            return;
        }
        if (!MembershipAccess.hasCachedAccess(this)) {
            closeWorkbenchForExpiredMembership();
            return;
        }
        String blockers = scriptCompatibilityBlockers();
        if (!blockers.isEmpty() || !ScriptGameAdapter.isConnected()
                || !selectedTargetAvailable()
                || (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this))) {
            showPreflight();
            return;
        }
        for (String axis : new String[]{"挂机点x", "挂机点y"}) {
            if (values.has(axis) && !values.optString(axis).matches("[0-9]{1,5}")) {
                selectTab(0);
                Toast.makeText(this, "请填写 0 至 99999 的整数坐标", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        if (workflowPreflightRunning) return;
        workflowPreflightRunning = true;
        final String confirmedConfig = runtimeConfigSnapshot();
        Toast.makeText(this, "正在下载、验签并解密工作流，核对真实脚本版本…",
                Toast.LENGTH_LONG).show();
        new Thread(() -> {
            try {
                String versionSummary = CoraFlowWorkflowUpdateManager.prepareForLaunch(
                        this, new JSONObject(confirmedConfig), null);
                runOnUiThread(() -> {
                    workflowPreflightRunning = false;
                    if (isFinishing()) {
                        CoraFlowWorkflowUpdateManager.discardPrepared();
                        return;
                    }
                    showStartConfirmation(confirmedConfig, versionSummary);
                });
            } catch (Exception failure) {
                CoraFlowWorkflowUpdateManager.discardPrepared();
                runOnUiThread(() -> {
                    workflowPreflightRunning = false;
                    if (isFinishing()) return;
                    showRyluxDialog("脚本版本核验失败",
                            (failure.getMessage() == null ? failure.getClass().getSimpleName()
                                    : failure.getMessage())
                                    + "\n\n游戏尚未启动，未执行任何脚本操作。请修复或重新发布匹配版本的加密工作流后再试。",
                            null, "知道了", null);
                });
            }
        }, "RYLUX-Workflow-Preflight").start();
    }

    private void showStartConfirmation(String confirmedConfig, String versionSummary) {
        final JSONObject snapshot;
        try {
            snapshot = new JSONObject(confirmedConfig);
        } catch (JSONException invalid) {
            CoraFlowWorkflowUpdateManager.discardPrepared();
            showRyluxDialog("配置快照无效", "无法确认本次启动配置。游戏尚未启动，请返回重新检查配置。",
                    null, "知道了", null);
            return;
        }
        String targetCaption = targetModeCaption(confirmedConfig);
        String summary = "方案：" + profileName + "\n目标：封神榜手游\n运行来源："
                + targetCaption + "\n运行模式：无障碍截图与触控"
                + "\n已解密并核验脚本版本：" + versionSummary
                + "\n本机设置：" + mapName(snapshot.optInt("挂机点地图", 0))
                + "（" + snapshot.optString("挂机点x", "100") + ", " + snapshot.optString("挂机点y", "200") + "）"
                + "\n自动登录与崩溃恢复：" + onOff("自动登录", snapshot)
                + "\n\n点击开始后才会打开所选游戏并运行已核验的脚本。";
        showRyluxDialog("确认本次运行", summary, "返回检查", "开始",
                () -> startRuntime(confirmedConfig));
    }

    private void startRuntime(String confirmedConfig) {
        if (!MembershipAccess.hasCachedAccess(this)) {
            closeWorkbenchForExpiredMembership();
            return;
        }
        Toast.makeText(this, "正在重新验证会员权限…", Toast.LENGTH_SHORT).show();
        MembershipAccess.refresh(this, result -> runOnUiThread(() -> {
            if (isFinishing()) return;
            if (result == null || !result.allowed) {
                CoraFlowWorkflowUpdateManager.discardPrepared();
                showMembershipBlocked(result);
                return;
            }
            adminRoleConfirmed = SandboxAdminAccess.isAdminProfile(result.profile);
            if (TARGET_MODE_SANDBOX.equals(targetModeFromConfig(confirmedConfig))
                    && !adminRoleConfirmed) {
                CoraFlowWorkflowUpdateManager.discardPrepared();
                showRyluxDialog("Admin 专用沙箱",
                        "当前账号没有 Admin 权限，已拒绝启动沙箱脚本。桌面客户端不受影响。",
                        null, "知道了", null);
                return;
            }
            if (!isWorkflowPreflightReady(confirmedConfig)) {
                CoraFlowWorkflowUpdateManager.discardPrepared();
                showRyluxDialog("脚本预检已失效",
                        "配置内容已变化或预检缓存已过期。游戏尚未启动，请重新点击“配置方案并启动”完成脚本解密和版本核验。",
                        null, "知道了", null);
                return;
            }
            Toast.makeText(this, "正在准备并启动" + targetModeCaption(confirmedConfig) + "…", Toast.LENGTH_SHORT).show();
            new Thread(() -> prepareLocalizationThenStartRuntime(confirmedConfig),
                    "RYLUX-Script-Launch").start();
        }));
    }

    private boolean isWorkflowPreflightReady(String configJson) {
        try {
            return CoraFlowWorkflowUpdateManager.isPreparedForLaunch(new JSONObject(configJson));
        } catch (JSONException invalidConfig) {
            return false;
        }
    }

    private void prepareLocalizationThenStartRuntime(String confirmedConfig) {
        try {
            if (!isWorkflowPreflightReady(confirmedConfig)) {
                throw new IllegalStateException("启动前工作流版本核验已过期；请重新点击“配置方案并启动”。");
            }
            String confirmedMode = targetModeFromConfig(confirmedConfig);
            boolean sandbox = TARGET_MODE_SANDBOX.equals(confirmedMode);
            if (sandbox) SandboxAdminAccess.requireNow(this);
            boolean localizationEnabled = LocalizationSettings.isEnabled(this);
            if (sandbox || localizationEnabled) {
                LocalizationLaunchPreparation.prepare(this, message -> runOnUiThread(
                        () -> Toast.makeText(this, message, Toast.LENGTH_SHORT).show()));
            }
            if (!isWorkflowPreflightReady(confirmedConfig)) {
                throw new IllegalStateException("工作流预检缓存已过期；游戏尚未启动，请重新点击“配置方案并启动”。");
            }
            runOnUiThread(() -> startRuntimeServicesAndLaunchGame(confirmedConfig));
        } catch (Exception error) {
            failRuntimeLaunch(error.getMessage());
        }
    }

    private void startRuntimeServicesAndLaunchGame(String confirmedConfig) {
        // Start the host and overlay while this activity is still foreground,
        // then launch the selected game source last so its window wins focus.
        try {
            if (Build.VERSION.SDK_INT >= 23 && Settings.canDrawOverlays(this)) {
                Intent overlay = new Intent(this, ScriptControlOverlayService.class)
                        .setAction(ScriptControlOverlayService.ACTION_RUNTIME);
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(overlay);
                else startService(overlay);
            }
            Intent command = new Intent(this, ScriptRuntimeService.class)
                    .setAction(ScriptRuntimeService.ACTION_START)
                    .putExtra(ScriptRuntimeService.EXTRA_CONFIG, confirmedConfig);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(command);
            else startService(command);

            if (!launchSelectedGame(confirmedConfig)) {
                failRuntimeLaunch("RYLUX 无法打开所选的封神榜客户端。请在脚本设置中检查目标来源和安装状态。");
                return;
            }
            // Reuse exactly this confirmed snapshot when Start is pressed again
            // in the floating controller after a stop. Editing a profile later
            // must not silently alter the running scheme.
            ScriptLastRunConfig.save(this, confirmedConfig);
            Toast.makeText(this,
                    "所选游戏和脚本已启动；可用 RYLUX 悬浮面板控制",
                    Toast.LENGTH_SHORT).show();
        } catch (RuntimeException error) {
            failRuntimeLaunch(error.getMessage());
        }
    }

    private void failRuntimeLaunch(String message) {
        CoraFlowWorkflowUpdateManager.discardPrepared();
        runOnUiThread(() -> {
            stopPendingRuntime();
            showRyluxDialog("目标游戏启动失败", message == null ? "RYLUX 无法启动所选游戏。" : message,
                    null, "知道了", null);
        });
    }

    private void stopPendingRuntime() {
        Intent stop = new Intent(this, ScriptRuntimeService.class)
                .setAction(ScriptRuntimeService.ACTION_STOP);
        try { startService(stop); } catch (RuntimeException ignored) { }
        stopService(new Intent(this, ScriptControlOverlayService.class));
    }

    private boolean launchSelectedGame(String confirmedConfig) {
        String mode = targetModeFromConfig(confirmedConfig);
        if (TARGET_MODE_SANDBOX.equals(mode)) {
            if (!adminRoleConfirmed) return false;
            return BlackBoxCore.get().launchApk(GAME, 0);
        }
        Intent launch = getPackageManager().getLaunchIntentForPackage(GAME);
        if (launch == null) return false;
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(launch);
            return true;
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    private String targetModeCaption() {
        return TARGET_MODE_DESKTOP.equals(targetMode()) ? "桌面安装版封神榜手游" : "RYLUX 沙箱中的封神榜";
    }

    private String targetModeCaption(String config) {
        return TARGET_MODE_DESKTOP.equals(targetModeFromConfig(config))
                ? "桌面安装版封神榜手游" : "RYLUX 沙箱中的封神榜";
    }

    private String targetSummaryText() {
        return "封神榜脚本 · 当前目标：" + targetModeCaption() + " · 打开页面不会自动启动游戏或脚本";
    }

    static String targetModeFromConfig(String config) {
        try {
            String mode = new JSONObject(config).optString(TARGET_MODE_KEY, TARGET_MODE_DESKTOP);
            return TARGET_MODE_SANDBOX.equals(mode) ? TARGET_MODE_SANDBOX : TARGET_MODE_DESKTOP;
        } catch (JSONException invalid) {
            return TARGET_MODE_DESKTOP;
        }
    }

    private void showRyluxDialog(String title, String message, String secondaryLabel,
                                 String primaryLabel, Runnable primaryAction) {
        Dialog dialog = new Dialog(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(18), dp(20), dp(16));
        card.setBackground(round(CARD, 18));
        TextView heading = label(title, 18, TEXT, true);
        heading.setPadding(0, 0, 0, dp(10));
        card.addView(heading);
        ScrollView scroll = new ScrollView(this) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int maxHeight = Math.max(dp(120), getResources().getDisplayMetrics().heightPixels - dp(180));
                int parentMode = MeasureSpec.getMode(heightMeasureSpec);
                if (parentMode != MeasureSpec.UNSPECIFIED) {
                    maxHeight = Math.min(maxHeight, MeasureSpec.getSize(heightMeasureSpec));
                }
                super.onMeasure(widthMeasureSpec,
                        MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST));
            }
        };
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(true);
        TextView details = label(message, 14, TEXT, false);
        details.setLineSpacing(dp(3), 1f);
        scroll.addView(details, new ScrollView.LayoutParams(-1, -2));
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(-1, -2);
        scrollLp.bottomMargin = dp(16);
        card.addView(scroll, scrollLp);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        if (secondaryLabel != null) {
            Button secondary = button(secondaryLabel, SOFT);
            actions.addView(secondary, new LinearLayout.LayoutParams(0, dp(44), 1));
            LinearLayout.LayoutParams primaryLp = new LinearLayout.LayoutParams(0, dp(44), 1);
            primaryLp.leftMargin = dp(8);
            Button primary = button(primaryLabel, BLUE);
            primary.setOnClickListener(v -> {
                dialog.dismiss();
                if (primaryAction != null) primaryAction.run();
            });
            secondary.setOnClickListener(v -> dialog.dismiss());
            actions.addView(primary, primaryLp);
        } else {
            Button primary = button(primaryLabel, BLUE);
            primary.setOnClickListener(v -> {
                dialog.dismiss();
                if (primaryAction != null) primaryAction.run();
            });
            actions.addView(primary, new LinearLayout.LayoutParams(-1, dp(44)));
        }
        card.addView(actions);
        dialog.setContentView(card);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int maxWidth = dp(520);
            int screenWidth = getResources().getDisplayMetrics().widthPixels - dp(32);
            window.setLayout(Math.min(maxWidth, screenWidth), -2);
            window.setGravity(Gravity.CENTER);
        }
        dialog.show();
        if (window != null) {
            int maxWidth = dp(520);
            int screenWidth = getResources().getDisplayMetrics().widthPixels - dp(32);
            window.setLayout(Math.min(maxWidth, screenWidth), -2);
        }
    }

    private String scriptCompatibilityBlockers() {
        // The selected runtime executes the signed CoraFlow JSON graph directly.
        return "";
    }

    private String onOff(String key) {
        String defaultValue = LegacyLuaConfig.defaults().get(key);
        boolean fallback = defaultValue != null && Boolean.parseBoolean(defaultValue);
        return values.optBoolean(key, fallback) ? "开启" : "关闭";
    }

    private String onOff(String key, JSONObject snapshot) {
        String defaultValue = LegacyLuaConfig.defaults().get(key);
        boolean fallback = defaultValue != null && Boolean.parseBoolean(defaultValue);
        return snapshot.optBoolean(key, fallback) ? "开启" : "关闭";
    }

    private String configurationIssues() {
        String[][] numbers = {
                {"挂机点x", "100", "0", "99999"}, {"挂机点y", "200", "0", "99999"},
                {"挂机不移动秒", "60", "1", "86400"}, {"背包检测间隔秒", "60", "1", "86400"},
                {"背包保留格子", "2", "0", "99999"}, {"背包保留重量", "3", "0", "99999"}
        };
        StringBuilder invalid = new StringBuilder();
        for (String[] item : numbers) {
            int value = parseNumber(values.optString(item[0], item[1]), -1);
            if (value < Integer.parseInt(item[2]) || value > Integer.parseInt(item[3])) {
                if (invalid.length() > 0) invalid.append("、");
                invalid.append(item[0]);
            }
        }
        return invalid.length() == 0 ? "基本数值有效" : "请检查 " + invalid;
    }

    private boolean assetsComplete() {
        for (String path : REQUIRED_ASSETS) {
            try (InputStream ignored = getAssets().open("script_modules/" + path)) { }
            catch (IOException error) { return false; }
        }
        return true;
    }

    private void chooseProfile() {
        JSONArray names = profileNames();
        String[] items = new String[names.length()];
        for (int i = 0; i < items.length; i++) items[i] = names.optString(i);
        alertDialog().setTitle("切换配置方案")
                .setItems(items, (dialog, which) -> {
                    profileName = items[which];
                    preferences.edit().putString("selected", profileName).apply();
                    loadProfile();
                    buildUi();
                }).setNegativeButton("取消", null).show();
    }

    private void saveAsProfile() {
        EditText input = field("", false);
        input.setHint("输入方案名称");
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(32)});
        LinearLayout container = new LinearLayout(this);
        container.setPadding(dp(20), 0, dp(20), 0);
        container.addView(input, new LinearLayout.LayoutParams(-1, dp(54)));
        alertDialog().setTitle("另存为命名方案").setView(container)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        Toast.makeText(this, "方案名称不能为空", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    JSONArray names = profileNames();
                    for (int i = 0; i < names.length(); i++) {
                        if (name.equals(names.optString(i))) {
                            Toast.makeText(this, "同名方案已存在", Toast.LENGTH_SHORT).show();
                            return;
                        }
                    }
                    names.put(name);
                    profileName = name;
                    preferences.edit().putString("names", names.toString())
                            .putString("selected", name).putString("profile:" + name, values.toString()).apply();
                    buildUi();
                }).show();
    }

    private JSONArray profileNames() {
        try {
            JSONArray names = new JSONArray(preferences.getString("names", "[\"默认方案\"]"));
            if (names.length() > 0) return names;
        } catch (JSONException ignored) { }
        return new JSONArray().put("默认方案");
    }

    private void loadProfile() {
        try { values = new JSONObject(preferences.getString("profile:" + profileName, "{}")); }
        catch (JSONException ignored) { values = new JSONObject(); }
        if (!values.has("虚拟屏幕DPI")) put("虚拟屏幕DPI", LegacyLuaConfig.defaults().get("虚拟屏幕DPI"));
        migrateGearQuality();
    }

    private void migrateGearQuality() {
        String[] keys = {"出售装备品质_白色", "出售装备品质_蓝色", "出售装备品质_绿色",
                "出售装备品质_黄色", "出售装备品质_橙色"};
        for (String key : keys) if (values.has(key)) return;
        if (!values.has("出售装备品质上限")) {
            put(keys[0], true);
            put(keys[1], true);
            put(keys[2], false);
            put(keys[3], false);
            put(keys[4], false);
            return;
        }
        int legacyLevel = Math.max(0, Math.min(2, values.optInt("出售装备品质上限", 0)));
        put(keys[0], legacyLevel >= 1);
        put(keys[1], false);
        put(keys[2], legacyLevel >= 2);
        put(keys[3], false);
        put(keys[4], false);
    }

    private void put(String key, Object value) {
        try {
            values.put(key, value);
            preferences.edit().putString("profile:" + profileName, values.toString()).apply();
        } catch (JSONException ignored) {
            Toast.makeText(this, "方案保存失败", Toast.LENGTH_SHORT).show();
        }
    }

    private String mapName(int index) {
        return MAPS[Math.max(0, Math.min(MAPS.length - 1, index))];
    }

    private static int parseNumber(String raw, int fallback) {
        try { return Integer.parseInt(raw); }
        catch (NumberFormatException ignored) { return fallback; }
    }

    private TextWatcher watcher(Runnable action) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { action.run(); }
            @Override public void afterTextChanged(Editable s) { }
        };
    }

    private EditText field(String value, boolean multiline) {
        EditText view = new EditText(this);
        view.setText(value);
        view.setTextColor(TEXT);
        view.setHintTextColor(MUTED);
        view.setTextSize(14);
        view.setSingleLine(!multiline);
        view.setBackground(RyluxDesignSystem.secondaryButton(this, 10));
        view.setPadding(dp(12), dp(8), dp(12), dp(8));
        return view;
    }

    private TextView fieldLabel(String title) {
        TextView view = label(title, 13, TEXT, true);
        view.setPadding(0, dp(10), 0, dp(5));
        return view;
    }

    private void addButton(LinearLayout parent, Button button) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
        lp.topMargin = dp(8);
        parent.addView(button, lp);
    }

    private TextView label(String text, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(color);
        view.setTextSize(size);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private AlertDialog.Builder alertDialog() {
        return new AlertDialog.Builder(this, R.style.RyluxAlertDialogTheme);
    }

    private Button button(String text, int color) {
        Button view = new Button(this);
        view.setText(text);
        view.setTextSize(13);
        view.setAllCaps(false);
        view.setTextColor(color == BLUE ? 0xff302315 : TEXT);
        view.setBackground(color == BLUE ? RyluxDesignSystem.goldButton(this)
                : RyluxDesignSystem.secondaryButton(this, 12));
        view.setElevation(dp(2));
        return view;
    }

    private GradientDrawable round(int color, int radiusDp) {
        if (color == BLUE) return RyluxDesignSystem.primaryButton(this, radiusDp);
        if (color == SOFT) return RyluxDesignSystem.secondaryButton(this, radiusDp);
        if (color == CARD) return RyluxDesignSystem.card(this, radiusDp);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radiusDp));
        shape.setStroke(dp(1), BORDER);
        return shape;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
