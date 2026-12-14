package com.belka.petitplanettracker;

import android.content.Context;
import android.graphics.Typeface;

final class Fonts {
    private static final String ASSET = "fonts/PlusJakartaSans-Variable.ttf";
    private static Typeface regular;
    private static Typeface bold;
    private static Typeface monospace;

    private Fonts() {
    }

    static Typeface sans(Context context) {
        return regular(context, Typeface.NORMAL);
    }

    static Typeface sans(Context context, int style) {
        if (style == Typeface.BOLD) {
            Typeface bold = bold(context);
            if (bold != null) {
                return bold;
            }
        }
        return regular(context, style);
    }

    private static Typeface regular(Context context, int style) {
        if (regular == null) {
            try {
                regular = Typeface.createFromAsset(
                    context.getAssets(), ASSET
                );
            } catch (Exception exception) {
                regular = null;
            }
        }
        if (regular == null) {
            return Typeface.create(Typeface.DEFAULT, style);
        }
        if (style == Typeface.BOLD) {
            return Typeface.create(regular, Typeface.BOLD);
        }
        return regular;
    }

    private static Typeface bold(Context context) {
        if (bold == null) {
            Typeface base = regular(context, Typeface.NORMAL);
            if (base == null) {
                return null;
            }
            try {
                bold = Typeface.create(base, Typeface.BOLD);
            } catch (Exception exception) {
                bold = null;
            }
        }
        return bold;
    }

    static Typeface mono(Context context) {
        if (monospace == null) {
            try {
                Typeface base = Typeface.createFromAsset(
                    context.getAssets(), ASSET
                );
                monospace = Typeface.create(base, Typeface.BOLD);
            } catch (Exception exception) {
                monospace = null;
            }
        }
        if (monospace == null) {
            return Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);
        }
        return monospace;
    }
}