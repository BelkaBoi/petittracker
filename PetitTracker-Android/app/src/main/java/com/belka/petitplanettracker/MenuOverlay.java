package com.belka.petitplanettracker;

import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashMap;
import java.util.Map;

final class MenuOverlay {
    private static final int BG = 0xFF1E1F22;
    private static final int PANEL = 0xFF2B2D31;
    private static final int FG = 0xFFF2F3F5;
    private static final int MUTED = 0xFFA9ADB5;
    private static final String LOG_TAG = "PetitTracker";
    private static volatile MenuOverlay instance;
    private static volatile boolean suppressedForCodes;

    private final Context context;
    private final WindowManager windowManager;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<Integer, Button> modeButtons = new HashMap<>();
    private final Runnable ticker = this::tick;

    private int accent;
    private int lastAccent;
    private FrameLayout root;
    private LinearLayout menuPanel;
    private ScrollView scroll;
    private LinearLayout content;
    private Button handleButton;
    private TextView titleView;
    private TextView authorView;
    private TextView statusView;
    private TextView detailsView;
    private TextView permissionsTitle;
    private TextView serverLabel;
    private final Map<String, Button> serverButtons = new HashMap<>();
    private Button hideButton;
    private Button codesButton;
    private Button accentButton;
    private Button overlayButton;
    private Button notificationButton;
    private Button batteryButton;
    private TextView resizeGrip;
    private WindowManager.LayoutParams params;
    private boolean attached;
    private boolean suppressed;
    private boolean menuHidden;
    private int menuWidthPx;
    private int menuHeightPx;
    private int statusBarPx;

    MenuOverlay(Context context) {
        this.context = context;
        this.windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        this.accent = AppSettings.accent(context);
        this.lastAccent = accent;
        this.suppressed = suppressedForCodes;
        this.statusBarPx = statusBarHeight();
        instance = this;
        build();
    }

    static void setSuppressedForCodes(boolean hide) {
        suppressedForCodes = hide;
        MenuOverlay current = instance;
        if (current != null) {
            current.main.post(() -> current.applySuppressed(hide));
        }
    }

    private void applySuppressed(boolean hide) {
        if (suppressed == hide) {
            return;
        }
        suppressed = hide;
        if (hide) {
            main.removeCallbacks(ticker);
            if (attached) {
                try {
                    windowManager.removeView(root);
                } catch (Exception ignored) {
                }
                attached = false;
            }
        } else {
            attach();
        }
    }

    void attach() {
        if (attached || suppressed || !Settings.canDrawOverlays(context)) {
            return;
        }
        if (params == null) {
            params = new WindowManager.LayoutParams(
                menuHidden ? WindowManager.LayoutParams.WRAP_CONTENT : menuWidthPx,
                menuHidden ? WindowManager.LayoutParams.WRAP_CONTENT : menuHeightPx,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT
            );
            params.gravity = Gravity.TOP | Gravity.START;
            params.x = dp(8);
            params.y = statusBarPx + dp(8);
            int minWidth = Math.max(dp(140), Math.min(dp(200), screenWidthPx() - dp(16)));
            int minHeight = Math.max(
                dp(120),
                Math.min(dp(160), screenHeightPx() - statusBarPx - dp(16))
            );
            OverlayGestures.attachResize(
                context,
                windowManager,
                root,
                params,
                resizeGrip,
                minWidth,
                minHeight,
                (width, height) -> {
                    menuWidthPx = width;
                    menuHeightPx = height;
                }
            );
        }
        fitWindowToScreen();
        try {
            windowManager.addView(root, params);
            attached = true;
        } catch (Exception exception) {
            Log.w(LOG_TAG, "menu overlay failed to attach", exception);
            return;
        }
        main.removeCallbacks(ticker);
        main.post(ticker);
    }

    void remove() {
        main.removeCallbacks(ticker);
        if (attached) {
            try {
                windowManager.removeView(root);
            } catch (Exception ignored) {
            }
            attached = false;
        }
        if (instance == this) {
            instance = null;
        }
    }

    private void build() {
        root = new FrameLayout(context);
        root.setClipChildren(false);

        int screenWidth = screenWidthPx();
        int screenHeight = screenHeightPx();
        menuWidthPx = Math.min(
            dp(280),
            Math.min(screenWidth - dp(16), Math.round(screenWidth * 0.72f))
        );
        menuWidthPx = Math.max(dp(200), menuWidthPx);
        menuHeightPx = Math.min(dp(520), Math.round(screenHeight * 0.62f));
        menuHeightPx = Math.max(
            dp(200),
            Math.min(menuHeightPx, screenHeight - statusBarPx - dp(16))
        );
        root.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_OUTSIDE) {
                hideMenu();
                return true;
            }
            return false;
        });

        handleButton = new Button(context);
        handleButton.setText("☰");
        handleButton.setAllCaps(false);
        handleButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        handleButton.setTextColor(AppSettings.textOn(accent));
        handleButton.setPadding(0, 0, 0, 0);
        handleButton.setBackground(rounded(accent, dp(12)));
        handleButton.setContentDescription("Open tracker menu");
        handleButton.setVisibility(View.GONE);
        handleButton.setOnClickListener(v -> showMenu());
        root.addView(handleButton, new FrameLayout.LayoutParams(
            dp(44),
            dp(44),
            Gravity.TOP | Gravity.START
        ));
        setupDrag(handleButton, true);

        menuPanel = new LinearLayout(context);
        menuPanel.setOrientation(LinearLayout.VERTICAL);
        menuPanel.setBackgroundColor(BG);
        menuPanel.setElevation(dp(12));
        FrameLayout.LayoutParams menuParams = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
            Gravity.TOP | Gravity.START
        );
        root.addView(menuPanel, menuParams);

        scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(8), dp(14), dp(38));
        content.setBackgroundColor(BG);
        scroll.addView(content, new ScrollView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        menuPanel.addView(scroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ));

        LinearLayout titleRow = new LinearLayout(context);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView grip = new TextView(context);
        grip.setText("⠿");
        grip.setTextColor(MUTED);
        grip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        grip.setPadding(0, 0, dp(8), 0);
        grip.setContentDescription("Drag tracker menu");
        titleRow.addView(grip);
        setupDrag(grip, false);

        titleView = new TextView(context);
        titleView.setText("PetitTracker");
        titleView.setTextColor(accent);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        titleView.setTypeface(Fonts.sans(context, Typeface.BOLD));
        titleRow.addView(titleView, new LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        ));
        setupDrag(titleView, false);

        hideButton = new Button(context);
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

        authorView = new TextView(context);
        authorView.setText(R.string.author_label);
        authorView.setTextColor(accent);
        authorView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        authorView.setTypeface(Fonts.sans(context, Typeface.BOLD));
        authorView.setPadding(0, dp(2), 0, 0);
        authorView.setOnClickListener(v -> {
            try {
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(context.getString(R.string.author_url)));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(intent);
            } catch (Exception ignored) {
            }
        });
        content.addView(authorView);

        serverLabel = new TextView(context);
        serverLabel.setText("server " + AppSettings.serverLabel(context) + " · v" + versionName());
        serverLabel.setTextColor(MUTED);
        serverLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams serverLabelParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        content.addView(serverLabel, serverLabelParams);

        LinearLayout serverGrid = new LinearLayout(context);
        serverGrid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams serverGridParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        serverGridParams.topMargin = dp(6);
        serverGridParams.bottomMargin = dp(14);
        content.addView(serverGrid, serverGridParams);
        LinearLayout serverRow = null;
        for (int index = 0; index < AppSettings.SERVER_IDS.length; index++) {
            if (index % 2 == 0) {
                serverRow = new LinearLayout(context);
                serverRow.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams serverRowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                );
                if (index > 0) {
                    serverRowParams.topMargin = dp(6);
                }
                serverGrid.addView(serverRow, serverRowParams);
            }
            final String id = AppSettings.SERVER_IDS[index];
            Button button = actionButton(AppSettings.SERVER_LABELS[index], PANEL, FG);
            button.setOnClickListener(v -> chooseServer(id));
            LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            );
            if (index % 2 == 1) {
                buttonParams.leftMargin = dp(6);
            }
            serverRow.addView(button, buttonParams);
            serverButtons.put(id, button);
        }
        refreshServerButtons();

        LinearLayout modes = new LinearLayout(context);
        modes.setOrientation(LinearLayout.VERTICAL);
        content.addView(modes);
        LinearLayout row = null;
        for (int index = 0; index < Item.ALL.length; index++) {
            if (index % 2 == 0) {
                row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                );
                rowParams.bottomMargin = dp(4);
                modes.addView(row, rowParams);
            }
            Item item = Item.ALL[index];
            Button button = new Button(context);
            button.setText(item.name);
            button.setAllCaps(false);
            button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            button.setTypeface(Fonts.sans(context, Typeface.BOLD));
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

        LinearLayout toolbar = new LinearLayout(context);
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
        accentButton.setOnClickListener(v -> openAccent());
        LinearLayout.LayoutParams accentParams = new LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        );
        accentParams.leftMargin = dp(6);
        toolbar.addView(accentButton, accentParams);
        content.addView(toolbar);

        statusView = new TextView(context);
        statusView.setTextColor(FG);
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        statusView.setTypeface(Fonts.sans(context, Typeface.BOLD));
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        statusParams.topMargin = dp(16);
        content.addView(statusView, statusParams);

        detailsView = new TextView(context);
        detailsView.setTextColor(MUTED);
        detailsView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        detailsParams.topMargin = dp(4);
        content.addView(detailsView, detailsParams);

        permissionsTitle = new TextView(context);
        permissionsTitle.setText("Permissions");
        permissionsTitle.setTextColor(FG);
        permissionsTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        permissionsTitle.setTypeface(Fonts.sans(context, Typeface.BOLD));
        LinearLayout.LayoutParams permissionsTitleParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        permissionsTitleParams.topMargin = dp(22);
        content.addView(permissionsTitle, permissionsTitleParams);

        overlayButton = permissionButton();
        overlayButton.setOnClickListener(v -> openOverlaySettings());
        content.addView(overlayButton);

        notificationButton = permissionButton();
        notificationButton.setOnClickListener(v -> openNotificationSettings());
        content.addView(notificationButton);

        batteryButton = permissionButton();
        batteryButton.setOnClickListener(v -> openBatterySettings());
        content.addView(batteryButton);

        TextView hint = new TextView(context);
        hint.setText(
            "This menu floats over other apps. Drag the grip or title to move it, "
                + "drag the ◢ corner to resize, or tap outside to hide it. "
                + "Tap ‹ to hide it to ☰; tap ☰ to reopen. "
                + "Codes appear as overlays after you select modes."
        );
        hint.setTextColor(MUTED);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        hint.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        hintParams.topMargin = dp(16);
        content.addView(hint, hintParams);

        Button closeButton = actionButton("Close app", 0xFFC0392B, 0xFFFFFFFF);
        closeButton.setOnClickListener(v -> closeApp());
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        closeParams.topMargin = dp(16);
        content.addView(closeButton, closeParams);

        refreshModes();
        refreshStatus();
        refreshPermissions();

        resizeGrip = new TextView(context);
        resizeGrip.setText("◢");
        resizeGrip.setTextColor(MUTED);
        resizeGrip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        resizeGrip.setGravity(Gravity.CENTER);
        resizeGrip.setContentDescription("Resize tracker menu");
        resizeGrip.setBackground(rounded(0xCC3A3D43, dp(8)));
        resizeGrip.setElevation(dp(14));
        FrameLayout.LayoutParams resizeParams = new FrameLayout.LayoutParams(
            dp(36),
            dp(36),
            Gravity.BOTTOM | Gravity.END
        );
        resizeParams.setMargins(0, 0, dp(4), dp(4));
        root.addView(resizeGrip, resizeParams);
    }

    private void tick() {
        if (!attached) {
            return;
        }
        refreshAccent();
        refreshModes();
        refreshStatus();
        refreshPermissions();
        refreshServerButtons();
        main.postDelayed(ticker, 1000);
    }

    private void refreshAccent() {
        int now = AppSettings.accent(context);
        if (now == lastAccent) {
            return;
        }
        lastAccent = now;
        accent = now;
        titleView.setTextColor(accent);
        authorView.setTextColor(accent);
        hideButton.setTextColor(accent);
        codesButton.setTextColor(accent);
        handleButton.setTextColor(AppSettings.textOn(accent));
        handleButton.setBackground(rounded(accent, dp(12)));
        refreshModes();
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
    }

    private void refreshPermissions() {
        if (overlayButton == null) {
            return;
        }
        boolean overlay = Settings.canDrawOverlays(context);
        overlayButton.setVisibility(overlay ? View.GONE : View.VISIBLE);
        if (!overlay) {
            overlayButton.setEnabled(true);
            overlayButton.setText("Allow overlay");
        }

        boolean notifications = Build.VERSION.SDK_INT < 33
            || context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
        notificationButton.setVisibility(notifications ? View.GONE : View.VISIBLE);
        if (!notifications) {
            notificationButton.setEnabled(true);
            notificationButton.setText("Allow notifications");
        }

        PowerManager power = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        boolean battery = power != null && power.isIgnoringBatteryOptimizations(context.getPackageName());
        batteryButton.setVisibility(battery ? View.GONE : View.VISIBLE);
        if (!battery) {
            batteryButton.setEnabled(true);
            batteryButton.setText("Ignore battery optimizations");
        }

        if (permissionsTitle != null) {
            permissionsTitle.setVisibility(
                overlay && notifications && battery ? View.GONE : View.VISIBLE
            );
        }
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
        if (TrackerService.selectedIds.isEmpty()) {
            TrackerStatus.status = "No modes selected";
            TrackerStatus.details = "select one or more modes";
        } else {
            TrackerStatus.status = "Starting…";
            TrackerStatus.details = "";
        }
        refreshModes();
        refreshStatus();
    }

    private void chooseServer(String id) {
        if (id.equals(AppSettings.server(context))) {
            return;
        }
        AppSettings.setServer(context, id);
        TrackerStore.getInstance(context).resetForServer();
        serverLabel.setText("server " + AppSettings.serverLabel(context) + " · v" + versionName());
        refreshServerButtons();
        refreshStatus();
        TrackerStatus.status = "Switched to " + AppSettings.serverLabel(context);
        TrackerStatus.details = "";
    }

    private void refreshServerButtons() {
        String current = AppSettings.server(context);
        for (int index = 0; index < AppSettings.SERVER_IDS.length; index++) {
            String id = AppSettings.SERVER_IDS[index];
            Button button = serverButtons.get(id);
            if (button == null) {
                continue;
            }
            boolean selected = id.equals(current);
            button.setTextColor(selected ? AppSettings.textOn(accent) : FG);
            button.setBackground(rounded(selected ? accent : PANEL, dp(12)));
        }
    }

    private void closeApp() {
        synchronized (TrackerService.selectedIds) {
            TrackerService.selectedIds.clear();
        }
        try {
            context.stopService(new Intent(context, TrackerService.class));
        } catch (Exception ignored) {
        }
    }

    private void fitWindowToScreen() {
        if (params == null) {
            return;
        }
        if (menuHidden) {
            params.width = WindowManager.LayoutParams.WRAP_CONTENT;
            params.height = WindowManager.LayoutParams.WRAP_CONTENT;
            return;
        }
        int screenWidth = screenWidthPx();
        int screenHeight = screenHeightPx();
        int minWidth = Math.min(dp(200), screenWidth);
        int minHeight = Math.min(dp(160), screenHeight);
        menuWidthPx = Math.max(minWidth, Math.min(menuWidthPx, screenWidth));
        menuHeightPx = Math.max(minHeight, Math.min(menuHeightPx, screenHeight));
        params.width = menuWidthPx;
        params.height = menuHeightPx;
        params.x = clamp(params.x, 0, Math.max(0, screenWidth - menuWidthPx));
        params.y = clamp(params.y, 0, Math.max(0, screenHeight - menuHeightPx));
    }

    private void hideMenu() {
        if (menuHidden) {
            return;
        }
        menuHidden = true;
        menuPanel.setVisibility(View.GONE);
        resizeGrip.setVisibility(View.GONE);
        handleButton.setVisibility(View.VISIBLE);
        if (params != null) {
            params.width = WindowManager.LayoutParams.WRAP_CONTENT;
            params.height = WindowManager.LayoutParams.WRAP_CONTENT;
            try {
                windowManager.updateViewLayout(root, params);
            } catch (Exception ignored) {
            }
        }
    }

    private void showMenu() {
        if (!menuHidden) {
            return;
        }
        menuHidden = false;
        menuPanel.setVisibility(View.VISIBLE);
        resizeGrip.setVisibility(View.VISIBLE);
        handleButton.setVisibility(View.GONE);
        if (params != null) {
            fitWindowToScreen();
            try {
                windowManager.updateViewLayout(root, params);
            } catch (Exception ignored) {
            }
        }
    }

    private void openCodes() {
        try {
            Intent intent = new Intent(context, CodesActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception exception) {
            toast("Could not open codes list");
        }
    }

    private void openAccent() {
        try {
            Intent intent = new Intent(context, AccentActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception exception) {
            toast("Could not open accent picker");
        }
    }

    private void openOverlaySettings() {
        try {
            Intent intent = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + context.getPackageName())
            );
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception ignored) {
        }
    }

    private void openNotificationSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.getPackageName())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception exception) {
            toast("Open Settings > Apps > PetitTracker > Notifications");
        }
    }

    private void openBatterySettings() {
        try {
            Intent intent = new Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + context.getPackageName())
            );
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception exception) {
            try {
                Intent fallback = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(fallback);
            } catch (Exception ignored) {
                toast("Open Settings > Apps > PetitTracker > Battery");
            }
        }
    }

    private void setupDrag(View view, boolean clickWhenTap) {
        final int slop = ViewConfiguration.get(context).getScaledTouchSlop();
        view.setOnTouchListener(new View.OnTouchListener() {
            private float downRawX;
            private float downRawY;
            private int startX;
            private int startY;
            private boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        startX = params == null ? 0 : params.x;
                        startY = params == null ? 0 : params.y;
                        moved = false;
                        ViewParent parent = v.getParent();
                        if (parent != null) {
                            parent.requestDisallowInterceptTouchEvent(true);
                        }
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (params == null) {
                            return true;
                        }
                        int dx = Math.round(event.getRawX() - downRawX);
                        int dy = Math.round(event.getRawY() - downRawY);
                        if (!moved
                            && (Math.abs(dx) > slop || Math.abs(dy) > slop)) {
                            moved = true;
                        }
                        if (moved) {
                            int width = root.getWidth() > 0 ? root.getWidth() : menuWidthPx;
                            int height = root.getHeight() > 0 ? root.getHeight() : dp(44);
                            int maxX = Math.max(0, screenWidthPx() - width);
                            int maxY = Math.max(0, screenHeightPx() - height);
                            params.x = clamp(startX + dx, 0, maxX);
                            params.y = clamp(startY + dy, 0, maxY);
                            try {
                                windowManager.updateViewLayout(root, params);
                            } catch (Exception ignored) {
                            }
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        ViewParent doneParent = v.getParent();
                        if (doneParent != null) {
                            doneParent.requestDisallowInterceptTouchEvent(false);
                        }
                        if (!moved && clickWhenTap) {
                            v.performClick();
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private Button actionButton(String label, int background, int foreground) {
        Button button = new Button(context);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        button.setTextColor(foreground);
        button.setTypeface(Fonts.sans(context, Typeface.BOLD));
        button.setBackground(rounded(background, dp(12)));
        return button;
    }

    private Button permissionButton() {
        Button button = new Button(context);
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

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(radius);
        return background;
    }

    private String versionName() {
        try {
            return context.getPackageManager()
                .getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (Exception exception) {
            return "?";
        }
    }

    private int statusBarHeight() {
        int resource = context.getResources().getIdentifier(
            "status_bar_height",
            "dimen",
            "android"
        );
        return resource > 0 ? context.getResources().getDimensionPixelSize(resource) : 0;
    }

    private int screenWidthPx() {
        return OverlayGestures.screenSize(context)[0];
    }

    private int screenHeightPx() {
        return OverlayGestures.screenSize(context)[1];
    }

    private void toast(String message) {
        try {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
        } catch (Exception ignored) {
        }
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
