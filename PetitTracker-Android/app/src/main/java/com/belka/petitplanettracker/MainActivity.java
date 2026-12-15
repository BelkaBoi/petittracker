package com.belka.petitplanettracker;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public final class MainActivity extends Activity {
    private static final int BG = 0xFF1E1F22;
    private static final int PANEL = 0xFF2B2D31;
    private static final int BUTTON = 0xFF3A3D43;
    private static final int FG = 0xFFF2F3F5;
    private static final int MUTED = 0xFFA9ADB5;
    private static final int REQUEST_NOTIFICATIONS = 21;

    private int accent;
    private Button overlayButton;
    private Button notificationButton;
    private Button batteryButton;
    private Button installButton;
    private Button startButton;
    private Button serverButton;
    private Button accentButton;
    private boolean notificationAsked;
    private boolean launched;
    private boolean launchCheckDone;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        accent = AppSettings.accent(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        setContentView(buildIntro());
        refreshPermissions();
    }

    @Override
    protected void onResume() {
        super.onResume();
        UpdateManager.setForegroundActivity(this);
        if (!launchCheckDone) {
            launchCheckDone = true;
            UpdateManager.checkNow(this);
        }
        UpdateManager.installIfReady(this);
        int currentAccent = AppSettings.accent(this);
        if (currentAccent != accent) {
            accent = currentAccent;
            setContentView(buildIntro());
        }
        refreshPermissions();
        refreshServerButton();
        refreshAccentButton();
    }

    @Override
    protected void onPause() {
        UpdateManager.clearForegroundActivity(this);
        super.onPause();
    }

    private ScrollView buildIntro() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), statusBarHeight() + dp(18), dp(18), dp(30));
        scroll.addView(box, new ScrollView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        TextView title = new TextView(this);
        title.setText("PetitTracker");
        title.setTextColor(accent);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        title.setTypeface(Fonts.sans(this, Typeface.BOLD));
        box.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("gameta.gg offers tracker for Petit Planet");
        subtitle.setTextColor(FG);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        subtitle.setTypeface(Fonts.sans(this, Typeface.BOLD));
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        subtitleParams.topMargin = dp(4);
        box.addView(subtitle, subtitleParams);

        TextView intro = new TextView(this);
        intro.setText(
            "PetitTracker watches the public EU, Asia, US and TW/HK/MO offers feeds every 5 seconds and shows "
                + "Star Code cards over your game. It also keeps today's Kept/Banned list "
                + "and a movable menu overlay. No account or login is needed."
        );
        intro.setTextColor(MUTED);
        intro.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        intro.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams introParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        introParams.topMargin = dp(10);
        introParams.bottomMargin = dp(18);
        box.addView(intro, introParams);

        serverButton = new Button(this);
        serverButton.setAllCaps(false);
        serverButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        serverButton.setTypeface(Fonts.sans(this, Typeface.BOLD));
        serverButton.setPadding(dp(14), dp(11), dp(14), dp(11));
        serverButton.setOnClickListener(v -> showServerDialog());
        LinearLayout.LayoutParams serverParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        serverParams.bottomMargin = dp(8);
        box.addView(serverButton, serverParams);
        refreshServerButton();

        accentButton = new Button(this);
        accentButton.setAllCaps(false);
        accentButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        accentButton.setTypeface(Fonts.sans(this, Typeface.BOLD));
        accentButton.setPadding(dp(14), dp(11), dp(14), dp(11));
        accentButton.setOnClickListener(v -> openAccentPicker());
        LinearLayout.LayoutParams accentParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        accentParams.bottomMargin = dp(18);
        box.addView(accentButton, accentParams);
        refreshAccentButton();

        TextView permTitle = new TextView(this);
        permTitle.setText("Permissions");
        permTitle.setTextColor(FG);
        permTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        permTitle.setTypeface(Fonts.sans(this, Typeface.BOLD));
        LinearLayout.LayoutParams permTitleParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        permTitleParams.bottomMargin = dp(8);
        box.addView(permTitle, permTitleParams);

        overlayButton = addPermissionCard(
            box,
            "Display over other apps (required)",
            "Shows the floating menu and the Star Code popups on top of the game and other apps.",
            "Allow overlay",
            true,
            v -> openOverlaySettings()
        );

        notificationButton = addPermissionCard(
            box,
            "Notifications",
            "Shows the ongoing tracker notification and the code alerts when overlays are not available.",
            "Allow notifications",
            false,
            v -> requestNotifications()
        );

        batteryButton = addPermissionCard(
            box,
            "Background activity (recommended)",
            "Stops Android from pausing the 5-second poll when you switch to the game.",
            "Allow background activity",
            false,
            v -> openBatterySettings()
        );

        installButton = addPermissionCard(
            box,
            "Install updates (optional)",
            "Lets PetitTracker install new APK updates downloaded from GitHub Releases.",
            "Allow app installs",
            false,
            v -> openInstallSettings()
        );

        addRestrictedSettingsCard(box);

        startButton = new Button(this);
        startButton.setAllCaps(false);
        startButton.setText("Start tracker");
        startButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        startButton.setTextColor(AppSettings.textOn(accent));
        startButton.setTypeface(Fonts.sans(this, Typeface.BOLD));
        startButton.setPadding(dp(12), dp(12), dp(12), dp(12));
        startButton.setBackground(rounded(accent, dp(14)));
        startButton.setOnClickListener(v -> onStartClicked());
        LinearLayout.LayoutParams startParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        startParams.topMargin = dp(18);
        box.addView(startButton, startParams);

        TextView hint = new TextView(this);
        hint.setText(
            "After you start, the menu appears in the top-left corner. Drag its grip or "
                + "title to move it; tap ‹ to hide it and ☰ to reopen it."
        );
        hint.setTextColor(MUTED);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hint.setGravity(Gravity.CENTER);
        hint.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        hintParams.topMargin = dp(10);
        box.addView(hint, hintParams);

        TextView author = new TextView(this);
        author.setText(R.string.author_label);
        author.setTextColor(accent);
        author.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        author.setGravity(Gravity.CENTER);
        author.setPadding(0, dp(20), 0, 0);
        author.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.author_url))));
            } catch (Exception ignored) {
            }
        });
        box.addView(author);

        return scroll;
    }

    private Button addPermissionCard(
        LinearLayout parent,
        String titleText,
        String bodyText,
        String actionText,
        boolean primary,
        android.view.View.OnClickListener onClick
    ) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(PANEL, dp(14)));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        cardParams.bottomMargin = dp(10);

        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextColor(FG);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        title.setTypeface(Fonts.sans(this, Typeface.BOLD));
        card.addView(title);

        TextView body = new TextView(this);
        body.setText(bodyText);
        body.setTextColor(MUTED);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        body.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        bodyParams.topMargin = dp(3);
        card.addView(body, bodyParams);

        Button action = new Button(this);
        action.setAllCaps(false);
        action.setText(actionText);
        action.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        action.setTypeface(Fonts.sans(this, Typeface.BOLD));
        action.setTextColor(primary ? AppSettings.textOn(accent) : FG);
        action.setBackground(rounded(primary ? accent : BUTTON, dp(10)));
        action.setPadding(dp(10), dp(6), dp(10), dp(6));
        action.setOnClickListener(onClick);
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        actionParams.topMargin = dp(10);
        card.addView(action, actionParams);

        parent.addView(card, cardParams);
        return action;
    }

    private void addRestrictedSettingsCard(LinearLayout parent) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(PANEL, dp(14)));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        cardParams.bottomMargin = dp(4);

        TextView title = new TextView(this);
        title.setText("Permission won't turn on?");
        title.setTextColor(accent);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        title.setTypeface(Fonts.sans(this, Typeface.BOLD));
        card.addView(title);

        TextView body = new TextView(this);
        body.setText(
            "Android can block permissions for apps installed outside a store and show "
                + "\"Restricted setting\". If a switch is greyed out:\n\n"
                + "1. Open Settings → Apps → PetitTracker (or App info).\n"
                + "2. Tap ⋮ in the top-right corner.\n"
                + "3. Tap Allow restricted settings (confirm with your screen lock if asked).\n"
                + "4. Return here and turn the permission on again.\n\n"
                + "On OnePlus / OxygenOS the path may be: Settings → Apps → App management → "
                + "PetitTracker → ⋮ → Allow restricted settings."
        );
        body.setTextColor(MUTED);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        body.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        bodyParams.topMargin = dp(4);
        card.addView(body, bodyParams);

        Button appInfo = new Button(this);
        appInfo.setAllCaps(false);
        appInfo.setText("Open App info");
        appInfo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        appInfo.setTypeface(Fonts.sans(this, Typeface.BOLD));
        appInfo.setTextColor(FG);
        appInfo.setBackground(rounded(BUTTON, dp(10)));
        appInfo.setPadding(dp(10), dp(6), dp(10), dp(6));
        appInfo.setOnClickListener(v -> openAppInfo());
        LinearLayout.LayoutParams appInfoParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        appInfoParams.topMargin = dp(10);
        card.addView(appInfo, appInfoParams);

        Button tutorial = new Button(this);
        tutorial.setAllCaps(false);
        tutorial.setText("Watch tutorial");
        tutorial.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tutorial.setTypeface(Fonts.sans(this, Typeface.BOLD));
        tutorial.setTextColor(AppSettings.textOn(accent));
        tutorial.setBackground(rounded(accent, dp(10)));
        tutorial.setPadding(dp(10), dp(6), dp(10), dp(6));
        tutorial.setOnClickListener(v -> openTutorial());
        LinearLayout.LayoutParams tutorialParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        tutorialParams.topMargin = dp(8);
        card.addView(tutorial, tutorialParams);

        parent.addView(card, cardParams);
    }

    private void openTutorial() {
        try {
            startActivity(new Intent(this, TutorialActivity.class));
        } catch (Exception exception) {
            Toast.makeText(
                this,
                "Could not open tutorial",
                Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void refreshServerButton() {
        if (serverButton == null) {
            return;
        }
        serverButton.setText("Server: " + AppSettings.serverLabel(this));
        serverButton.setTextColor(accent);
        GradientDrawable background = new GradientDrawable();
        background.setColor(PANEL);
        background.setCornerRadius(dp(12));
        background.setStroke(dp(1), 0xFF3A3D43);
        serverButton.setBackground(background);
    }

    private void showServerDialog() {
        final String[] ids = AppSettings.SERVER_IDS;
        final String[] labels = AppSettings.SERVER_LABELS;
        String current = AppSettings.server(this);
        int checked = 0;
        for (int index = 0; index < ids.length; index++) {
            if (ids[index].equals(current)) {
                checked = index;
                break;
            }
        }
        new AlertDialog.Builder(this)
            .setTitle("Server")
            .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                String id = ids[which];
                if (!id.equals(AppSettings.server(this))) {
                    AppSettings.setServer(this, id);
                    TrackerStore.getInstance(this).resetForServer();
                    refreshServerButton();
                    if (TrackerService.isRunning) {
                        TrackerStatus.status = "Switched to " + labels[which];
                        TrackerStatus.details = "";
                    }
                    Toast.makeText(
                        this,
                        "Server set to " + labels[which],
                        Toast.LENGTH_SHORT
                    ).show();
                }
                dialog.dismiss();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void refreshAccentButton() {
        if (accentButton == null) {
            return;
        }
        accentButton.setText("Accent color: " + AppSettings.hex(accent));
        accentButton.setTextColor(accent);
        GradientDrawable background = new GradientDrawable();
        background.setColor(PANEL);
        background.setCornerRadius(dp(12));
        background.setStroke(dp(1), 0xFF3A3D43);
        accentButton.setBackground(background);
    }

    private void openAccentPicker() {
        try {
            startActivity(new Intent(this, AccentActivity.class));
        } catch (Exception exception) {
            Toast.makeText(this, "Could not open accent picker", Toast.LENGTH_SHORT).show();
        }
    }

    private void refreshPermissions() {
        if (overlayButton == null) {
            return;
        }
        boolean overlay = Settings.canDrawOverlays(this);
        stylePermissionButton(overlayButton, overlay, "Allow overlay", "Overlay allowed", true);

        boolean notifications = notificationsGranted();
        stylePermissionButton(
            notificationButton,
            notifications,
            notificationAsked ? "Open notification settings" : "Allow notifications",
            "Notifications allowed",
            false
        );

        PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
        boolean battery = power != null && power.isIgnoringBatteryOptimizations(getPackageName());
        stylePermissionButton(
            batteryButton,
            battery,
            "Allow background activity",
            "Background activity allowed",
            false
        );

        boolean installs;
        try {
            installs = getPackageManager().canRequestPackageInstalls();
        } catch (Exception exception) {
            installs = true;
        }
        stylePermissionButton(installButton, installs, "Allow app installs", "App installs allowed", false);

        startButton.setText(overlay ? "Start tracker" : "Allow overlay to start");
    }

    private void stylePermissionButton(
        Button button,
        boolean granted,
        String grantText,
        String grantedText,
        boolean primary
    ) {
        if (button == null) {
            return;
        }
        if (granted) {
            button.setEnabled(false);
            button.setText(grantedText);
            button.setTextColor(MUTED);
            button.setBackground(rounded(BUTTON, dp(10)));
            button.setAlpha(0.75f);
        } else {
            button.setEnabled(true);
            button.setText(grantText);
            button.setAlpha(1f);
            button.setTextColor(primary ? AppSettings.textOn(accent) : FG);
            button.setBackground(rounded(primary ? accent : BUTTON, dp(10)));
        }
    }

    private boolean notificationsGranted() {
        return Build.VERSION.SDK_INT < 33
            || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestNotifications() {
        if (notificationsGranted()) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && !notificationAsked) {
            notificationAsked = true;
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
        } else {
            openNotificationSettings();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        refreshPermissions();
    }

    private void onStartClicked() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Allow \"Display over other apps\" first", Toast.LENGTH_SHORT).show();
            openOverlaySettings();
            return;
        }
        if (launched) {
            return;
        }
        launched = true;
        Intent intent = new Intent(this, TrackerService.class);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
        finish();
    }

    private void openOverlaySettings() {
        try {
            startActivity(new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())
            ));
        } catch (Exception exception) {
            Toast.makeText(
                this,
                "Open Settings > Apps > PetitTracker > Display over other apps",
                Toast.LENGTH_LONG
            ).show();
        }
    }

    private void openNotificationSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        } catch (Exception exception) {
            Toast.makeText(
                this,
                "Open Settings > Apps > PetitTracker > Notifications",
                Toast.LENGTH_LONG
            ).show();
        }
    }

    private void openBatterySettings() {
        try {
            startActivity(new Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + getPackageName())
            ));
        } catch (Exception exception) {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored) {
                Toast.makeText(
                    this,
                    "Open Settings > Apps > PetitTracker > Battery > Unrestricted",
                    Toast.LENGTH_LONG
                ).show();
            }
        }
    }

    private void openInstallSettings() {
        try {
            startActivity(new Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + getPackageName())
            ));
        } catch (Exception exception) {
            Toast.makeText(
                this,
                "Open Settings > Apps > PetitTracker > Install unknown apps",
                Toast.LENGTH_LONG
            ).show();
        }
    }

    private void openAppInfo() {
        try {
            startActivity(new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getPackageName())
            ));
        } catch (Exception exception) {
            Toast.makeText(
                this,
                "Open Settings > Apps > PetitTracker",
                Toast.LENGTH_LONG
            ).show();
        }
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(radius);
        return background;
    }

    private int statusBarHeight() {
        int resource = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return resource > 0 ? getResources().getDimensionPixelSize(resource) : 0;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
