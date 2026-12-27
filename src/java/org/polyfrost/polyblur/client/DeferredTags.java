package org.polyfrost.polyblur.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Minecraft;
import net.minecraft.unmapped.C_06196994;
import net.minecraft.unmapped.C_16155876;
import net.minecraft.unmapped.C_42232651;
import net.minecraft.unmapped.C_93577926;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.polyfrost.polyblur.client.blur.motion.WorldDepth;
import java.nio.FloatBuffer;
import java.util.ArrayList;

/** Client render thread only. Draw into the blurred colour texture with the pre-blur world depth. */
public final class DeferredTags {
    private static final int DRAW = 0x8CA9, DRAW_BINDING = 0x8CA6, TEX = 0x0DE1;
    private static final int VIEW = 0x1700, PROJECTION = 0x1701;
    private static final ArrayList<Tag> tags = new ArrayList<>();
    private static boolean collecting, prepared, late, unsupported;
    private static int framebuffer;
    private static long checked = -1; // attachments that already passed the status check
    private record Tag(Operation<Void> draw, C_42232651 entity, String text,
                       double x, double y, double z, int range) {
        void replay() { draw.call(entity,text,x,y,z,range); }
    }

    public static void begin() {
        reset();
        PolyBlurConfig cfg = PolyBlurConfig.INSTANCE;
        collecting = !unsupported && cfg.isEnabled() && cfg.getBlurType()!=0
                && !cfg.getBlurNametags() && C_16155876.f_87214299;
        late = collecting && cfg.getBlurType()==1 && cfg.getBlurHand();
    }
    public static boolean enqueue(Operation<Void> draw,C_42232651 entity,String text,
                                  double x,double y,double z,int range) {
        if (!collecting) return false;
        if (tags.isEmpty() && !TagState.available()) {
            unsupported=true;
            collecting=false;
            System.err.println("[PolyBlur] Cannot isolate nametag lighting. Using normal nametag rendering.");
            return false;
        }
        tags.add(new Tag(draw,entity,text,x,y,z,range));
        return true;
    }
    public static boolean pending() { return !tags.isEmpty(); }

    // Called immediately after captureWorld, before postprocessing can clear depth.
    public static void prepare() {
        collecting = false;
        if (!pending()) return;
        int previous = GL11.glGetInteger(DRAW_BINDING);
        try {
            if (framebuffer==0) framebuffer = GL30.glGenFramebuffers();
            if (framebuffer!=0) {
                GL30.glBindFramebuffer(DRAW,framebuffer);
                C_06196994 target = Minecraft.m_20213497().m_17688331();
                int color = target.f_20238287;
                int depth = WorldDepth.INSTANCE.getTextureId();
                GL30.glFramebufferTexture2D(DRAW,0x8CE0,TEX,color,0);
                GL30.glFramebufferTexture2D(DRAW,0x8D00,TEX,depth,0);
                long key = ((long)color << 48) ^ ((long)depth << 32)
                        ^ ((long)target.f_18064323 << 16) ^ target.f_76989541;
                prepared = key == checked || GL30.glCheckFramebufferStatus(DRAW)==0x8CD5;
                if (prepared) checked = key;
            }
        } catch (LinkageError | IllegalStateException unavailable) {
            prepared = false;
        } finally {
            if (framebuffer!=0) GL30.glBindFramebuffer(DRAW,previous);
        }
        if (!prepared) {
            unsupported=true;
            System.err.println("[PolyBlur] Cannot attach world depth. Using normal nametag rendering.");
            replay();
        }
    }

    // Immediately follows MotionBlur.render, before the hybrid hand snapshot if present.
    public static void finish() {
        collecting = false;
        if (!pending()) return;
        if (!prepared) { replay(); return; }
        int previous = GL11.glGetInteger(DRAW_BINDING);
        int mode = GL11.glGetInteger(0x0BA0);
        GL30.glBindFramebuffer(DRAW,framebuffer);
        GL11.glMatrixMode(PROJECTION);
        GL11.glPushMatrix();
        GL11.glMatrixMode(VIEW);
        GL11.glPushMatrix();
        try {
            GL11.glMatrixMode(PROJECTION);
            load(C_93577926.f_04121695);
            GL11.glMatrixMode(VIEW);
            load(C_93577926.f_67310505);
            replay();
        } finally {
            GL11.glMatrixMode(VIEW);
            GL11.glPopMatrix();
            GL11.glMatrixMode(PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(mode);
            GL30.glBindFramebuffer(DRAW,previous);
            reset();
        }
    }

    private static void load(FloatBuffer matrix) {
        GL11.glLoadMatrixf(matrix.duplicate().rewind());
    }
    public static void endPass() {
        collecting=false;
        if (!late || !prepared) finish();
    }
    public static void endFrame() { finish(); }
    private static void replay() {
        collecting=false;
        boolean saved=TagState.push();
        try { for (Tag tag : tags) tag.replay(); }
        finally {
            try { if(saved) TagState.pop(); }
            finally { reset(); }
        }
    }
    private static void reset() {
        tags.clear();
        collecting=prepared=late=false;
    }
}
