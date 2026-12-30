package net.mat0u5.lifeseries.client.features.abilities;

import net.mat0u5.lifeseries.network.packets.simple.SimplePackets;
import net.mat0u5.lifeseries.registries.EffectRegistry;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.Abilities;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.AirJumpAbility;
import net.mat0u5.lifeseries.utils.player.JumpPhysics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

public class AirJumpClient {
	private static final double GROUND_MARGIN = 0.6; // A step: ledges, slabs and the last moment of a fall count as ground
	private static boolean wasJumping = true;
	private static boolean wasOnGround = true;
	private static boolean airJumped = false;

	public static void tick(LocalPlayer player) {
		//? if <= 1.21 {
		/*boolean jumping = player.input.jumping;
		*///?} else {
		boolean jumping = player.input.keyPresses.jump();
		//?}
		boolean pressed = jumping && !wasJumping;
		wasJumping = jumping;
		boolean leftGround = wasOnGround;
		wasOnGround = player.onGround();
		if (player.onGround() || player.isInWater() || player.isInLava() || player.onClimbable()) airJumped = false;
		if (!pressed || leftGround || airJumped || !canAirJump(player) || !AbilityChargesClient.hasCharge(Abilities.AIR_JUMP)) return;
		SimplePackets.AIR_JUMP.sendToServer();
		if (!AbilityChargesClient.tryUse(Abilities.AIR_JUMP, player)) return;
		player.jumpFromGround();
		raiseJump(player);
		airJumped = true;
	}

	private static void raiseJump(LocalPlayer player) {
		int height = AirJumpAbility.HEIGHT.get();
		if (height <= 1) return;
		Vec3 movement = player.getDeltaMovement();
		double peak = JumpPhysics.peakHeight(movement.y) + height - 1;
		player.setDeltaMovement(movement.x, JumpPhysics.velocityForPeak(peak), movement.z);
	}

	private static boolean canAirJump(LocalPlayer player) {
		if (player.onGround() || player.isInWater() || player.isInLava() || player.onClimbable()) return false;
		if (player.isPassenger() || player.isFallFlying() || player.isSpectator() || player.getAbilities().mayfly) return false;
		if (EffectRegistry.hasStickyFeet(player)) return false;
		return !isNearGround(player);
	}

	private static boolean isNearGround(LocalPlayer player) {
		return !player.level().noCollision(player, player.getBoundingBox().move(0, -GROUND_MARGIN, 0));
	}

	public static void reset() {
		wasJumping = true;
		wasOnGround = true;
		airJumped = false;
	}
}
