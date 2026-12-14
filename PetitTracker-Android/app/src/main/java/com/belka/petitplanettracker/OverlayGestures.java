package com.belka.petitplanettracker;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.view.WindowManager;

final class OverlayGestures {
    interface ResizeListener {
        void onResized(int width, int height);
    }

    private OverlayGestures() {
    }

    static int[] screenSize(Context context) {
        DisplayManager displayManager =
            (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE);
        Display display = displayManager != null
            ? displayManager.getDisplay(Display.DEFAULT_DISPLAY)
            : null;
        if (display != null) {
            DisplayMetrics metrics = new DisplayMetrics();
            display.getRealMetrics(metrics);
            int width = metrics.widthPixels;
            int height = metrics.heightPixels;
            int rotation = display.getRotation();
            if ((rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270)
                && width < height) {
                int temp = width;
                width = height;
                height = temp;
            }
            return new int[]{width, height};
        }
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        return new int[]{metrics.widthPixels, metrics.heightPixels};
    }

    static void attachDrag(
        final Context context,
        final WindowManager windowManager,
        final View root,
        final WindowManager.LayoutParams params,
        View handle
    ) {
        final int slop = ViewConfiguration.get(context).getScaledTouchSlop();
        handle.setOnTouchListener(new View.OnTouchListener() {
            private float downX;
            private float downY;
            private int startX;
            private int startY;
            private boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();
                        startX = params.x;
                        startY = params.y;
                        moved = false;
                        disallow(v, true);
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        int dx = Math.round(event.getRawX() - downX);
                        int dy = Math.round(event.getRawY() - downY);
                        if (!moved && (Math.abs(dx) > slop || Math.abs(dy) > slop)) {
                            moved = true;
                        }
                        if (moved) {
                            int[] screen = screenSize(context);
                            int w = root.getWidth() > 0 ? root.getWidth() : Math.max(0, params.width);
                            int h = root.getHeight() > 0 ? root.getHeight() : Math.max(0, params.height);
                            params.x = clamp(startX + dx, 0, Math.max(0, screen[0] - w));
                            params.y = clamp(startY + dy, 0, Math.max(0, screen[1] - h));
                            try {
                                windowManager.updateViewLayout(root, params);
                            } catch (Exception ignored) {
                            }
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        disallow(v, false);
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    static void attachResize(
        final Context context,
        final WindowManager windowManager,
        final View root,
        final WindowManager.LayoutParams params,
        View handle,
        final int minWidth,
        final int minHeight,
        final ResizeListener listener
    ) {
        final int slop = ViewConfiguration.get(context).getScaledTouchSlop();
        handle.setOnTouchListener(new View.OnTouchListener() {
            private float downX;
            private float downY;
            private int startW;
            private int startH;
            private boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN: {
                        downX = event.getRawX();
                        downY = event.getRawY();
                        int currentW = root.getWidth() > 0
                            ? root.getWidth()
                            : (params.width > 0 ? params.width : minWidth);
                        int currentH = root.getHeight() > 0
                            ? root.getHeight()
                            : (params.height > 0 ? params.height : minHeight);
                        startW = Math.max(minWidth, currentW);
                        startH = Math.max(minHeight, currentH);
                        moved = false;
                        disallow(v, true);
                        return true;
                    }
                    case MotionEvent.ACTION_MOVE: {
                        int dx = Math.round(event.getRawX() - downX);
                        int dy = Math.round(event.getRawY() - downY);
                        if (!moved && (Math.abs(dx) > slop || Math.abs(dy) > slop)) {
                            moved = true;
                        }
                        if (moved) {
                            int[] screen = screenSize(context);
                            int maxW = Math.max(minWidth, screen[0] - params.x);
                            int maxH = Math.max(minHeight, screen[1] - params.y);
                            int newW = clamp(startW + dx, minWidth, maxW);
                            int newH = clamp(startH + dy, minHeight, maxH);
                            if (newW != params.width || newH != params.height) {
                                params.width = newW;
                                params.height = newH;
                                try {
                                    windowManager.updateViewLayout(root, params);
                                } catch (Exception ignored) {
                                }
                                if (listener != null) {
                                    listener.onResized(newW, newH);
                                }
                            }
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        disallow(v, false);
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    private static void disallow(View view, boolean value) {
        ViewParent parent = view.getParent();
        if (parent != null) {
            parent.requestDisallowInterceptTouchEvent(value);
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
