package com.belka.petitplanettracker;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashMap;
import java.util.Map;

public final class MainActivity extends Activity {
    private static final int BG = 0xFF1E1F22;
    private static final int PANEL = 0xFF2B2D31;
    private static final int FG = 0xFFF2F3F5;
    private static final int MUTED = 0xFFA9ADB5;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Map<Integer, Button> modeButtons = new HashMap<>();
    private final Runnable ticker = this::tick;

    private int accent;
    private FrameLayout rootLayout;
    private LinearLayout menuPanel;
    private Button handleButton;
    private TextView titleView;
    private TextView backgroundStatus;
    private TextView statusView;
    private TextView detailsView;
    private Button overlayButton;
    private Button notificationButton;
    private Button batteryButton;
    private Button codesButton;
    private Button accentButton;
    private Button hideButton;
    private TextView authorView;
    private boolean menuHidden;
    private int menuWidthPx;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        accent = AppSettings.accent(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        if (!TrackerService.isRunning) {
            synchronized (TrackerService.selectedIds) {
                TrackerService.selectedIds.clear();
            }
        }
        setContentView(buildUi());
        refreshModes();
        refreshStatus();
        refreshPermissions();
        if (!TrackerService.selectedIds.isEmpty()) {
            startTrackerService();
        }
        handler.post(ticker);
    }

    private FrameLayout buildUi() {
        rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(BG);
        int top = statusBarHeight();
        rootLayout.setPadding(0, top, 0, 0);

        backgroundStatus = new TextView(this);
        backgroundStatus.setText("No modes selected");
        backgroundStatus.setTextColor(MUTED);
        backgroundStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        backgroundStatus.setGravity(Gravity.CENTER);
        backgroundStatus.setPadding(dp(24), dp(20), dp(24), dp(20));
        rootLayout.addView(backgroundStatus, frameParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP
        ));

        handleButton = new Button(this);
        handleButton.setText("☰");
        handleButton.setAllCaps(false);
        handleButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        handleButton.setTextColor(AppSettings.textOn(accent));
        handleButton.setPadding(0, 0, 0, 0);
        handleButton.setBackground(rounded(accent, dp(12)));
        handleButton.setContentDescription("Open tracker menu");
        handleButton.setOnClickListener(v -> showMenu());
        handleButton.setVisibility(View.GONE);
        FrameLayout.LayoutParams handleParams = frameParams(dp(44), dp(44), Gravity.TOP | Gravity.START);
        handleParams.leftMargin = dp(10);
        handleParams.topMargin = dp(12);
        rootLayout.addView(handleButton, handleParams);

        menuPanel = new LinearLayout(this);
        menuPanel.setOrientation(LinearLayout.VERTICAL);
        menuPanel.setBackgroundColor(BG);
        menuPanel.setElevation(dp(12));
        int screen = getResources().getDisplayMetrics().widthPixels;
        menuWidthPx = Math.min(dp(360), screen - dp(20));
        FrameLayout.LayoutParams menuParams = new FrameLayout.LayoutParams(
            menuWidthPx,
            ViewGroup.LayoutParams.MATCH_PARENT,
            Gravity.START | Gravity.TOP
        );
        rootLayout.addView(menuPanel, menuParams);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(10), dp(18), dp(28));
        content.setBackgroundColor(BG);
        scroll.addView(content, new ScrollView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        menuPanel.addView(scroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleView = new TextView(this);
        titleView.setText("PetitTracker");
        titleView.setTextColor(accent);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 25);
        titleView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        titleRow.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hideButton = new Button(this);
        hideButton.setText("‹");
        hideButton.setAllCaps(false);
        hideButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        hideButton.setTextColor(accent);
        hideButton.setPadding(dp(10), 0, dp(10), 0);
        hideButton.setMinWidth(0);
        hideButton.setMinimumWidth(0);
        hideButton.setBackground(rounded(PANEL, dp(10)));
        hideButton.setContentDescription("Hide tracker menu");
        hideButton.setOnClickListener(v -> hideMenu());
        titleRow.addView(hideButton, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            dp(40)
        ));
        content.addView(titleRow);

        authorView = new TextView(this);
        authorView.setText(R.string.author_label);
        authorView.setTextColor(accent);
        authorView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        authorView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        authorView.setPadding(0, dp(2), 0, 0);
        authorView.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.author_url))));
            } catch (Exception ignored) {
            }
        });
        content.addView(authorView);

        TextView server = new TextView(this);
        server.setText("server EU · v" + versionName());
        server.setTextColor(MUTED);
        server.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams serverParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        serverParams.bottomMargin = dp(14);
        content.addView(server, serverParams);

        LinearLayout modes = new LinearLayout(this);
        modes.setOrientation(LinearLayout.VERTICAL);
        content.addView(modes);
        LinearLayout row = null;
        for (int index = 0; index < Item.ALL.length; index++) {
            if (index % 2 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                );
                rowParams.bottomMargin = dp(4);
                modes.addView(row, rowParams);
            }
            Item item = Item.ALL[index];
            Button button = new Button(this);
            button.setText(item.name);
            button.setAllCaps(false);
            button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            );
            buttonParams.setMargins(dp(3), dp(3), dp(3), dp(3));
            button.setLayoutParams(buttonParams);
            button.setOnClickListener(v -> toggleMode(item));
            row.addView(button);
            modeButtons.put(item.id, button);
        }

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setPadding(0, dp(8), 0, 0);
        codesButton = actionButton("Codes list", PANEL, accent);
        codesButton.setOnClickListener(v -> openCodes());
        toolbar.addView(codesButton, new LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        ));
        accentButton = actionButton("Accent color", PANEL, FG);
        accentButton.setOnClickListener(v -> openAccentDialog());
        LinearLayout.LayoutParams accentParams = new LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        );
        accentParams.leftMargin = dp(6);
        toolbar.addView(accentButton, accentParams);
        content.addView(toolbar);

        statusView = new TextView(this);
        statusView.setTextColor(FG);
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        statusView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        statusParams.topMargin = dp(16);
        content.addView(statusView, statusParams);

        detailsView = new TextView(this);
        detailsView.setTextColor(MUTED);
        detailsView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        detailsParams.topMargin = dp(4);
        content.addView(detailsView, detailsParams);

        TextView permissionsTitle = new TextView(this);
        permissionsTitle.setText("Permissions");
        permissionsTitle.setTextColor(FG);
        permissionsTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        permissionsTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams permissionsTitleParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        permissionsTitleParams.topMargin = dp(22);
        content.addView(permissionsTitle, permissionsTitleParams);

        overlayButton = permissionButton();
        overlayButton.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Intent intent = new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())
                );
                startActivity(intent);
            }
        });
        content.addView(overlayButton);

        notificationButton = permissionButton();
        notificationButton.setOnClickListener(v -> requestNotificationPermission());
        content.addView(notificationButton);

        batteryButton = permissionButton();
        batteryButton.setOnClickListener(v -> openBatterySettings());
        content.addView(batteryButton);

        TextView hint = new TextView(this);
        hint.setText(
            "Codes appear as overlays over other apps after you select modes. "
                + "Copy closes the code card and shows Keep/Sold out. "
                + "Close & Keep keeps the normal cooldown. "
                + "Sold out bans a code until the next midnight reset."
        );
        hint.setTextColor(MUTED);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hint.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        hintParams.topMargin = dp(18);
        content.addView(hint, hintParams);

        return rootLayout;
    }

    private Button actionButton(String label, int background, int foreground) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        button.setTextColor(foreground);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setBackground(rounded(background, dp(12)));
        return button;
    }

    private Button permissionButton() {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        button.setTextColor(FG);
        button.setBackground(rounded(PANEL, dp(12)));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.topMargin = dp(8);
        button.setLayoutParams(params);
        return button;
    }

    private void openCodes() {
        startActivity(new Intent(this, CodesActivity.class));
    }

    private void openAccentDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(16), dp(20), dp(8));
        box.setBackgroundColor(BG);

        TextView presets = new TextView(this);
        presets.setText("Preset colors");
        presets.setTextColor(FG);
        presets.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        presets.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        box.addView(presets);

        int[] colors = {
            0xFFF5C542, 0xFF4DD0E1, 0xFF66BB6A, 0xFFFF8A65,
            0xFFF06292, 0xFFBA68C8, 0xFF64B5F6, 0xFFEF5350
        };
        LinearLayout swatches = null;
        for (int index = 0; index < colors.length; index++) {
            if (index % 4 == 0) {
                swatches = new LinearLayout(this);
                swatches.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                );
                rowParams.topMargin = dp(8);
                box.addView(swatches, rowParams);
            }
            Button swatch = new Button(this);
            swatch.setAllCaps(false);
            swatch.setText(colors[index] == accent ? "✓" : "");
            swatch.setTextColor(AppSettings.textOn(colors[index]));
            swatch.setBackground(rounded(colors[index], dp(10)));
            final int color = colors[index];
            swatch.setOnClickListener(v -> {
                applyAccent(color);
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0,
                dp(44),
                1f
            );
            params.setMargins(dp(3), 0, dp(3), 0);
            swatches.addView(swatch, params);
        }

        TextView customLabel = new TextView(this);
        customLabel.setText("Custom hex");
        customLabel.setTextColor(FG);
        customLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        customLabel.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams customLabelParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        customLabelParams.topMargin = dp(16);
        box.addView(customLabel, customLabelParams);

        EditText hex = new EditText(this);
        hex.setSingleLine(true);
        hex.setInputType(InputType.TYPE_CLASS_TEXT);
        hex.setText(AppSettings.hex(accent));
        hex.setTextColor(FG);
        hex.setHint("#F5C542");
        box.addView(hex, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        Button apply = actionButton("Apply hex", accent, AppSettings.textOn(accent));
        LinearLayout.LayoutParams applyParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        applyParams.topMargin = dp(8);
        box.addView(apply, applyParams);

        AlertDialog dialog = new AlertDialog.Builder(this)
            .setView(box)
            .setNegativeButton("Cancel", null)
            .create();
        apply.setOnClickListener(v -> {
            int parsed = AppSettings.parseColor(hex.getText().toString(), -1);
            if (parsed == -1) {
                Toast.makeText(this, "Use a hex color like #F5C542", Toast.LENGTH_SHORT).show();
                return;
            }
            applyAccent(parsed);
            dialog.dismiss();
        });
        dialog.show();
    }

    private void applyAccent(int color) {
        accent = color;
        AppSettings.setAccent(this, color);
        titleView.setTextColor(accent);
        authorView.setTextColor(accent);
        hideButton.setTextColor(accent);
        codesButton.setTextColor(accent);
        handleButton.setTextColor(AppSettings.textOn(accent));
        handleButton.setBackground(rounded(accent, dp(12)));
        refreshModes();
        refreshStatus();
    }

    private void hideMenu() {
        if (menuHidden) {
            return;
        }
        menuHidden = true;
        handleButton.setVisibility(View.VISIBLE);
        int width = menuPanel.getWidth() > 0 ? menuPanel.getWidth() : menuWidthPx;
        menuPanel.animate()
            .translationX(-width)
            .setDuration(220)
            .withEndAction(() -> {
                if (menuHidden) {
                    menuPanel.setVisibility(View.GONE);
                }
            })
            .start();
        refreshStatus();
    }

    private void showMenu() {
        if (!menuHidden) {
            return;
        }
        menuHidden = false;
        int width = menuPanel.getWidth() > 0 ? menuPanel.getWidth() : menuWidthPx;
        menuPanel.setVisibility(View.VISIBLE);
        menuPanel.setTranslationX(-width);
        menuPanel.animate()
            .translationX(0)
            .setDuration(220)
            .withEndAction(() -> handleButton.setVisibility(View.GONE))
            .start();
        refreshStatus();
    }

    @Override
    public void onBackPressed() {
        if (!menuHidden) {
            hideMenu();
            return;
        }
        super.onBackPressed();
    }

    private void tick() {
        if (!TrackerService.isRunning && !TrackerService.selectedIds.isEmpty()) {
            startTrackerService();
        }
        refreshModes();
        refreshStatus();
        refreshPermissions();
        handler.postDelayed(ticker, 1000);
    }

    private void toggleMode(Item item) {
        String key = String.valueOf(item.id);
        synchronized (TrackerService.selectedIds) {
            if (TrackerService.selectedIds.contains(key)) {
                TrackerService.selectedIds.remove(key);
            } else {
                TrackerService.selectedIds.add(key);
            }
        }
        refreshModes();
        if (TrackerService.selectedIds.isEmpty()) {
            TrackerStatus.status = "No modes selected";
            TrackerStatus.details = "select one or more modes";
            stopService(new Intent(this, TrackerService.class));
        } else {
            TrackerStatus.status = "Starting…";
            TrackerStatus.details = "";
            startTrackerService();
        }
        refreshStatus();
    }

    private void startTrackerService() {
        Intent intent = new Intent(this, TrackerService.class);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
    }

    private void refreshModes() {
        for (Item item : Item.ALL) {
            Button button = modeButtons.get(item.id);
            if (button == null) {
                continue;
            }
            boolean selected;
            synchronized (TrackerService.selectedIds) {
                selected = TrackerService.selectedIds.contains(String.valueOf(item.id));
            }
            GradientDrawable background = new GradientDrawable();
            background.setColor(selected ? accent : PANEL);
            background.setCornerRadius(dp(12));
            button.setBackground(background);
            button.setTextColor(selected ? AppSettings.textOn(accent) : FG);
        }
    }

    private void refreshStatus() {
        if (statusView == null || detailsView == null) {
            return;
        }
        String status;
        String details;
        if (TrackerService.isRunning) {
            status = TrackerStatus.status;
            details = TrackerStatus.details;
        } else if (!TrackerService.selectedIds.isEmpty()) {
            status = "Starting…";
            details = "";
        } else {
            status = "No modes selected";
            details = "select one or more modes";
        }
        statusView.setText(status);
        detailsView.setText(details);
        backgroundStatus.setText(
            menuHidden ? status + "\n\nTap ☰ to open the tracker menu" : status
        );
    }

    private void refreshPermissions() {
        if (overlayButton == null) {
            return;
        }
        boolean overlay = Settings.canDrawOverlays(this);
        overlayButton.setEnabled(!overlay);
        overlayButton.setText(overlay ? "Overlay permission granted" : "Allow overlay");

        boolean notifications = Build.VERSION.SDK_INT < 33
            || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        notificationButton.setEnabled(!notifications);
        notificationButton.setText(notifications ? "Notifications granted" : "Allow notifications");

        PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
        boolean battery = power.isIgnoringBatteryOptimizations(getPackageName());
        batteryButton.setEnabled(!battery);
        batteryButton.setText(battery ? "Battery optimization off" : "Ignore battery optimizations");
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 21);
        }
    }

    private void openBatterySettings() {
        try {
            Intent intent = new Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + getPackageName())
            );
            startActivity(intent);
        } catch (Exception exception) {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        UpdateManager.setForegroundActivity(this);
        boolean handled = UpdateManager.installIfReady(this);
        if (!handled) {
            UpdateManager.check(this);
        }
        if (!TrackerService.isRunning && !TrackerService.selectedIds.isEmpty()) {
            startTrackerService();
        }
        refreshModes();
        refreshStatus();
        refreshPermissions();
    }

    @Override
    protected void onPause() {
        UpdateManager.clearForegroundActivity(this);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(ticker);
        super.onDestroy();
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(radius);
        return background;
    }

    private FrameLayout.LayoutParams frameParams(int width, int height, int gravity) {
        return new FrameLayout.LayoutParams(width, height, gravity);
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception exception) {
            return "?";
        }
    }

    private int statusBarHeight() {
        int resource = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return resource > 0 ? getResources().getDimensionPixelSize(resource) : 0;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
