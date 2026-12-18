package dev.nitroclient.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Thin wrapper around the game's GUI drawing object. If a future Minecraft version renames
 * the drawing class or its methods, this is the only HUD file that needs to change.
 * Colors are ARGB (0xAARRGGBB).
 */
public final class Canvas {
    private final GuiGraphicsExtractor graphics;

    public Canvas(GuiGraphicsExtractor graphics) {
        this.graphics = graphics;
    }

    public void fill(int x1, int y1, int x2, int y2, int argb) {
        graphics.fill(x1, y1, x2, y2, argb);
    }

    public void outline(int x, int y, int width, int height, int argb) {
        graphics.outline(x, y, width, height, argb);
    }

    public void text(String text, int x, int y, int argb) {
        graphics.text(Minecraft.getInstance().font, text, x, y, argb, true);
    }

    public int textWidth(String text) {
        return Minecraft.getInstance().font.width(text);
    }

    public int width() {
        return Minecraft.getInstance().getWindow().getGuiScaledWidth();
    }

    public int height() {
        return Minecraft.getInstance().getWindow().getGuiScaledHeight();
    }
}
