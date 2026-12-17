package com.jonathancruzate.metamusedeviceassistance;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/**
 * Suite design system (~/workspace/android-suite-design/DESIGN-SYSTEM.md,
 * copied into this repo as DESIGN-SYSTEM.md; derived from
 * local-muse-spaces-apps). Tokens identical across the Muse Android
 * suite, light/dark following system:
 * canvas #F3F3F1/#000000, card #FFFFFF/#1C1C1E, selected fill
 * #E7E7EA/#3A3A3C, primary text #1B1B1B/#F2F2F7, muted
 * #6E6E73/#98989F, hairline #E3E3E0/#2C2C2E, urgent
 * #D93025/#FF453A, accent #1B1B1B on white text (light) /
 * #F2F2F7 on black text (dark). Cards 20dp radius, pill actions
 * 40dp tall, flat hairline rows, no gradients.
 */
public final class VdsUi {
    private VdsUi() {}

    public static boolean isDark(Context ctx) {
        return (ctx.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    public static int bg(Context ctx) {
        return isDark(ctx) ? 0xFF000000 : 0xFFF3F3F1;
    }

    public static int cardBg(Context ctx) {
        return isDark(ctx) ? 0xFF1C1C1E : 0xFFFFFFFF;
    }

    public static int selectedFill(Context ctx) {
        return isDark(ctx) ? 0xFF3A3A3C : 0xFFE7E7EA;
    }

    public static int textPrimary(Context ctx) {
        return isDark(ctx) ? 0xFFF2F2F7 : 0xFF1B1B1B;
    }

    public static int textSecondary(Context ctx) {
        return isDark(ctx) ? 0xFF98989F : 0xFF6E6E73;
    }

    public static int textTertiary(Context ctx) {
        return textSecondary(ctx);
    }

    /** Accent fill for primary actions. */
    public static int accent(Context ctx) {
        return isDark(ctx) ? 0xFFF2F2F7 : 0xFF1B1B1B;
    }

    public static int accentText(Context ctx) {
        return isDark(ctx) ? 0xFF000000 : 0xFFFFFFFF;
    }

    public static int secondaryBtnBg(Context ctx) {
        return selectedFill(ctx);
    }

    public static int border(Context ctx) {
        return isDark(ctx) ? 0xFF2C2C2E : 0xFFE3E3E0;
    }

    public static int destructive(Context ctx) {
        return isDark(ctx) ? 0xFFFF453A : 0xFFD93025;
    }

    public static float dp(Context ctx, float v) {
        return v * ctx.getResources().getDisplayMetrics().density;
    }

    public static Typeface weight(int w) {
        if (Build.VERSION.SDK_INT >= 28) {
            return Typeface.create(Typeface.DEFAULT, w, false);
        }
        return w >= 600 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
    }

    public static TextView text(Context ctx, String s, float sp, int weight, int color) {
        TextView t = new TextView(ctx);
        t.setText(s);
        t.setTextSize(sp);
        t.setTypeface(weight(weight));
        t.setTextColor(color);
        return t;
    }

    /** Small muted section header above a row group. */
    public static TextView sectionHeader(Context ctx, String s) {
        TextView t = text(ctx, s, 13, 500, textSecondary(ctx));
        t.setPadding((int) dp(ctx, 4), (int) dp(ctx, 24), (int) dp(ctx, 4),
                (int) dp(ctx, 8));
        return t;
    }

    /** Card: 20dp radius, card surface, hairline stroke, 16dp padding. */
    public static LinearLayout card(Context ctx) {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(cardBg(ctx));
        g.setCornerRadius(dp(ctx, 20));
        g.setStroke(Math.max(1, (int) dp(ctx, 1)), border(ctx));
        l.setBackground(g);
        int p = (int) dp(ctx, 16);
        l.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, (int) dp(ctx, 12));
        l.setLayoutParams(lp);
        return l;
    }

    /** Pill action, 40dp tall. Primary = accent fill; secondary =
     *  selected fill with primary text. */
    public static Button pillButton(Context ctx, String label, boolean primary) {
        Button b = new Button(ctx);
        b.setText(label);
        stylePill(ctx, b, primary);
        return b;
    }

    public static void stylePill(Context ctx, Button b, boolean primary) {
        b.setTextSize(14);
        b.setTypeface(weight(500));
        b.setAllCaps(false);
        b.setSingleLine(false);
        GradientDrawable g = new GradientDrawable();
        g.setColor(primary ? accent(ctx) : selectedFill(ctx));
        g.setCornerRadius(dp(ctx, 500));
        b.setBackground(g);
        b.setTextColor(primary ? accentText(ctx) : textPrimary(ctx));
        b.setMinHeight((int) dp(ctx, 40));
        b.setMinimumHeight((int) dp(ctx, 40));
        int h = (int) dp(ctx, 16);
        b.setPadding(h, (int) dp(ctx, 8), h, (int) dp(ctx, 8));
        b.setStateListAnimator(null);
    }

    /** Pill badge, 24dp tall. */
    public static TextView badge(Context ctx, String s) {
        TextView t = text(ctx, s, 12, 500, textPrimary(ctx));
        GradientDrawable g = new GradientDrawable();
        g.setColor(selectedFill(ctx));
        g.setCornerRadius(dp(ctx, 500));
        t.setBackground(g);
        t.setPadding((int) dp(ctx, 10), (int) dp(ctx, 4),
                (int) dp(ctx, 10), (int) dp(ctx, 4));
        t.setMinHeight((int) dp(ctx, 24));
        return t;
    }

    public static Switch toggle(Context ctx, String label) {
        Switch s = new Switch(ctx);
        s.setText(label);
        s.setTextSize(16);
        s.setTypeface(weight(500));
        s.setTextColor(textPrimary(ctx));
        s.setMinHeight((int) dp(ctx, 48));
        if (Build.VERSION.SDK_INT >= 23) {
            s.setThumbTintList(ColorStateList.valueOf(accent(ctx)));
            s.setTrackTintList(new ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_checked},
                            new int[]{-android.R.attr.state_checked}},
                    new int[]{accent(ctx), selectedFill(ctx)}));
        }
        return s;
    }

    public static View divider(Context ctx) {
        View v = new View(ctx);
        v.setBackgroundColor(border(ctx));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                Math.max(1, (int) dp(ctx, 1)));
        lp.setMargins(0, (int) dp(ctx, 8), 0, (int) dp(ctx, 8));
        v.setLayoutParams(lp);
        return v;
    }

    /**
     * Restyle a programmatically built tree in place (listeners, state,
     * and text untouched): buttons become 40dp pills, checkboxes flat
     * 16sp rows, inputs 52dp pills, section labels (16sp) become 13sp
     * muted headers, selectable status text 13sp muted, body 14sp.
     * Horizontal button rows get equal weights so same-line controls
     * share height and width.
     */
    public static void applyTree(Context ctx, View v) {
        if (v instanceof Button) {
            Button b = (Button) v;
            boolean urgent = "Uninstall".equals(String.valueOf(b.getText()));
            stylePill(ctx, b, false);
            if (urgent) b.setTextColor(destructive(ctx));
            ViewGroup.LayoutParams lp = b.getLayoutParams();
            if (lp == null) {
                lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
            }
            if (lp instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams ll = (LinearLayout.LayoutParams) lp;
                if (ll.width == LinearLayout.LayoutParams.WRAP_CONTENT
                        && ll.weight == 0) {
                    ll.width = LinearLayout.LayoutParams.MATCH_PARENT;
                }
                if (ll.topMargin == 0 && ll.bottomMargin == 0) {
                    ll.setMargins(ll.leftMargin, (int) dp(ctx, 4),
                            ll.rightMargin, (int) dp(ctx, 4));
                }
            }
            b.setLayoutParams(lp);
            return;
        }
        if (v instanceof CheckBox) {
            CheckBox c = (CheckBox) v;
            c.setTextSize(16);
            c.setTypeface(weight(500));
            c.setTextColor(textPrimary(ctx));
            c.setMinHeight((int) dp(ctx, 48));
            if (Build.VERSION.SDK_INT >= 23) {
                c.setButtonTintList(new ColorStateList(
                        new int[][]{new int[]{android.R.attr.state_checked},
                                new int[]{-android.R.attr.state_checked}},
                        new int[]{accent(ctx), textSecondary(ctx)}));
            }
            return;
        }
        if (v instanceof EditText) {
            EditText e = (EditText) v;
            e.setTextSize(14);
            e.setTextColor(textPrimary(ctx));
            e.setHintTextColor(textSecondary(ctx));
            GradientDrawable g = new GradientDrawable();
            g.setColor(cardBg(ctx));
            g.setCornerRadius(dp(ctx, 500));
            g.setStroke(Math.max(1, (int) dp(ctx, 1)), border(ctx));
            e.setBackground(g);
            e.setMinHeight((int) dp(ctx, 52));
            int h = (int) dp(ctx, 16);
            e.setPadding(h, (int) dp(ctx, 8), h, (int) dp(ctx, 8));
            return;
        }
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            float sp = t.getTextSize()
                    / ctx.getResources().getDisplayMetrics().scaledDensity;
            if (sp >= 19) {
                t.setTextSize(16);
                t.setTypeface(weight(500));
                t.setTextColor(textPrimary(ctx));
            } else if (sp >= 15.5f) {
                t.setTextSize(13);
                t.setTypeface(weight(500));
                t.setTextColor(textSecondary(ctx));
                CharSequence s = t.getText();
                if (s != null && s.length() > 0 && s.charAt(0) == '\n') {
                    t.setText(s.subSequence(1, s.length()));
                }
            } else if (t.isTextSelectable()) {
                t.setTextSize(13);
                t.setTextColor(textSecondary(ctx));
            } else if (sp < 13.5f) {
                t.setTextColor(textSecondary(ctx));
            } else {
                t.setTextSize(14);
                t.setTextColor(textPrimary(ctx));
            }
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            boolean horizontal = g instanceof LinearLayout
                    && ((LinearLayout) g).getOrientation()
                            == LinearLayout.HORIZONTAL;
            for (int i = 0; i < g.getChildCount(); i++) {
                View child = g.getChildAt(i);
                applyTree(ctx, child);
                if (horizontal && child instanceof Button) {
                    LinearLayout.LayoutParams lp =
                            new LinearLayout.LayoutParams(0,
                                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                    lp.setMargins(i == 0 ? 0 : (int) dp(ctx, 4),
                            (int) dp(ctx, 4),
                            i == g.getChildCount() - 1 ? 0 : (int) dp(ctx, 4),
                            (int) dp(ctx, 4));
                    child.setLayoutParams(lp);
                }
            }
        }
    }
}
