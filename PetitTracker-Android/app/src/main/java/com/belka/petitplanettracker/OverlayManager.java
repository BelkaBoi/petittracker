package com.belka.petitplanettracker;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

final class OverlayManager {
    private final Context context;
    private final TrackerStore store;
    private final Consumer<Rack> fallback;
    private final WindowManager windowManager;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ArrayDeque<Rack> queue = new ArrayDeque<>();
    private final Map<String, View> statusCards = new HashMap<>();
    private final int width;

    private Rack current;
    private View currentView;
    private LinearLayout statusContainer;

    OverlayManager(Context context, TrackerStore store, Consumer<Rack> fallback) {
        this.context = context;
        this.store = store;
        this.fallback = fallback;
        this.windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        int screen = context.getResources().getDisplayMetrics().widthPixels;
        this.width = Math.min(dp(340), screen - dp(24));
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
        int accent = AppSettings.accent(context);
        LinearLayout card = card();
        TextView name = text(rack.itemName, 16, accent, true);
        TextView planet = text(rack.planet, 12, 0xFFF2F3F5, false);
        TextView code = text(rack.code, 24, 0xFFFFFFFF, true);
        code.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        TextView info = text(rackInfo(rack), 11, 0xFFA9ADB5, false);

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(name);
        header.addView(planet);
        card.addView(header);
        card.addView(code);
        card.addView(info);

        LinearLayout buttons = new LinearLayout(context);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        Button copy = button("Copy", accent, AppSettings.textOn(accent));
        copy.setOnClickListener(v -> copyAndDismiss(rack));
        Button close = button("Close & Keep", 0xFF2B2D31, 0xFFF2F3F5);
        close.setOnClickListener(v -> closeAndKeep(rack));
        buttons.addView(copy);
        buttons.addView(close);
        card.addView(buttons);

        WindowManager.LayoutParams params = params(width, WindowManager.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        params.x = dp(16);
        try {
            windowManager.addView(card, params);
            current = rack;
            currentView = card;
        } catch (Exception exception) {
            fallback.accept(rack);
        }
    }

    private void copyAndDismiss(Rack rack) {
        ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("Star Code", rack.code));
        Toast.makeText(context, "Copied " + rack.code, Toast.LENGTH_SHORT).show();
        dismiss(true);
    }

    private void closeAndKeep(Rack rack) {
        store.keep(rack.key);
        dismiss(false);
    }

    private void dismiss(boolean copied) {
        Rack rack = current;
        if (currentView != null) {
            try {
                windowManager.removeView(currentView);
            } catch (Exception ignored) {
            }
        }
        currentView = null;
        current = null;
        if (copied && rack != null) {
            addStatus(rack);
        }
        if (!queue.isEmpty()) {
            showAlert(queue.poll());
        }
    }

    private void addStatus(Rack rack) {
        int accent = AppSettings.accent(context);
        if (statusContainer == null) {
            statusContainer = new LinearLayout(context);
            statusContainer.setOrientation(LinearLayout.VERTICAL);
            WindowManager.LayoutParams params = params(width, WindowManager.LayoutParams.WRAP_CONTENT);
            params.gravity = Gravity.END | Gravity.BOTTOM;
            params.x = dp(16);
            params.y = dp(16);
            try {
                windowManager.addView(statusContainer, params);
            } catch (Exception exception) {
                fallback.accept(rack);
                statusContainer = null;
                return;
            }
        }
        View previous = statusCards.remove(rack.key);
        if (previous != null) {
            statusContainer.removeView(previous);
        }
        LinearLayout card = card();
        card.addView(text(rack.itemName, 12, accent, true));
        card.addView(text(rack.planet + " · " + rack.code, 11, 0xFFA9ADB5, false));
        card.addView(text(rackInfo(rack), 10, 0xFFA9ADB5, false));

        LinearLayout buttons = new LinearLayout(context);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        Button keep = button("Keep", 0xFF2B2D31, 0xFFF2F3F5);
        keep.setOnClickListener(v -> {
            store.keep(rack.key);
            removeStatus(rack.key);
        });
        Button soldOut = button("Sold out", 0xFFC0392B, 0xFFFFFFFF);
        soldOut.setOnClickListener(v -> {
            store.ban(rack.key);
            removeStatus(rack.key);
        });
        buttons.addView(keep);
        buttons.addView(soldOut);
        card.addView(buttons);
        statusContainer.addView(card);
        statusCards.put(rack.key, card);
    }

    private void removeStatus(String key) {
        View view = statusCards.remove(key);
        if (view != null && statusContainer != null) {
            statusContainer.removeView(view);
        }
        if (statusCards.isEmpty() && statusContainer != null) {
            try {
                windowManager.removeView(statusContainer);
            } catch (Exception ignored) {
            }
            statusContainer = null;
        }
    }

    void removeAll() {
        main.post(() -> {
            queue.clear();
            current = null;
            if (currentView != null) {
                try {
                    windowManager.removeView(currentView);
                } catch (Exception ignored) {
                }
                currentView = null;
            }
            if (statusContainer != null) {
                try {
                    windowManager.removeView(statusContainer);
                } catch (Exception ignored) {
                }
                statusContainer = null;
            }
            statusCards.clear();
        });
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

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(10));
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xFF2B2D31);
        background.setCornerRadius(dp(14));
        background.setStroke(dp(1), 0xFF3A3D43);
        card.setBackground(background);
        card.setLayoutParams(new LinearLayout.LayoutParams(width, LinearLayout.LayoutParams.WRAP_CONTENT));
        return card;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTextColor(color);
        if (bold) {
            view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        view.setPadding(0, dp(2), 0, dp(2));
        return view;
    }

    private Button button(String label, int background, int foreground) {
        Button button = new Button(context);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        button.setTextColor(foreground);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(background);
        shape.setCornerRadius(dp(10));
        button.setBackground(shape);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        params.setMargins(dp(2), dp(6), dp(2), 0);
        button.setLayoutParams(params);
        return button;
    }

    private WindowManager.LayoutParams params(int width, int height) {
        return new WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT);
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
