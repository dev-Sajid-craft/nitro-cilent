package larppvp;

import net.minecraft.class_310;
import org.lwjgl.opengl.*;

/** Frame blending: draws the previous frame faintly over the new one, before the HUD. */
public final class MotionBlur {
    private static int texture, width, height;
    private static boolean hasPrevious;
    private static long lastNanos;

    public static void apply(class_310 mc) {
        if (!Config.active(Config.BLUR)) { hasPrevious = false; return; }
        int w = mc.field_1704.method_4489(), h = mc.field_1704.method_4506();
        if (w <= 0 || h <= 0) return;

        long now = System.nanoTime();
        double seconds = (now - lastNanos) / 1.0e9;
        lastNanos = now;
        if (seconds > 0.25) hasPrevious = false; // came back from a pause or loading screen
        // same trail length at any frame rate
        float alpha = (float) Math.pow(Config.BLUR_AMOUNT[Config.blurLevel], seconds * 60.0);

        int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL20.glUseProgram(0);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);

        if (texture == 0) texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        if (w != width || h != height) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glCopyTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB, 0, 0, w, h, 0);
            width = w;
            height = h;
            hasPrevious = false;
        }

        if (hasPrevious) draw(alpha);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
        hasPrevious = true;

        GL11.glPopAttrib();
        GL20.glUseProgram(program);
    }

    private static void draw(float alpha) {
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glDepthMask(false);
        GL11.glColorMask(true, true, true, false);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        int[] modes = {GL11.GL_TEXTURE, GL11.GL_PROJECTION, GL11.GL_MODELVIEW};
        for (int mode : modes) {
            GL11.glMatrixMode(mode);
            GL11.glPushMatrix();
            GL11.glLoadIdentity();
        }
        GL11.glColor4f(1f, 1f, 1f, alpha);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 0); GL11.glVertex2f(-1, -1);
        GL11.glTexCoord2f(1, 0); GL11.glVertex2f(1, -1);
        GL11.glTexCoord2f(1, 1); GL11.glVertex2f(1, 1);
        GL11.glTexCoord2f(0, 1); GL11.glVertex2f(-1, 1);
        GL11.glEnd();
        for (int mode : modes) {
            GL11.glMatrixMode(mode);
            GL11.glPopMatrix();
        }
    }
}
