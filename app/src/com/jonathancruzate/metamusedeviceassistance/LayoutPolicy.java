package com.jonathancruzate.metamusedeviceassistance;

/**
 * Pure Material window-class layout policy (v1.56.4, refined v1.58.1).
 * No Android imports so breakpoints are JVM-testable.
 *
 * Window size classes (measured from Configuration.screenWidthDp so
 * multi-window counts by granted width, not the physical panel):
 * - COMPACT  (<600dp): unchanged phone form (header row, single scrolling
 *   column, floating icon pill nav).
 * - MEDIUM   (600-839dp): compact labeled rail (80dp), list pane
 *   220-320dp, detail rounded card.
 * - EXPANDED (840-1199dp): compact labeled rail (80dp), list pane
 *   280-340dp, detail rounded card with 720dp max content width.
 * - LARGE    (1200dp+): expanded labeled rail (208dp) by default,
 *   list pane 320-380dp, detail rounded card with 720dp max content
 *   width centered inside the card.
 */
public final class LayoutPolicy {
    private LayoutPolicy() {}

    public enum WindowClass {
        COMPACT,
        MEDIUM,
        EXPANDED,
        LARGE
    }

    /** Available width at/above which the wide layout engages. */
    public static final int WIDE_MIN_WIDTH_DP = 600;
    public static final int MEDIUM_MIN_WIDTH_DP = 600;
    public static final int EXPANDED_MIN_WIDTH_DP = 840;
    public static final int LARGE_MIN_WIDTH_DP = 1200;

    /** Compact labeled navigation rail width (Material 3 standard). */
    public static final int RAIL_WIDTH_DP = 80;

    /** Expanded rail width with inline horizontal labels. */
    public static final int RAIL_EXPANDED_WIDTH_DP = 208;

    public static final int LIST_PANE_MEDIUM_MIN_DP = 220;
    public static final int LIST_PANE_MEDIUM_MAX_DP = 320;
    public static final int LIST_PANE_MIN_DP = 280;
    public static final int LIST_PANE_MAX_DP = 340;
    public static final int LIST_PANE_LARGE_MIN_DP = 320;
    public static final int LIST_PANE_LARGE_MAX_DP = 380;

    /** Detail pane never squeezes below this in wide layout. */
    public static final int DETAIL_PANE_MIN_DP = 260;

    /** Max readable width for detail content inside the detail card. */
    public static final int DETAIL_CONTENT_MAX_DP = 720;

    /** Max width for standalone action buttons in wide detail cards. */
    public static final int DETAIL_BUTTON_MAX_DP = 360;

    /** Min width for standalone action buttons in wide detail cards. */
    public static final int DETAIL_BUTTON_MIN_DP = 148;

    /** Max width for horizontal equal-weight button rows in wide detail cards. */
    public static final int DETAIL_BUTTON_ROW_MAX_DP = 420;

    /** Max width for text inputs inside wide detail cards. */
    public static final int DETAIL_INPUT_MAX_DP = 520;

    public static WindowClass windowClass(int widthDp) {
        if (widthDp >= LARGE_MIN_WIDTH_DP) return WindowClass.LARGE;
        if (widthDp >= EXPANDED_MIN_WIDTH_DP) return WindowClass.EXPANDED;
        if (widthDp >= MEDIUM_MIN_WIDTH_DP) return WindowClass.MEDIUM;
        return WindowClass.COMPACT;
    }

    public static boolean isWide(int widthDp) {
        return widthDp >= WIDE_MIN_WIDTH_DP;
    }

    /** Large windows open with the horizontal-label rail expanded. */
    public static boolean defaultRailExpanded(int widthDp) {
        return widthDp >= LARGE_MIN_WIDTH_DP;
    }

    /**
     * List pane width for a wide window, tuned per Material window class
     * and clamped so the list stays compact/readable while the detail card
     * keeps at least DETAIL_PANE_MIN_DP.
     */
    public static int listPaneWidthDp(int widthDp, boolean railExpanded) {
        int rail = railExpanded ? RAIL_EXPANDED_WIDTH_DP : RAIL_WIDTH_DP;
        int available = widthDp - rail;
        WindowClass wc = windowClass(widthDp);
        int min;
        int max;
        float ratio;
        if (wc == WindowClass.LARGE) {
            min = LIST_PANE_LARGE_MIN_DP;
            max = LIST_PANE_LARGE_MAX_DP;
            ratio = 0.34f;
        } else if (wc == WindowClass.EXPANDED) {
            min = LIST_PANE_MIN_DP;
            max = LIST_PANE_MAX_DP;
            ratio = 0.36f;
        } else {
            min = LIST_PANE_MEDIUM_MIN_DP;
            max = LIST_PANE_MEDIUM_MAX_DP;
            ratio = 0.40f;
        }
        int wanted = Math.round(available * ratio);
        int clamped = Math.max(min, Math.min(max, wanted));
        int maxForDetail = available - DETAIL_PANE_MIN_DP;
        if (clamped > maxForDetail) {
            // Expanded rail on a foldable squeezes the list
            // first; the detail minimum wins.
            clamped = Math.max(180, maxForDetail);
        }
        return clamped;
    }

    public static int railWidthDp(boolean expanded) {
        return expanded ? RAIL_EXPANDED_WIDTH_DP : RAIL_WIDTH_DP;
    }
}
