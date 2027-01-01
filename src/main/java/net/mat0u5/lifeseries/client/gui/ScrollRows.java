package net.mat0u5.lifeseries.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/**
 * A vertically scrolling list that only builds the rows which fit, one whole row per scroll step.
 * The bar can be dragged by forwarding mouse events to {@link #grab}, {@link #drag} and {@link #release}.
 * The screen rebuilds its widgets after {@link #scroll}, {@link #grab} or {@link #drag} returns true.
 */
public class ScrollRows {
    private static final int BAR_WIDTH = 4;
    private static final int GRAB_MARGIN = 3;
    private static final int MINIMUM_THUMB = 8;
    private static final int TRACK_COLOR = 0x40000000;
    private static final int THUMB_COLOR = 0xFF555555;

    private int first;
    private int last;
    private int[] offsets = {0};
    private int barX;
    private int top;
    private int height;
    private boolean dragging;
    private double grip;

    public void layout(List<ScrollRow> rows, int barX, int top, int height) {
        this.barX = barX;
        this.top = top;
        this.height = height;
        offsets = offsets(rows);
        last = lastStart(rows, height);
        first = Math.min(first, last);
        int used = 0;
        for (ScrollRow row : rows.subList(first, rows.size())) {
            if (used + row.height() > height) return;
            row.build().accept(top + used);
            used += row.height();
        }
    }

    /** A positive amount scrolls towards the start of the list. */
    public boolean scroll(double amount) { return moveTo(first - (int) Math.signum(amount)); }

    /** Starts a drag if the bar is under the mouse. Clicking the track centres the thumb on the mouse. */
    public boolean grab(double mouseX, double mouseY) {
        if (!overBar(mouseX, mouseY)) return false;
        double offset = mouseY - thumbY();
        dragging = true;
        grip = offset >= 0 && offset < thumbHeight() ? offset : thumbHeight() / 2.0;
        drag(mouseY);
        return true;
    }

    /** Scrolls to the row nearest to where the thumb is held. */
    public boolean drag(double mouseY) {
        if (!dragging) return false;
        double progress = (mouseY - grip - top) / Math.max(1, height - thumbHeight());
        return moveTo(nearestStart(progress * offsets[last]));
    }

    public void release() { dragging = false; }

    public boolean dragging() { return dragging; }

    public void reset() {
        first = 0;
        release();
    }

    public void renderBar(GuiGraphicsExtractor context) {
        if (last == 0) return;
        int y = thumbY();
        context.fill(barX, top, barX + BAR_WIDTH, top + height, TRACK_COLOR);
        context.fill(barX, y, barX + BAR_WIDTH, y + thumbHeight(), THUMB_COLOR);
    }

    private boolean moveTo(int index) {
        int next = Math.max(0, Math.min(last, index));
        if (next == first) return false;
        first = next;
        return true;
    }

    private boolean overBar(double mouseX, double mouseY) {
        return last > 0
                && mouseX >= barX - GRAB_MARGIN
                && mouseX < barX + BAR_WIDTH + GRAB_MARGIN
                && mouseY >= top
                && mouseY < top + height;
    }

    private int thumbHeight() { return Math.max(MINIMUM_THUMB, height * height / offsets[offsets.length - 1]); }

    private int thumbY() { return top + (height - thumbHeight()) * offsets[first] / offsets[last]; }

    private int nearestStart(double offset) {
        int nearest = 0;
        for (int index = 1; index <= last; index++) {
            if (Math.abs(offsets[index] - offset) < Math.abs(offsets[nearest] - offset)) nearest = index;
        }
        return nearest;
    }

    /** The distance from the start of the list to each row, followed by the total height. */
    private static int[] offsets(List<ScrollRow> rows) {
        int[] offsets = new int[rows.size() + 1];
        for (int index = 0; index < rows.size(); index++) offsets[index + 1] = offsets[index] + rows.get(index).height();
        return offsets;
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
