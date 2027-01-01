package net.mat0u5.lifeseries.client.compatibilities;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.InBetweenManager;
import net.minecraft.client.player.LocalPlayer;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Keeps Iris / Oculus shader packs turned off while the player is in the In-Between, and turns them back on afterwards.
 * Shaders the player had off are left off. Does nothing without Iris or Oculus.
 */
public class ShaderCompatibility {
	// CLARIFICATION: Iris saves the toggle to its own config, so the marker lets a later launch turn shaders back on after a crash
	private static final Path MARKER = Path.of("./config/lifeseries/client/shaders_disabled_in_between");
	private static boolean disabledByMod = Files.exists(MARKER);
	private static boolean available = true;

	public static void tick(@Nullable LocalPlayer player) {
		if (!LifeSeries.modDisabled() && InBetweenManager.isInInBetween(player)) disable();
		else restore();
	}

	public static void restore() {
		if (!disabledByMod || !setShadersEnabled(true)) return;
		setDisabledByMod(false);
	}

	private static void disable() {
		if (!areShadersEnabled()) return;
		setDisabledByMod(true);
		setShadersEnabled(false);
	}

	private static boolean areShadersEnabled() {
		if (!available) return false;
		try {
			Method method = Class
					.forName("net.irisshaders.iris.api.v0.IrisApiConfig")
					.getMethod("areShadersEnabled");
			return (boolean) method.invoke(getIrisConfig());
		} catch (ClassNotFoundException e) {
			available = false;
		} catch (ReflectiveOperationException e) {
			onError(e);
		}
		return false;
	}

	private static boolean setShadersEnabled(boolean enabled) {
		if (!available) return false;
		try {
			Class
					.forName("net.irisshaders.iris.api.v0.IrisApiConfig")
					.getMethod("setShadersEnabledAndApply", boolean.class)
					.invoke(getIrisConfig(), enabled);
			return true;
		} catch (ClassNotFoundException e) {
			available = false;
		} catch (ReflectiveOperationException e) {
			onError(e);
		}
		return false;
	}

	private static Object getIrisConfig() throws ReflectiveOperationException {
		Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
		Object instance = api
				.getMethod("getInstance")
				.invoke(null);
		return api
				.getMethod("getConfig")
				.invoke(instance);
	}

	private static void onError(ReflectiveOperationException e) {
		available = false;
		LifeSeries.LOGGER.error("Failed to toggle shaders through the Iris API", e);
	}

	private static void setDisabledByMod(boolean disabled) {
		disabledByMod = disabled;
		try {
			if (disabled) {
				Files.createDirectories(MARKER.getParent());
				Files.writeString(MARKER, "");
			}
			else Files.deleteIfExists(MARKER);
		} catch (IOException e) {
			LifeSeries.LOGGER.error("Failed to update {}", MARKER, e);
		}
	}
}
