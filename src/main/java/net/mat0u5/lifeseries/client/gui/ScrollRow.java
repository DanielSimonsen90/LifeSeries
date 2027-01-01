package net.mat0u5.lifeseries.client.gui;

import java.util.function.IntConsumer;

/**
 * One entry of a {@link ScrollRows} list.
 *
 * @param height the vertical space the row takes
 * @param build adds the row's widgets and text, given the top of the row
 */
public record ScrollRow(
        int height,
        IntConsumer build) {}
