package org.polyfrost.polyblur.client;

import java.lang.reflect.Field;
import java.nio.FloatBuffer;
import net.minecraft.unmapped.C_37221331;
import net.minecraft.unmapped.C_93577926;
import org.polyfrost.polyblur.client.blur.motion.WorldCamera;
import org.polyfrost.polyblur.client.blur.motion.WorldDepth;
import kotlin.ranges.IntRange;
import net.minecraft.client.Minecraft;
import net.minecraft.unmapped.C_06196994;
import net.minecraft.unmapped.C_37925375;
import net.minecraft.unmapped.C_64800512;
import org.polyfrost.polyblur.client.blur.motion.MotionVelocity;
import org.polyfrost.polyblur.client.blur.phosphor.PhosphorBlurKt;
import org.lwjgl.opengl.GL11;

/** Feeds the blur shaders each frame and owns the small hooks the patcher inserts. */
public final class BlurHooks {
    private static final int TEXTURE_2D = 0x0DE1, WIDTH = 0x1000, HEIGHT = 0x1001,
            RGBA = 0x1908, FLOAT = 0x1406, RGBA16F = 0x881A;
    private static C_64800512 upgraded;

    /**
     * Gamma-encoded dark colours do not survive 8-bit storage, so the blur's two working
     * targets become half float. They are the blur pass's input and output. They are found
     * by field type, which avoids depending on field names.
     */
    private static void useHalfFloat(C_64800512 chain) {
        if (chain == upgraded) return; // a resize builds a new chain
        upgraded = chain;
        try {
            for (int pass = 1; pass <= 2; pass++) {
            C_37221331 blur = (C_37221331) chain.f_43174688.get(pass);
            blur.m_53998143().m_91541331("DepthSampler", WorldDepth.INSTANCE.getTextureId());
            for (Field field : blur.getClass().getDeclaredFields()) {
                if (field.getType() != C_06196994.class) continue;
                field.setAccessible(true);
                C_37925375.m_20466433(((C_06196994) field.get(blur)).f_20238287);
                int width = GL11.glGetTexLevelParameteri(TEXTURE_2D, 0, WIDTH);
                int height = GL11.glGetTexLevelParameteri(TEXTURE_2D, 0, HEIGHT);
                GL11.glTexImage2D(TEXTURE_2D, 0, RGBA16F, width, height, 0, RGBA, FLOAT, null);
            }
            }
            C_37925375.m_20466433(0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("PolyBlur could not upgrade its blur buffers", e);
        }
    }

    /** 100% highlight strength = gamma 2.5.  */
    public static void apply(C_64800512 chain) {
        useHalfFloat(chain);
        playerMask(chain);
        float[] m = MotionVelocity.INSTANCE.getReproj();
        boolean moving = MotionVelocity.INSTANCE.getUsesDepth()
                || m[1] != 0 || m[2] != 0 || m[3] != 0 || m[5] != 0 || m[6] != 0 || m[7] != 0;
        float gamma = moving ? 1f + PolyBlurConfig.INSTANCE.getHighlightStrength() / 100f * 1.5f : 1f;
        PhosphorBlurKt.setUniform(chain, "Threshold", PolyBlurConfig.INSTANCE.getBlurThreshold());
        float boost = moving ? Math.min(PolyBlurConfig.INSTANCE.getHighlightBoost(), 255f) / 100f * 15f : 0f;
        PhosphorBlurKt.setUniform(chain, "Boost", boost);
        PhosphorBlurKt.setUniform(chain, "Softness", PolyBlurConfig.INSTANCE.getShutterSoftness() / 100f);
        PhosphorBlurKt.setUniform(chain, "Trail", PolyBlurConfig.INSTANCE.getTrailFade() / 100f);
        PhosphorBlurKt.setUniform(chain, "Gamma", gamma);
        PhosphorBlurKt.setUniform(chain, "InvGamma", 1f / gamma);
    }

    private static final double IDLE_SECONDS = 0.012, STILL = 1e-6;
    private static final double[] idle = new double[2];

    /**
     * Ends the smoother's tail once input has really stopped. The wait bridges the empty
     * frames between mouse reports when the frame rate is higher than the polling rate.
     * Rotation (0..2) and translation (3..5) are tracked separately.
     */
    public static void stopWhenIdle(double[] first, double[] second, double[] movement, double seconds) {
        for (int group = 0; group < 2; group++) {
            int at = group * 3;
            boolean still = Math.abs(movement[at]) < STILL && Math.abs(movement[at + 1]) < STILL
                    && Math.abs(movement[at + 2]) < STILL;
            idle[group] = still ? idle[group] + seconds : 0;
            if (idle[group] < IDLE_SECONDS) continue;
            for (int i = at; i < at + 3; i++) first[i] = second[i] = 0;
        }
    }

    private static boolean thirdPerson() {
        return Minecraft.m_20213497().f_58088711.f_33865429 != 0;
    }

    /** The player mask needs depth in third person even when nothing else does. */
    public static boolean needsDepth(boolean parallax) {
        return parallax || thirdPerson() || DeferredTags.pending();
    }

    private static void playerMask(C_64800512 chain) {
        boolean third = thirdPerson();
        PhosphorBlurKt.setUniform(chain, "HasPlayer", third ? 1f : 0f);
        if (!third) return;

        // lets the shader turn a pixel and its depth back into a position around the player
        FloatBuffer view = C_93577926.f_67310505, projection = C_93577926.f_04121695;
        for (int axis = 0; axis < 3; axis++) {
            for (int row = 0; row < 3; row++) {
                PhosphorBlurKt.setUniform(chain, "View" + axis + row, view.get(axis * 4 + row));
            }
            PhosphorBlurKt.setUniform(chain, "Eye" + axis, view.get(12 + axis));
        }
        PhosphorBlurKt.setUniform(chain, "TanX", 1f / projection.get(0));
        PhosphorBlurKt.setUniform(chain, "TanY", 1f / projection.get(5));
        PhosphorBlurKt.setUniform(chain, "DepthScale", WorldCamera.INSTANCE.getDepthScale());
        PhosphorBlurKt.setUniform(chain, "DepthBias", WorldCamera.INSTANCE.getDepthBias());

        float left = 1f, right = 0f, bottom = 1f, top = 0f;
        for (int corner = 0; corner < 8; corner++) {
            float x = (corner & 1) == 0 ? -0.65f : 0.65f, y = (corner & 2) == 0 ? 0.02f : 2.15f;
            float z = (corner & 4) == 0 ? -0.65f : 0.65f;
            float vx = view.get(0) * x + view.get(4) * y + view.get(8) * z + view.get(12);
            float vy = view.get(1) * x + view.get(5) * y + view.get(9) * z + view.get(13);
            float distance = -(view.get(2) * x + view.get(6) * y + view.get(10) * z + view.get(14));
            if (distance < 0.05f) { // partly behind the camera: test the whole screen
                left = bottom = 0f;
                right = top = 1f;
                break;
            }
            float u = vx * projection.get(0) / distance * 0.5f + 0.5f;
            float v = vy * projection.get(5) / distance * 0.5f + 0.5f;
            left = Math.min(left, u);
            right = Math.max(right, u);
            bottom = Math.min(bottom, v);
            top = Math.max(top, v);
        }
        // a small margin covers the view bobbing that is not part of these matrices
        PhosphorBlurKt.setUniform(chain, "BoxLeft", left - 0.05f);
        PhosphorBlurKt.setUniform(chain, "BoxRight", right + 0.05f);
        PhosphorBlurKt.setUniform(chain, "BoxBottom", bottom - 0.05f);
        PhosphorBlurKt.setUniform(chain, "BoxTop", top + 0.05f);
    }

    private static boolean moving() {
        float[] m = MotionVelocity.INSTANCE.getReproj();
        return MotionVelocity.INSTANCE.getUsesDepth()
                || m[1] != 0 || m[2] != 0 || m[3] != 0 || m[5] != 0 || m[6] != 0 || m[7] != 0;
    }

    public static void process(C_64800512 chain, IntRange passes, int flags, Object marker) {
        // Queued nametags are replayed with the render state these passes leave behind, so
        // they must still run then. Hybrid keeps running for its hand layer.
        if (PolyBlurConfig.INSTANCE.getBlurType() == 1 && !DeferredTags.pending() && !moving()) return;
        PhosphorBlurKt.processLegacy$default(chain, passes, flags, marker);
    }


}
