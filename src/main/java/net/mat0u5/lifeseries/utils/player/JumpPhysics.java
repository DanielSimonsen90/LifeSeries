package net.mat0u5.lifeseries.utils.player;

/** Converts between a player's upwards velocity (blocks per tick) and the height in blocks a jump with it reaches, under vanilla gravity. */
public final class JumpPhysics {
	private static final double GRAVITY = 0.08;
	private static final double DRAG = 0.98;
	private static final double MAX_VELOCITY = 4;
	private static final int SEARCH_STEPS = 24;

	private JumpPhysics() {}

	public static double peakHeight(double velocity) {
		double height = 0;
		for (double current = velocity; current > 0; current = (current - GRAVITY) * DRAG) {
			height += current;
		}
		return height;
	}

	public static double velocityForPeak(double height) {
		double low = 0;
		double high = MAX_VELOCITY;
		for (int i = 0; i < SEARCH_STEPS; i++) {
			double middle = (low + high) / 2;

			if (peakHeight(middle) < height) low = middle;
			else high = middle;
		}
		return high;
	}
}
