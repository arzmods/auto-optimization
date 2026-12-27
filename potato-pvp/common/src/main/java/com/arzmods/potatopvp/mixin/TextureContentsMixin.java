package com.arzmods.potatopvp.mixin;

import com.arzmods.potatopvp.PotatoConfig;
import com.arzmods.potatopvp.PotatoPvP;
import com.arzmods.potatopvp.client.PotatoTextures;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Reduces textures that live outside a texture atlas - in practice, the end
 * crystal's, textures/entity/end_crystal/end_crystal.png.
 *
 * <p>26.3 loaded these through SimpleTexture, which 26.4 removed. Every
 * standalone texture is still decoded by the static
 * {@link TextureContents#load}, whoever asks for it, so hooking the loader
 * rather than any one caller survives the next such reshuffle too.
 *
 * <p>Player skins, mob textures and the interface all pass through here as
 * well. What is actually changed is left to the same filter the atlas path
 * uses, which today means end crystals and nothing else.
 */
@Mixin(TextureContents.class)
public class TextureContentsMixin {

    @Unique
    private static boolean potatopvp$announced;

    @Inject(
            method = "load(Lnet/minecraft/server/packs/resources/ResourceProvider;"
                    + "Lnet/minecraft/resources/Identifier;)"
                    + "Lnet/minecraft/client/renderer/texture/TextureContents;",
            at = @At("RETURN"),
            require = 0)
    private static void potatopvp$reduceStandalone(ResourceProvider provider, Identifier id,
                                                   CallbackInfoReturnable<TextureContents> cir) {
        try {
            if (!potatopvp$announced) {
                potatopvp$announced = true;
                PotatoPvP.LOGGER.info("[Potato PvP] standalone texture hook active (first: {})", id);
            }
            TextureContents contents = cir.getReturnValue();
            if (contents == null) {
                return;
            }
            NativeImage image = contents.image();
            if (image == null) {
                return;
            }
            // A standalone texture is a single frame, so its frame size is its size.
            PotatoTextures.degrade(id, image.getWidth(), image.getHeight(), image,
                    PotatoConfig.textures(), "standalone");
        } catch (Throwable t) {
            PotatoPvP.LOGGER.warn("[Potato PvP] Skipped reducing a standalone texture", t);
        }
    }
}
