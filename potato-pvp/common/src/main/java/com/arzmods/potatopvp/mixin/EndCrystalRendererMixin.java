package com.arzmods.potatopvp.mixin;

import com.arzmods.potatopvp.PotatoPvP;
import com.arzmods.potatopvp.client.PotatoAnimations;
import net.minecraft.client.renderer.entity.EndCrystalRenderer;
import net.minecraft.client.renderer.entity.state.EndCrystalRenderState;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Slows or stops the end crystal spin and bob, for crystal PvP.
 *
 * <p>Both come from one number: the age the crystal's render state carries.
 * The model turns by that age and {@link EndCrystalRenderer#getY(float)} bobs
 * by it, so scaling it is enough. The hitbox, the beam target and the
 * explosion are untouched - a frozen crystal still sits where you placed it.
 *
 * <p>This has to run at the end of the crystal renderer's own
 * extractRenderState, not the base entity renderer's. The crystal version
 * calls super first and then sets the age itself from the crystal's tick
 * counter, so anything done to the age inside super is overwritten one
 * instruction later - which is exactly why the previous version of this hook
 * had no visible effect.
 */
@Mixin(EndCrystalRenderer.class)
public class EndCrystalRendererMixin {

    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/entity/boss/enderdragon/EndCrystal;"
                    + "Lnet/minecraft/client/renderer/entity/state/EndCrystalRenderState;F)V",
            at = @At("RETURN"),
            require = 0)
    private void potatopvp$slowCrystal(EndCrystal crystal, EndCrystalRenderState state, float partialTick,
                                       CallbackInfo ci) {
        try {
            state.ageInTicks = PotatoAnimations.crystalAge(state.ageInTicks);
        } catch (Throwable t) {
            PotatoPvP.LOGGER.warn("[Potato PvP] Could not slow a crystal", t);
        }
    }
}
