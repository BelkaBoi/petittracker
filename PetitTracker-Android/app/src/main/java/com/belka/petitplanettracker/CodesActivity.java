package com.belka.petitplanettracker;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class CodesActivity extends Activity {
    private static final int BG = 0xFF1E1F22;
    private static final int PANEL = 0xFF2B2D31;
    private static final int FG = 0xFFF2F3F5;
    private static final int MUTED = 0xFFA9ADB5;
    private static final int DANGER = 0xFFFF8A80;
    private static final int DANGER_BG = 0xFFC0392B;

    private TrackerStore store;
    private int accent;
    private int tab = 0;
    private int filterId = -1;
    private int lastRevision = -1;
    private LinearLayout listContainer;
    private Button keptTab;
    private Button bannedTab;
    private final java.util.Map<Integer, Button> filterButtons = new java.util.HashMap<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = this::tick;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        accent = AppSettings.accent(this);
        store = TrackerStore.getInstance(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(0, statusBarHeight(), 0, 0);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(10), dp(10), dp(10), dp(4));
        Button back = new Button(this);
        back.setText("‹");
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        back.setTextColor(accent);
        back.setAllCaps(false);
        back.setBackgroundColor(Color.TRANSPARENT);
        back.setPadding(0, 0, 0, 0);
        back.setMinimumWidth(dp(40));
        back.setOnClickListener(v -> finish());
        top.addView(back);
        TextView title = new TextView(this);
        title.setText("Codes · PetitTracker");
        title.setTextColor(accent);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleParams.leftMargin = dp(4);
        top.addView(title, titleParams);
        root.addView(top);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(dp(16), dp(6), dp(16), dp(4));
        keptTab = tabButton();
        keptTab.setOnClickListener(v -> {
            tab = 0;
            refresh(true);
        });
        bannedTab = tabButton();
        bannedTab.setOnClickListener(v -> {
            tab = 1;
            refresh(true);
        });
        tabs.addView(keptTab);
        tabs.addView(bannedTab);
        root.addView(tabs);

        HorizontalScrollView filterScroll = new HorizontalScrollView(this);
        filterScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout filters = new LinearLayout(this);
        filters.setOrientation(LinearLayout.HORIZONTAL);
        filters.setPadding(dp(16), dp(4), dp(16), dp(6));
        addFilterButton(filters, -1, "All items");
        for (Item item : Item.ALL) {
            addFilterButton(filters, item.id, item.name);
        }
        filterScroll.addView(filters);
        root.addView(filterScroll);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listContainer.setPadding(dp(8), dp(4), dp(8), dp(24));
        scroll.addView(listContainer, new ScrollView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        root.addView(scroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        ));

        setContentView(root);
        refresh(true);
    }

    private void addFilterButton(LinearLayout parent, int itemId, String label) {
        Button button = tabButton();
        button.setText(label);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        button.setPadding(dp(10), dp(5), dp(10), dp(5));
        button.setOnClickListener(v -> {
            filterId = itemId;
            refresh(true);
        });
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) button.getLayoutParams();
        if (params != null) {
            params.rightMargin = dp(6);
        }
        parent.addView(button);
        filterButtons.put(itemId, button);
    }

    private Button tabButton() {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setTextColor(FG);
        GradientDrawable background = new GradientDrawable();
        background.setColor(PANEL);
        background.setCornerRadius(dp(10));
        button.setBackground(background);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.rightMargin = dp(6);
        button.setLayoutParams(params);
        return button;
    }

    @Override
    protected void onResume() {
        super.onResume();
        MenuOverlay.setSuppressedForCodes(true);
        accent = AppSettings.accent(this);
        lastRevision = -1;
        refresh(true);
        handler.removeCallbacks(ticker);
        handler.postDelayed(ticker, 1000);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(ticker);
        MenuOverlay.setSuppressedForCodes(false);
        super.onPause();
    }

    private void tick() {
        if (store.getRevision() != lastRevision) {
            refresh(false);
        }
        handler.postDelayed(ticker, 1000);
    }

    private void refresh(boolean force) {
        store.midnightCheck();
        List<TrackerStore.HistoryEntry> snapshot = store.getHistory();
        int kept = 0;
        int banned = 0;
        for (TrackerStore.HistoryEntry entry : snapshot) {
            if (entry.banned) {
                banned++;
            } else {
                kept++;
            }
        }
        styleTab(keptTab, "Kept (" + kept + ")", tab == 0);
        styleTab(bannedTab, "Banned (" + banned + ")", tab == 1);
        for (java.util.Map.Entry<Integer, Button> item : filterButtons.entrySet()) {
            styleFilter(item.getValue(), item.getKey() == filterId);
        }
        if (!force && store.getRevision() == lastRevision) {
            return;
        }
        lastRevision = store.getRevision();
        listContainer.removeAllViews();
        List<TrackerStore.HistoryEntry> rows = new ArrayList<>();
        for (TrackerStore.HistoryEntry entry : snapshot) {
            if (entry.banned != (tab == 1)) {
                continue;
            }
            if (filterId != -1 && entry.itemId != filterId) {
                continue;
            }
            rows.add(entry);
        }
        rows.sort((left, right) -> {
            int compared = Long.compare(right.statusAt, left.statusAt);
            if (compared != 0) {
                return compared;
            }
            return Long.compare(right.firstSeen, left.firstSeen);
        });
        if (rows.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No codes in this list yet today.");
            empty.setTextColor(MUTED);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(40), dp(16), dp(40));
            listContainer.addView(empty);
            return;
        }
        for (TrackerStore.HistoryEntry entry : rows) {
            addCard(entry);
        }
    }

    private void styleTab(Button button, String text, boolean active) {
        button.setText(text);
        button.setTextColor(active ? AppSettings.textOn(accent) : FG);
        GradientDrawable background = new GradientDrawable();
        background.setColor(active ? accent : PANEL);
        background.setCornerRadius(dp(10));
        button.setBackground(background);
    }

    private void styleFilter(Button button, boolean active) {
        button.setTextColor(active ? AppSettings.textOn(accent) : FG);
        GradientDrawable background = new GradientDrawable();
        background.setColor(active ? accent : PANEL);
        background.setCornerRadius(dp(10));
        button.setBackground(background);
    }

    private void addCard(TrackerStore.HistoryEntry entry) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable background = new GradientDrawable();
        background.setColor(PANEL);
        background.setCornerRadius(dp(14));
        background.setStroke(dp(1), 0xFF3A3D43);
        card.setBackground(background);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        cardParams.setMargins(dp(4), dp(5), dp(4), dp(5));
        card.setLayoutParams(cardParams);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        TextView name = new TextView(this);
        name.setText(entry.itemName);
        name.setTextColor(accent);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView status = new TextView(this);
        status.setText(entry.banned ? "Banned" : "Kept");
        status.setTextColor(entry.banned ? DANGER : MUTED);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        status.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.addView(status);
        card.addView(header);

        TextView planet = new TextView(this);
        planet.setText(entry.planet);
        planet.setTextColor(FG);
        planet.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        card.addView(planet);

        TextView code = new TextView(this);
        code.setText(entry.code);
        code.setTextColor(0xFFFFFFFF);
        code.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        code.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        card.addView(code);

        TextView info = new TextView(this);
        info.setText(infoLine(entry));
        info.setTextColor(MUTED);
        info.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        card.addView(info);

        TextView times = new TextView(this);
        times.setText(
            "Added " + formatTime(entry.firstSeen)
                + " · Last seen " + formatTime(entry.lastSeen)
                + " · Status " + formatTime(entry.statusAt)
        );
        times.setTextColor(MUTED);
        times.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        card.addView(times);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button action = new Button(this);
        action.setAllCaps(false);
        action.setText(entry.banned ? "Restore" : "Ban for today");
        action.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        action.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        int actionBackground = entry.banned ? accent : DANGER_BG;
        int foreground = entry.banned ? AppSettings.textOn(accent) : 0xFFFFFFFF;
        action.setTextColor(foreground);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(actionBackground);
        shape.setCornerRadius(dp(10));
        action.setBackground(shape);
        action.setPadding(dp(14), dp(4), dp(14), dp(4));
        action.setOnClickListener(v -> {
            if (entry.banned) {
                store.keep(entry.key);
                Toast.makeText(this, "Restored " + entry.code, Toast.LENGTH_SHORT).show();
            } else {
                store.ban(entry.key);
                Toast.makeText(this, "Banned " + entry.code + " for today", Toast.LENGTH_SHORT).show();
            }
            refresh(true);
        });
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        actionParams.topMargin = dp(6);
        actions.addView(action, actionParams);
        card.addView(actions);
        listContainer.addView(card);
    }

    private String infoLine(TrackerStore.HistoryEntry entry) {
        String amount = entry.amount >= 0 ? String.valueOf(entry.amount) : "—";
        String price = entry.price >= 0 ? entry.price + "/item" : "—/item";
        String text = "Amount: " + amount + " · Price: " + price;
        if (entry.amount > 0 && entry.price >= 0) {
            text += " · Total: " + (entry.amount * entry.price);
        }
        return text;
    }

    private String formatTime(long timestamp) {
        if (timestamp <= 0) {
            return "—";
        }
        return new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date(timestamp));
    }

    private int statusBarHeight() {
        int resource = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return resource > 0 ? getResources().getDimensionPixelSize(resource) : 0;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
