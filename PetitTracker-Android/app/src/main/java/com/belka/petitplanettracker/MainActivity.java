package com.belka.petitplanettracker;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class MainActivity extends Activity {
    private static final int BG = 0xFF1E1F22;
    private static final int PANEL = 0xFF2B2D31;
    private static final int FG = 0xFFF2F3F5;
    private static final int MUTED = 0xFFA9ADB5;

    private int accent;
    private boolean contentSet;
    private boolean launched;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        accent = AppSettings.accent(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
    }

    @Override
    protected void onResume() {
        super.onResume();
        UpdateManager.setForegroundActivity(this);
        if (!Settings.canDrawOverlays(this)) {
            showOnboarding();
            return;
        }
        if (UpdateManager.installIfReady(this)) {
            if (!contentSet) {
                setContentView(buildStatusScreen("Finishing update…"));
            }
            return;
        }
        launchTracker();
    }

    private void showOnboarding() {
        if (!contentSet) {
            setContentView(buildOnboarding());
        }
    }

    private void launchTracker() {
        if (launched) {
            return;
        }
        launched = true;
        startTrackerService();
        finish();
    }

    private FrameLayout buildOnboarding() {
        contentSet = true;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        root.setPadding(dp(24), statusBarHeight(), dp(24), dp(24));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams boxParams = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        );
        root.addView(box, boxParams);

        TextView title = new TextView(this);
        title.setText("PetitTracker");
        title.setTextColor(accent);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        box.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("The main menu is a floating overlay.");
        subtitle.setTextColor(FG);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        subtitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        subtitleParams.topMargin = dp(10);
        box.addView(subtitle, subtitleParams);

        TextView text = new TextView(this);
        text.setText(
            "Grant overlay permission to show the movable menu over other apps.\n\n"
                + "The menu starts in the top-left corner. Drag the grip or title to move it. "
                + "Tap ‹ to hide it; tap ☰ to reopen it."
        );
        text.setTextColor(MUTED);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        text.setGravity(Gravity.CENTER);
        text.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        textParams.topMargin = dp(18);
        box.addView(text, textParams);

        Button grant = new Button(this);
        grant.setText("Grant overlay permission");
        grant.setAllCaps(false);
        grant.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        grant.setTextColor(AppSettings.textOn(accent));
        grant.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        grant.setBackground(rounded(accent, dp(12)));
        grant.setOnClickListener(v -> openOverlaySettings());
        LinearLayout.LayoutParams grantParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        grantParams.topMargin = dp(28);
        box.addView(grant, grantParams);

        Button notifications = new Button(this);
        notifications.setText("Allow notifications");
        notifications.setAllCaps(false);
        notifications.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        notifications.setTextColor(FG);
        notifications.setBackground(rounded(PANEL, dp(12)));
        notifications.setOnClickListener(v -> openNotificationSettings());
        LinearLayout.LayoutParams notificationsParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        notificationsParams.topMargin = dp(10);
        box.addView(notifications, notificationsParams);

        TextView author = new TextView(this);
        author.setText(R.string.author_label);
        author.setTextColor(accent);
        author.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        author.setGravity(Gravity.CENTER);
        author.setPadding(0, dp(22), 0, 0);
        author.setOnClickListener(v -> {
            try {
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.author_url)));
                startActivity(intent);
            } catch (Exception ignored) {
            }
        });
        box.addView(author);

        return root;
    }

    private FrameLayout buildStatusScreen(String message) {
        contentSet = true;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        TextView text = new TextView(this);
        text.setText(message);
        text.setTextColor(FG);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        text.setGravity(Gravity.CENTER);
        root.addView(text, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ));
        return root;
    }

    private void startTrackerService() {
        Intent intent = new Intent(this, TrackerService.class);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
    }

    private void openOverlaySettings() {
        try {
            Intent intent = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())
            );
            startActivity(intent);
        } catch (Exception exception) {
            android.widget.Toast.makeText(
                this,
                "Open Settings > Apps > PetitTracker > Display over other apps",
                android.widget.Toast.LENGTH_LONG
            ).show();
        }
    }

    private void openNotificationSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(intent);
        } catch (Exception exception) {
            android.widget.Toast.makeText(
                this,
                "Open Settings > Apps > PetitTracker > Notifications",
                android.widget.Toast.LENGTH_LONG
            ).show();
        }
    }

    @Override
    protected void onPause() {
        UpdateManager.clearForegroundActivity(this);
        super.onPause();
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
