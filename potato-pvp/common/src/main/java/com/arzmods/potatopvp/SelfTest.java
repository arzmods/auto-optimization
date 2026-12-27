package com.arzmods.potatopvp;

import com.arzmods.potatopvp.client.ParticleFilter;
import com.arzmods.potatopvp.client.PotatoAnimations;
import com.arzmods.potatopvp.client.PotatoTextures;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.Identifier;

import java.lang.reflect.Constructor;

/**
 * A self-check that runs the mod's real logic against the real game classes
 * and compares the results with what the mod promises.
 *
 * <p>It only runs when the JVM is started with {@code -Dpotatopvp.selftest=true},
 * which nothing but the development launch configuration does - players never
 * see it. It exists because a build that compiles proves very little about a
 * mod made of mixins, and the CI machine cannot open a game window.
 *
 * <p>Every line it writes starts with "SELFTEST", and it finishes with a single
 * PASS or FAIL line.
 */
public final class SelfTest {

    private static int failures;

    private SelfTest() {
    }

    public static void runIfRequested() {
        if (!Boolean.getBoolean("potatopvp.selftest")) {
            return;
        }
        failures = 0;
        log("starting");
        loadHookTargets();
        crystalAnimation();
        particles();
        textures();
        log(failures == 0 ? "PASS" : "FAIL - " + failures + " check(s) failed");
    }

    /** Loading a class is what makes Mixin transform it, so this puts every hook on record. */
    private static void loadHookTargets() {
        String[] targets = {
                "net.minecraft.client.renderer.entity.EndCrystalRenderer",
                "net.minecraft.client.renderer.texture.SpriteContents",
                "net.minecraft.client.particle.ParticleEngine",
                "net.minecraft.client.renderer.texture.TextureContents",
        };
        for (String target : targets) {
            try {
                Class.forName(target, false, SelfTest.class.getClassLoader());
                log("loaded hook target " + target);
            } catch (Throwable t) {
                fail("could not load hook target " + target + ": " + t);
            }
        }
    }

    private static void crystalAnimation() {
        QualityLevel saved = PotatoConfig.animations();
        try {
            PotatoConfig.setAnimations(QualityLevel.NONE);
            check("crystal age on None is 0 (dead still)", PotatoAnimations.crystalAge(100F) == 0F);
            PotatoConfig.setAnimations(QualityLevel.MINIMUM);
            check("crystal age on Minimum is a fifth (slow turn)", PotatoAnimations.crystalAge(100F) == 20F);
            PotatoConfig.setAnimations(QualityLevel.MEDIUM);
            check("crystal age on Medium is untouched", PotatoAnimations.crystalAge(100F) == 100F);
        } finally {
            PotatoConfig.setAnimations(saved);
        }
    }

    private static void particles() {
        QualityLevel saved = PotatoConfig.particles();
        try {
            ParticleOptions crit = particle("CRIT");
            ParticleOptions smoke = particle("SMOKE");
            ParticleOptions gust = particle("GUST");
            ParticleOptions explosion = particle("EXPLOSION");
            ParticleOptions totem = particle("TOTEM_OF_UNDYING");
            if (crit == null || smoke == null || gust == null || explosion == null || totem == null) {
                return; // already reported
            }

            PotatoConfig.setParticles(QualityLevel.NONE);
            check("None blocks crits", !ParticleFilter.allows(crit));
            check("None blocks smoke", !ParticleFilter.allows(smoke));

            PotatoConfig.setParticles(QualityLevel.MINIMUM);
            check("Minimum keeps crits", ParticleFilter.allows(crit));
            check("Minimum keeps explosions", ParticleFilter.allows(explosion));
            check("Minimum blocks ambient smoke", !ParticleFilter.allows(smoke));
            check("Minimum blocks the mace/wind gust", !ParticleFilter.allows(gust));
            boolean first = ParticleFilter.allows(totem);
            boolean second = ParticleFilter.allows(totem);
            boolean third = ParticleFilter.allows(totem);
            check("Minimum lets exactly 2 totem particles through", first && second && !third);

            PotatoConfig.setParticles(QualityLevel.MEDIUM);
            check("Medium keeps crits", ParticleFilter.allows(crit));
            check("Medium keeps the mace/wind gust", ParticleFilter.allows(gust));
            check("Medium blocks ambient smoke", !ParticleFilter.allows(smoke));
        } finally {
            PotatoConfig.setParticles(saved);
        }
    }

    private static void textures() {
        NativeImage block = image();
        NativeImage item = image();
        NativeImage crystal = image();
        NativeImage blockMinimum = image();
        if (block == null || item == null || crystal == null || blockMinimum == null) {
            return; // already reported
        }
        try {
            fill(block);
            block.setPixel(3, 3, 0x00000000); // a transparent hole, like a leaf texture has
            fill(item);
            fill(crystal);
            fill(blockMinimum);

            PotatoTextures.degrade(id("block/stone"), 16, 16, block, QualityLevel.NONE, "selftest");
            check("None turns a block texture into one flat colour", uniformOpaque(block, 0, 0, 16, 16));
            check("None keeps transparent pixels transparent", ((block.getPixel(3, 3) >>> 24) & 0xFF) == 0);

            PotatoTextures.degrade(id("item/end_crystal"), 16, 16, item, QualityLevel.NONE, "selftest");
            check("the hotbar crystal icon is never touched", unchanged(item));

            PotatoTextures.degrade(id("textures/entity/end_crystal/end_crystal.png"), 16, 16, crystal,
                    QualityLevel.NONE, "selftest");
            check("None flattens the end crystal entity texture", uniformOpaque(crystal, 0, 0, 16, 16));

            PotatoTextures.degrade(id("block/stone"), 16, 16, blockMinimum, QualityLevel.MINIMUM, "selftest");
            boolean quadrants = uniformOpaque(blockMinimum, 0, 0, 8, 8) && uniformOpaque(blockMinimum, 8, 0, 16, 8)
                    && uniformOpaque(blockMinimum, 0, 8, 8, 16) && uniformOpaque(blockMinimum, 8, 8, 16, 16);
            check("Minimum turns a block texture into a 2x2 grid", quadrants
                    && blockMinimum.getPixel(0, 0) != blockMinimum.getPixel(15, 15));
        } catch (Throwable t) {
            fail("texture checks threw " + t);
        } finally {
            close(block);
            close(item);
            close(crystal);
            close(blockMinimum);
        }
    }

    // ---- helpers ----------------------------------------------------------

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("minecraft", path);
    }

    private static ParticleOptions particle(String field) {
        try {
            return (ParticleOptions) Class.forName("net.minecraft.core.particles.ParticleTypes")
                    .getField(field).get(null);
        } catch (Throwable t) {
            fail("could not read particle " + field + ": " + t);
            return null;
        }
    }

    /** A blank 16x16 image, found by shape so a constructor change cannot break the test itself. */
    private static NativeImage image() {
        try {
            for (Constructor<?> constructor : NativeImage.class.getConstructors()) {
                Class<?>[] p = constructor.getParameterTypes();
                if (p.length == 3 && p[0] == int.class && p[1] == int.class && p[2] == boolean.class) {
                    return (NativeImage) constructor.newInstance(16, 16, false);
                }
            }
            fail("NativeImage has no (int, int, boolean) constructor");
        } catch (Throwable t) {
            fail("could not create a NativeImage: " + t);
        }
        return null;
    }

    /** A distinct, fully opaque colour per pixel, so any averaging is visible. */
    private static void fill(NativeImage image) {
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                image.setPixel(x, y, expected(x, y));
            }
        }
    }

    private static int expected(int x, int y) {
        return 0xFF000000 | (x * 16) << 16 | (y * 16) << 8 | 0x40;
    }

    private static boolean unchanged(NativeImage image) {
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                if (image.getPixel(x, y) != expected(x, y)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Every opaque pixel in the rectangle has the same colour. */
    private static boolean uniformOpaque(NativeImage image, int fromX, int fromY, int toX, int toY) {
        Integer colour = null;
        for (int y = fromY; y < toY; y++) {
            for (int x = fromX; x < toX; x++) {
                int pixel = image.getPixel(x, y);
                if (((pixel >>> 24) & 0xFF) == 0) {
                    continue;
                }
                if (colour == null) {
                    colour = pixel;
                } else if (colour != pixel) {
                    return false;
                }
            }
        }
        return colour != null;
    }

    private static void close(NativeImage image) {
        try {
            if (image != null) {
                ((AutoCloseable) image).close();
            }
        } catch (Throwable ignored) {
            // nothing useful to do in a test
        }
    }

    private static void check(String what, boolean ok) {
        if (ok) {
            log("ok   " + what);
        } else {
            fail(what);
        }
    }

    private static void fail(String what) {
        failures++;
        PotatoPvP.LOGGER.error("SELFTEST FAIL " + what);
    }

    private static void log(String what) {
        PotatoPvP.LOGGER.info("SELFTEST " + what);
    }
}
