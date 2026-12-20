package com.jonathancruzate.metamusedeviceassistance;

/**
 * Pure wide/foldable layout policy (v1.56.4). No Android imports so
 * the breakpoint is JVM-testable. Same numbers as Muse Timeline
 * v2.4.0, the first suite app to ship the wide form.
 *
 * Breakpoint decision (suite DESIGN-SYSTEM.md, decided Dec 17,
 * 2026): the spaces design system switches at 900 CSS px, but a
 * native foldable inner display reports roughly 600-840 dp of
 * width (Fold cover about 360 dp, unfolded about 673 dp), so a
 * 900 dp gate would never engage on the device this app runs on.
 * Native wide therefore starts at 600 dp of available width
 * (Configuration.screenWidthDp, so multi-window counts by the
 * width actually granted, not the physical panel). Below 600 dp
 * the phone layout is unchanged: header row, single scrolling
 * column, floating icon pill nav. At or above it: icon rail
 * left, list pane with the header row, detail rounded card.
 */
public final class LayoutPolicy {
    private LayoutPolicy() {}

    /** Available width at/above which the wide layout engages. */
    public static final int WIDE_MIN_WIDTH_DP = 600;

    /** Collapsed icon rail width. */
    public static final int RAIL_WIDTH_DP = 72;

    /** Rail width with the hamburger panel labels shown. */
    public static final int RAIL_EXPANDED_WIDTH_DP = 208;

    public static final int LIST_PANE_MIN_DP = 300;
    public static final int LIST_PANE_MAX_DP = 400;

    /** Detail pane never squeezes below this in wide layout. */
    public static final int DETAIL_PANE_MIN_DP = 260;

    public static boolean isWide(int widthDp) {
        return widthDp >= WIDE_MIN_WIDTH_DP;
    }

    /**
     * List pane width for a wide window: about 42% of the width
     * left after the rail, clamped so the section list stays
     * readable and the detail card keeps its minimum.
     */
    public static int listPaneWidthDp(int widthDp, boolean railExpanded) {
        int rail = railExpanded ? RAIL_EXPANDED_WIDTH_DP : RAIL_WIDTH_DP;
        int available = widthDp - rail;
        int wanted = Math.round(available * 0.42f);
        int clamped = Math.max(LIST_PANE_MIN_DP,
                Math.min(LIST_PANE_MAX_DP, wanted));
        int maxForDetail = available - DETAIL_PANE_MIN_DP;
        if (clamped > maxForDetail) {
            // Expanded rail on a foldable squeezes the list
            // first; the detail minimum wins.
            clamped = Math.max(200, maxForDetail);
        }
        return clamped;
    }

    public static int railWidthDp(boolean expanded) {
        return expanded ? RAIL_EXPANDED_WIDTH_DP : RAIL_WIDTH_DP;
    }
}
