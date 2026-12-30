package net.mat0u5.lifeseries.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/**
 * A vertically scrolling list that only builds the rows which fit, one whole row per scroll step.
 * The screen rebuilds its widgets after {@link #scroll} returns true.
 */
public class ScrollRows {
    private static final int BAR_WIDTH = 4;
    private static final int TRACK_COLOR = 0x40000000;
    private static final int THUMB_COLOR = 0xFF555555;

    private int first;
    private int last;
    private int shown;
    private int size;
    private int top;
    private int height;

    public void layout(List<ScrollRow> rows, int top, int height) {
        this.top = top;
        this.height = height;
        size = rows.size();
        last = lastStart(rows, height);
        first = Math.min(first, last);
        shown = 0;
        int used = 0;
        for (ScrollRow row : rows.subList(first, size)) {
            if (used + row.height() > height) return;
            row.build().accept(top + used);
            used += row.height();
            shown++;
        }
    }

    /** A positive amount scrolls towards the start of the list. */
    public boolean scroll(double amount) {
        int next = Math.max(0, Math.min(last, first - (int) Math.signum(amount)));
        if (next == first) return false;
        first = next;
        return true;
    }

    public void reset() { first = 0; }

    public void renderBar(GuiGraphicsExtractor context, int x) {
        if (last == 0) return;
        int thumb = Math.max(8, height * shown / size);
        int y = top + (height - thumb) * first / last;
        context.fill(x, top, x + BAR_WIDTH, top + height, TRACK_COLOR);
        context.fill(x, y, x + BAR_WIDTH, y + thumb, THUMB_COLOR);
    }

    /** The first row index from which the rest of the list fits. */
    private static int lastStart(List<ScrollRow> rows, int height) {
        int used = 0;
        for (int index = rows.size() - 1; index >= 0; index--) {
            used += rows.get(index).height();
            if (used > height) return index + 1;
        }
        return 0;
    }
}
