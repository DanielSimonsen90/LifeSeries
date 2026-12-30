package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.AbilityManager;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;

/** Makes granted abilities usable while the Custom Life session runs. Grants outlive this binding. */
final class CustomLifeAbilities implements Twist {
    static final String ID = TwistIds.EARNED_ABILITIES;
    private final CustomLife season;
    private TwistActivationContext context;

    CustomLifeAbilities(CustomLife season) {
        this.season = season;
    }

    @Override public String id() {
        return ID;
    }

    @Override public void activate(TwistActivationContext activation) {
        context = activation;
        season.abilities = this;
        context.own(() -> {
            AbilityManager.endEquippedAbilities();
            AbilityManager.saveStoredAbilities();
            season.abilities = null;
            context = null;
            AbilityManager.refreshPlayers();
        });
        if (usable()) AbilityManager.startEquippedAbilities();
        AbilityManager.refreshPlayers();
    }

    boolean usable() {
        return context != null && context.valid() && context.clock().running();
    }

    @Override public void pause() {
        AbilityManager.endEquippedAbilities();
        AbilityManager.saveStoredAbilities();
        AbilityManager.refreshPlayers();
    }

    @Override public void resume() {
        AbilityManager.startEquippedAbilities();
        AbilityManager.refreshPlayers();
    }
}
