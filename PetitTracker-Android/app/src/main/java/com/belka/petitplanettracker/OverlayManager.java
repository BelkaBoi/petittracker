package com.belka.petitplanettracker;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

final class OverlayManager {
    private static final String LOG_TAG = "PetitTracker";
    private static final int PANEL = 0xFF2B2D31;
    private static final int STROKE = 0xFF3A3D43;
    private static final int FG = 0xFFF2F3F5;
    private static final int MUTED = 0xFFA9ADB5;

    private final Context context;
    private final TrackerStore store;
    private final Consumer<Rack> fallback;
    private final WindowManager windowManager;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ArrayDeque<Rack> queue = new ArrayDeque<>();
    private final Map<String, CardWindow> statusCards = new HashMap<>();
    private CardWindow checkWindow;

    private final int referenceWidth;
    private final int defaultWidth;
    private int alertWidth;
    private int alertHeight;
    private int statusWidth;
    private int statusHeight;
    private Rack current;
    private CardWindow currentWindow;

    OverlayManager(Context context, TrackerStore store, Consumer<Rack> fallback) {
        this.context = context;
        this.store = store;
        this.fallback = fallback;
        this.windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        int screen = OverlayGestures.screenSize(context)[0];
        int maxWidth = Math.max(dp(110), screen - dp(16));
        referenceWidth = Math.max(
            dp(180),
            Math.min(Math.min(dp(280), Math.round(screen * 0.76f)), maxWidth)
        );
        defaultWidth = Math.max(
            dp(110),
            Math.min(Math.round(referenceWidth * 0.5f), maxWidth)
        );
        alertWidth = defaultWidth;
        alertHeight = -1;
        statusWidth = defaultWidth;
        statusHeight = -1;
    }

    void enqueueAlert(Rack rack) {
        main.post(() -> {
            if (current != null) {
                queue.add(rack);
            } else {
                showAlert(rack);
            }
        });
    }

    private void showAlert(Rack rack) {
        int width = alertWidth;
        int height = alertHeight;
        int[] screen = screenSize();
        int x = Math.max(0, screen[0] - width - dp(10));
        int y = height > 0
            ? Math.max(dp(12), (screen[1] - height) / 2)
            : Math.max(dp(12), Math.round((screen[1] - dp(160)) / 2f));
        CardWindow window = createCard(rack, false, width, height, x, y);
        if (window == null) {
            fallback.accept(rack);
            if (!queue.isEmpty()) {
                showAlert(queue.poll());
            }
            return;
        }
        current = rack;
        currentWindow = window;
    }

    private void copyAndDismiss(Rack rack) {
        ClipboardManager clipboard =
            (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Star Code", rack.code));
        }
        dismiss(true);
    }

    private void closeAndKeep(Rack rack) {
        store.keep(rack.key);
        dismiss(false);
    }

    private void dismiss(boolean copied) {
        Rack rack = current;
        if (currentWindow != null) {
            removeViewSafe(currentWindow.root);
            currentWindow = null;
        }
        current = null;
        if (copied && rack != null) {
            addStatus(rack);
        }
        if (!queue.isEmpty()) {
            showAlert(queue.poll());
        }
    }

    private void addStatus(Rack rack) {
        removeStatus(rack.key);
        int width = statusWidth;
        int height = statusHeight;
        int[] screen = screenSize();
        int expectedHeight = height > 0 ? height : dp(92);
        int used = dp(10);
        for (CardWindow other : statusCards.values()) {
            int otherHeight = other.root.getHeight() > 0
                ? other.root.getHeight()
                : (other.params.height > 0 ? other.params.height : dp(84));
            used += otherHeight + dp(8);
        }
        int x = Math.max(0, screen[0] - width - dp(10));
        int y = Math.max(dp(10), screen[1] - used - expectedHeight);
        CardWindow window = createCard(rack, true, width, height, x, y);
        if (window == null) {
            fallback.accept(rack);
            return;
        }
        statusCards.put(rack.key, window);
    }

    private void removeStatus(String key) {
        CardWindow window = statusCards.remove(key);
        if (window != null) {
            removeViewSafe(window.root);
        }
    }

    private void removeViewSafe(View view) {
        try {
            windowManager.removeView(view);
        } catch (Exception ignored) {
        }
    }

    void removeAll() {
        main.post(() -> {
            queue.clear();
            current = null;
            if (currentWindow != null) {
                removeViewSafe(currentWindow.root);
                currentWindow = null;
            }
            if (checkWindow != null) {
                removeViewSafe(checkWindow.root);
                checkWindow = null;
            }
            for (CardWindow window : statusCards.values()) {
                removeViewSafe(window.root);
            }
            statusCards.clear();
        });
    }

    void showCheckRequired() {
        main.post(() -> {
            if (checkWindow != null) {
                return;
            }
            checkWindow = createCheckCard();
        });
    }

    void hideCheckRequired() {
        main.post(() -> {
            if (checkWindow != null) {
                removeViewSafe(checkWindow.root);
                checkWindow = null;
            }
        });
    }

    private void openBrowserCheck() {
        try {
            Intent intent = new Intent(context, CheckActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception exception) {
            Log.w(LOG_TAG, "browser check activity failed", exception);
        }
    }

    private CardWindow createCheckCard() {
        int accent = AppSettings.accent(context);
        int[] screen = screenSize();
        int width = Math.min(screen[0], Math.max(dp(150), Math.min(dp(280), screen[0] - dp(16))));
        int x = Math.max(0, screen[0] - width - dp(10));
        int y = Math.max(dp(12), Math.round((screen[1] - dp(150)) / 2f));
        FrameLayout root = new FrameLayout(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(10), dp(8), dp(10), dp(10));
        GradientDrawable background = new GradientDrawable();
        background.setColor(PANEL);
        background.setCornerRadius(dp(14));
        background.setStroke(dp(1), STROKE);
        content.setBackground(background);

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView dragGrip = text("⠿", 16, MUTED, false);
        dragGrip.setPadding(0, 0, dp(4), 0);
        dragGrip.setContentDescription("Drag popup");
        header.addView(dragGrip);
        TextView title = text("Browser check required", 14, accent, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        ));
        header.addView(title);
        content.addView(header);

        TextView info = text(
            "Site data is stale. Pass the check in the browser to resume alerts.",
            11,
            MUTED,
            false
        );
        content.addView(info);

        LinearLayout buttons = new LinearLayout(context);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        Button go = cardButton("Pass browser check", accent, AppSettings.textOn(accent));
        go.setOnClickListener(v -> openBrowserCheck());
        buttons.addView(go);
        content.addView(buttons);

        root.addView(content, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = x;
        params.y = y;
        OverlayGestures.attachDrag(context, windowManager, root, params, dragGrip);
        OverlayGestures.attachDrag(context, windowManager, root, params, title);
        try {
            windowManager.addView(root, params);
        } catch (Exception exception) {
            Log.w(LOG_TAG, "check popup overlay failed", exception);
            return null;
        }
        return new CardWindow(root, params);
    }

    private CardWindow createCard(Rack rack, boolean status, int width, int height, int x, int y) {
        int accent = AppSettings.accent(context);
        TextScaleGroup texts = new TextScaleGroup();
        int[] screen = screenSize();
        width = Math.max(1, Math.min(width, screen[0]));
        if (height > 0) {
            height = Math.max(1, Math.min(height, screen[1]));
        }
        x = clamp(x, 0, Math.max(0, screen[0] - width));
        int reservedHeight = height > 0 ? height : Math.min(dp(120), screen[1]);
        y = clamp(y, 0, Math.max(0, screen[1] - reservedHeight));
        FrameLayout root = new FrameLayout(context);

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        GradientDrawable background = new GradientDrawable();
        background.setColor(PANEL);
        background.setCornerRadius(dp(14));
        background.setStroke(dp(1), STROKE);
        scroll.setBackground(background);

        int padH = dp(8);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(padH, dp(6), padH, dp(24));
        scroll.addView(content, new ScrollView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView dragGrip = text("⠿", 16, MUTED, false);
        dragGrip.setPadding(0, 0, dp(4), 0);
        dragGrip.setContentDescription("Drag popup");
        header.addView(dragGrip);

        int nameSize = status ? 12 : 14;
        TextView name = text(rack.itemName, nameSize, accent, true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        texts.add(name, nameSize);
        name.setLayoutParams(new LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        ));
        header.addView(name);

        int planetSize = status ? 10 : 11;
        TextView planet = text(rack.planet, planetSize, status ? MUTED : FG, false);
        planet.setSingleLine(true);
        planet.setEllipsize(TextUtils.TruncateAt.END);
        planet.setMaxWidth(dp(110));
        texts.add(planet, planetSize);
        header.addView(planet);
        content.addView(header);

        int codeSize = status ? 14 : 20;
        TextView code = text(rack.code, codeSize, 0xFFFFFFFF, true);
        code.setTypeface(Fonts.mono(context));
        code.setSingleLine(true);
        code.setEllipsize(TextUtils.TruncateAt.END);
        code.setPadding(0, dp(2), 0, dp(2));
        texts.add(code, codeSize);
        content.addView(code);

        int infoSize = status ? 10 : 11;
        TextView info = text(rackInfo(rack), infoSize, MUTED, false);
        texts.add(info, infoSize);
        content.addView(info);

        LinearLayout buttons = new LinearLayout(context);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        if (status) {
            Button keep = cardButton("Keep", STROKE, FG);
            texts.add(keep, 12f);
            keep.setOnClickListener(v -> {
                store.keep(rack.key);
                removeStatus(rack.key);
            });
            buttons.addView(keep);
            Button soldOut = cardButton("Sold out", 0xFFC0392B, 0xFFFFFFFF);
            texts.add(soldOut, 12f);
            soldOut.setOnClickListener(v -> {
                store.ban(rack.key);
                removeStatus(rack.key);
            });
            buttons.addView(soldOut);
        } else {
            Button copy = cardButton("Copy", accent, AppSettings.textOn(accent));
            texts.add(copy, 12f);
            copy.setOnClickListener(v -> copyAndDismiss(rack));
            buttons.addView(copy);
            Button close = cardButton("Close & Keep", STROKE, FG);
            texts.add(close, 12f);
            close.setOnClickListener(v -> closeAndKeep(rack));
            buttons.addView(close);
        }
        content.addView(buttons);

        root.addView(scroll, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ));

        TextView resizeGrip = new TextView(context);
        resizeGrip.setText("◢");
        resizeGrip.setTextColor(MUTED);
        resizeGrip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        resizeGrip.setGravity(Gravity.CENTER);
        resizeGrip.setContentDescription("Resize popup");
        GradientDrawable gripBackground = new GradientDrawable();
        gripBackground.setColor(0xCC3A3D43);
        gripBackground.setCornerRadius(dp(8));
        resizeGrip.setBackground(gripBackground);
        FrameLayout.LayoutParams gripParams = new FrameLayout.LayoutParams(
            dp(34),
            dp(34),
            Gravity.BOTTOM | Gravity.END
        );
        gripParams.setMargins(0, 0, dp(3), dp(3));
        root.addView(resizeGrip, gripParams);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
            width,
            height > 0 ? height : WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = x;
        params.y = y;
        texts.apply(scaleForWidth(width));

        OverlayGestures.attachDrag(context, windowManager, root, params, dragGrip);
        OverlayGestures.attachDrag(context, windowManager, root, params, name);
        OverlayGestures.attachDrag(context, windowManager, root, params, planet);
        OverlayGestures.attachResize(
            context,
            windowManager,
            root,
            params,
            resizeGrip,
            Math.min(dp(110), screen[0]),
            Math.min(dp(64), screen[1]),
            (newWidth, newHeight) -> {
                if (status) {
                    statusWidth = newWidth;
                    statusHeight = newHeight;
                } else {
                    alertWidth = newWidth;
                    alertHeight = newHeight;
                }
                texts.apply(scaleForWidth(newWidth));
            }
        );

        try {
            windowManager.addView(root, params);
        } catch (Exception exception) {
            Log.w(LOG_TAG, "popup overlay failed", exception);
            return null;
        }
        return new CardWindow(root, params);
    }

    private Button cardButton(String label, int background, int foreground) {
        Button button = new Button(context);
        button.setText(label);
        button.setAllCaps(false);
        button.setSingleLine(true);
        button.setEllipsize(TextUtils.TruncateAt.END);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        button.setTextColor(foreground);
        button.setTypeface(Fonts.sans(context, Typeface.BOLD));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(background);
        shape.setCornerRadius(dp(10));
        button.setBackground(shape);
        button.setPadding(dp(4), dp(4), dp(4), dp(4));
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        );
        params.setMargins(dp(2), dp(6), dp(2), 0);
        button.setLayoutParams(params);
        return button;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTextColor(color);
        if (bold) {
            view.setTypeface(Fonts.sans(context, Typeface.BOLD));
        }
        view.setPadding(0, dp(1), 0, dp(1));
        return view;
    }

    private float scaleForWidth(int width) {
        if (referenceWidth <= 0) {
            return 1f;
        }
        float scale = (float) width / (float) referenceWidth;
        return Math.max(0.55f, Math.min(1.45f, scale));
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private String rackInfo(Rack rack) {
        String amount = rack.amount >= 0 ? String.valueOf(rack.amount) : "—";
        String price = rack.price >= 0 ? rack.price + "/item" : "—/item";
        String info = "Amount: " + amount + " · Price: " + price;
        if (rack.amount > 0 && rack.price >= 0) {
            info += " · Total: " + (rack.amount * rack.price);
        }
        return info;
    }

    private int[] screenSize() {
        return OverlayGestures.screenSize(context);
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private static final class TextScaleGroup {
        private final List<TextView> views = new ArrayList<>();
        private final List<Float> baseSizes = new ArrayList<>();

        void add(TextView view, float baseSp) {
            views.add(view);
            baseSizes.add(baseSp);
        }

        void apply(float scale) {
            for (int index = 0; index < views.size(); index++) {
                views.get(index).setTextSize(
                    TypedValue.COMPLEX_UNIT_SP,
                    baseSizes.get(index) * scale
                );
            }
        }
    }

    private static final class CardWindow {
        final View root;
        final WindowManager.LayoutParams params;

        CardWindow(View root, WindowManager.LayoutParams params) {
            this.root = root;
            this.params = params;
        }
    }
}
