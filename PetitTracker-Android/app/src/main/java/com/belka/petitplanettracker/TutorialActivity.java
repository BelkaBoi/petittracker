package com.belka.petitplanettracker;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public final class TutorialActivity extends Activity {
    private static final int BG = 0xFF1E1F22;
    private static final int PANEL = 0xFF2B2D31;
    private static final int FG = 0xFFF2F3F5;
    private static final String VIDEO_ID = "CNfa3GF1Oxo";
    private static final String WATCH_URL = "https://www.youtube.com/watch?v=" + VIDEO_ID;
    private static final String ORIGIN = "https://com.belka.petitplanettracker/";

    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(12), statusBarHeight() + dp(10), dp(12), dp(12));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText("Restricted settings tutorial");
        title.setTextColor(AppSettings.accent(this));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        title.setTypeface(Fonts.sans(this, Typeface.BOLD));
        title.setLayoutParams(new LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        ));
        top.addView(title);

        Button open = new Button(this);
        open.setText("YouTube");
        open.setAllCaps(false);
        open.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        open.setTextColor(FG);
        GradientDrawable openBackground = new GradientDrawable();
        openBackground.setColor(PANEL);
        openBackground.setCornerRadius(dp(10));
        open.setBackground(openBackground);
        open.setPadding(dp(14), dp(4), dp(14), dp(4));
        open.setOnClickListener(v -> openOnYouTube());
        LinearLayout.LayoutParams openParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        openParams.rightMargin = dp(8);
        top.addView(open, openParams);

        Button close = new Button(this);
        close.setText("Close");
        close.setAllCaps(false);
        close.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        close.setTextColor(FG);
        GradientDrawable closeBackground = new GradientDrawable();
        closeBackground.setColor(PANEL);
        closeBackground.setCornerRadius(dp(10));
        close.setBackground(closeBackground);
        close.setPadding(dp(14), dp(4), dp(14), dp(4));
        close.setOnClickListener(v -> finish());
        top.addView(close);
        root.addView(top);

        webView = new WebView(this);
        webView.setBackgroundColor(0xFF000000);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setMediaPlaybackRequiresUserGesture(false);
        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient());
        LinearLayout.LayoutParams webParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        );
        webParams.topMargin = dp(8);
        root.addView(webView, webParams);

        // YouTube rejects embeds when the embedding page pretends to be youtube.com
        // (Error 152-4). Use the app ID as the page origin instead.
        String html =
            "<!doctype html><html><head>"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<meta name=\"referrer\" content=\"strict-origin-when-cross-origin\">"
                + "<style>html,body{margin:0;padding:0;height:100%;background:#000;}"
                + "iframe{width:100%;height:100%;border:0;}</style></head><body>"
                + "<iframe src=\"https://www.youtube.com/embed/" + VIDEO_ID
                + "?playsinline=1&autoplay=1&rel=0&modestbranding=1\" title=\"Restricted settings tutorial\" "
                + "allow=\"autoplay; encrypted-media; picture-in-picture\" "
                + "allowfullscreen></iframe></body></html>";
        webView.loadDataWithBaseURL(ORIGIN, html, "text/html", "utf-8", null);
        setContentView(root);
    }

    private void openOnYouTube() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(WATCH_URL)));
        } catch (Exception exception) {
            Toast.makeText(
                this,
                "Open YouTube and search: PetitTracker Android Tutorial",
                Toast.LENGTH_LONG
            ).show();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    private int statusBarHeight() {
        int resource = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return resource > 0 ? getResources().getDimensionPixelSize(resource) : 0;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
