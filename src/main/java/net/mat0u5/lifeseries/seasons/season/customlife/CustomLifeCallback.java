package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.CallbackRotation;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;

final class CustomLifeCallback implements Twist {
    private final CustomLife season;
    final CallbackRotation schedule = new CallbackRotation();

    CustomLifeCallback(CustomLife season) {
        this.season = season;
    }

    @Override public String id() {
        return CallbackRotation.ID;
    }

    @Override public void activate(TwistActivationContext context) {
        schedule.start(context.clock().elapsedTicks());
        season.callback = this;
        context.own(() -> season.callback = null);
    }

    @Override public String saveState() {
        return schedule.save();
    }

    @Override public void restoreState(String state) {
        schedule.restore(state);
    }
}
