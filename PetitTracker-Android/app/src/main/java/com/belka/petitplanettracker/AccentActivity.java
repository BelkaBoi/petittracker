package com.belka.petitplanettracker;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public final class AccentActivity extends Activity {
    private static final int BG = 0xFF1E1F22;
    private static final int PANEL = 0xFF2B2D31;
    private static final int FG = 0xFFF2F3F5;

    private int accent;
    private EditText hex;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        accent = AppSettings.accent(this);
        setFinishOnTouchOutside(true);
        setContentView(buildUi());
    }

    private LinearLayout buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(20), dp(16), dp(20), dp(14));

        TextView title = new TextView(this);
        title.setText("Accent color");
        title.setTextColor(FG);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        root.addView(title);

        TextView presets = new TextView(this);
        presets.setText("Preset colors");
        presets.setTextColor(FG);
        presets.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        presets.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams presetsParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        presetsParams.topMargin = dp(12);
        root.addView(presets, presetsParams);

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
                root.addView(swatches, rowParams);
            }
            Button swatch = new Button(this);
            swatch.setAllCaps(false);
            swatch.setText(colors[index] == accent ? "✓" : "");
            swatch.setTextColor(AppSettings.textOn(colors[index]));
            swatch.setBackground(rounded(colors[index], dp(10)));
            final int color = colors[index];
            swatch.setOnClickListener(v -> select(color));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(44), 1f);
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
        root.addView(customLabel, customLabelParams);

        hex = new EditText(this);
        hex.setSingleLine(true);
        hex.setInputType(InputType.TYPE_CLASS_TEXT);
        hex.setText(AppSettings.hex(accent));
        hex.setTextColor(FG);
        hex.setHint("#F5C542");
        root.addView(hex, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams buttonsParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        buttonsParams.topMargin = dp(10);
        root.addView(buttons, buttonsParams);

        Button apply = new Button(this);
        apply.setText("Apply hex");
        apply.setAllCaps(false);
        apply.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        apply.setTextColor(AppSettings.textOn(accent));
        apply.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        apply.setBackground(rounded(accent, dp(12)));
        apply.setOnClickListener(v -> applyHex());
        buttons.addView(apply, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button cancel = new Button(this);
        cancel.setText("Cancel");
        cancel.setAllCaps(false);
        cancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        cancel.setTextColor(FG);
        cancel.setBackground(rounded(PANEL, dp(12)));
        cancel.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        );
        cancelParams.leftMargin = dp(8);
        buttons.addView(cancel, cancelParams);

        return root;
    }

    private void applyHex() {
        int parsed = AppSettings.parseColor(hex.getText().toString(), -1);
        if (parsed == -1) {
            Toast.makeText(this, "Use a hex color like #F5C542", Toast.LENGTH_SHORT).show();
            return;
        }
        select(parsed);
    }

    private void select(int color) {
        AppSettings.setAccent(this, color);
        finish();
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(radius);
        return background;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
