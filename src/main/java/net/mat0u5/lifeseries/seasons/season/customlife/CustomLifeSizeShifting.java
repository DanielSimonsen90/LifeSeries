package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.SizeShifting;
import net.mat0u5.lifeseries.seasons.season.wildlife.morph.MorphManager;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.other.IdentifierHelper;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.minecraft.server.level.ServerPlayer;
//? if >= 1.21.2 {
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
//?}

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Owns a scale modifier without replacing another mechanic's scale settings. */
final class CustomLifeSizeShifting implements Twist {
    static final String ID = TwistIds.SIZE_SHIFTING;
    private static final double STEP = 0.0015;
    private static final double MIN = 0.25;
    private static final double MAX = 3.0;
    private final CustomLife season;
    private final Map<UUID, Double> factors = new HashMap<>();

    CustomLifeSizeShifting(CustomLife season) {
        this.season = season;
    }

    static boolean supported() {
        //? if >= 1.21.2 {
        return true;
        //?} else {
        /*return false;
        *///?}
    }

    @Override public String id() {
        return ID;
    }

    @Override public void activate(TwistActivationContext context) {
        season.sizeShifting = this;
        context.own(() -> {
            season.sizeShifting = null;
            PlayerUtils.getAllPlayers().forEach(CustomLifeSizeShifting::clear);
        });
        PlayerUtils.getAllPlayers().forEach(this::reattach);
    }

    @Override public void onSessionTick() {
        //? if >= 1.21.2 {
        for (ServerPlayer player : PlayerUtils.getAllPlayers()) {
            if (!eligible(player)) {
                clear(player);
                continue;
            }
            reattach(player);
            if (player.isShiftKeyDown()) resize(player, -STEP);
            else if (player.getLastClientInput().jump() && (player.onGround() || player.isInWater())
                    && !player.isPassenger()) resize(player, STEP);
        }
        //?}
    }

    void reattach(ServerPlayer player) {
        //? if >= 1.21.2 {
        Double factor = factors.get(player.getUUID());
        if (factor != null && eligible(player)) apply(player, factor);
        //?}
    }

    static void clear(ServerPlayer player) {
        //? if >= 1.21.2 {
        var scale = player.getAttribute(Attributes.SCALE);
        if (scale != null && scale.removeModifier(IdentifierHelper.lifeseries(ID))) player.refreshDimensions();
        //?}
    }

    private static boolean eligible(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !((IPlayer) player).ls$isWatcher()
                && !MorphManager.getOrCreateComponent(player).isMorphed();
    }

    //? if >= 1.21.2 {
    void resize(ServerPlayer player, double step) {
        if (!eligible(player)) return;
        var scale = player.getAttribute(Attributes.SCALE);
        if (scale == null) return;
        double current = scale.getValue();
        double target = Math.clamp(current + step, MIN, MAX);
        if (step > 0 && target <= current || step < 0 && target >= current) return;
        if (target > current && !SizeShifting.canGrow(player, current, target)) return;
        double factor = factors.getOrDefault(player.getUUID(), 1.0) * target / current;
        factors.put(player.getUUID(), factor);
        apply(player, factor);
    }

    private static void apply(ServerPlayer player, double factor) {
        var attribute = player.getAttribute(Attributes.SCALE);
        if (attribute == null) return;
        var key = IdentifierHelper.lifeseries(ID);
        var previous = attribute.getModifier(key);
        if (previous != null && previous.amount() == factor - 1) return;
        attribute.removeModifier(key);
        attribute.addTransientModifier(new AttributeModifier(key, factor - 1,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        player.refreshDimensions();
    }
    //?}

    @Override public String saveState() {
        var entries = new LinkedHashMap<UUID, Double>();
        factors.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(entry -> entries.put(entry.getKey(), entry.getValue()));
        return entries.entrySet().stream().map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(java.util.stream.Collectors.joining("\n"));
    }

    @Override public void restoreState(String state) {
        var restored = new HashMap<UUID, Double>();
        state.lines().forEach(line -> {
            String[] fields = line.split("=", 2);
            if (fields.length != 2) throw new IllegalArgumentException("Invalid Size Shifting state");
            UUID player = UUID.fromString(fields[0]);
            double factor = Double.parseDouble(fields[1]);
            if (!Double.isFinite(factor) || factor <= 0 || restored.put(player, factor) != null) {
                throw new IllegalArgumentException("Invalid Size Shifting factor");
            }
        });
        factors.clear();
        factors.putAll(restored);
    }
}
