package net.mat0u5.lifeseries.mixin;

import dev.kikugie.fletching_table.annotation.MixinEnvironment;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors.SponsorMemory;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BlockItem.class, priority = 1)
@MixinEnvironment(type = MixinEnvironment.Env.MAIN)
public abstract class BlockItemMixin {

    @Inject(method = "place", at = @At("RETURN"))
    private void rememberPlacedBlock(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (LifeSeries.isClientOrDisabled()) return;
        else if (!LifeSeries.isSeason(Seasons.WILD_LIFE) && !LifeSeries.isSeason(Seasons.CUSTOM_LIFE)) return;
        else if (!cir.getReturnValue().consumesAction()) return;

        if (!(context.getPlayer() instanceof ServerPlayer player)) return;

        String block = BuiltInRegistries.BLOCK
                .getKey(((BlockItem) (Object) this).getBlock())
                .toString();
        SponsorMemory.recordPlacement(player.getUUID(), block);
    }
}
