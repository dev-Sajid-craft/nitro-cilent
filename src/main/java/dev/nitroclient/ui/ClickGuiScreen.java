package dev.nitroclient.ui;

import dev.nitroclient.core.Config;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.ModuleManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Main menu (Right Shift by default). One column per category. Click a module to toggle it,
 * click the "..." button next to it to open its settings.
 * Built only from standard buttons so it does not depend on low-level mouse/keyboard event classes.
 */
public class ClickGuiScreen extends Screen {
    private static final int COLUMN_WIDTH = 130;
    private static final int GAP = 8;
    private static final int ROW_HEIGHT = 22;
    private static final int TOP = 34;

    private final List<Button> toggleButtons = new ArrayList<>();
    private final List<Module> toggleModules = new ArrayList<>();

    public ClickGuiScreen() {
        super(Component.literal("Nitro Client"));
    }

    @Override
    protected void init() {
        toggleButtons.clear();
        toggleModules.clear();

        Module.Category[] categories = Module.Category.values();
        int totalWidth = categories.length * COLUMN_WIDTH + (categories.length - 1) * GAP;
        int startX = (this.width - totalWidth) / 2;

        for (int c = 0; c < categories.length; c++) {
            int x = startX + c * (COLUMN_WIDTH + GAP);
            int y = TOP + 14;
            for (Module module : ModuleManager.all()) {
                if (module.category() != categories[c]) {
                    continue;
                }
                Button toggle = Button.builder(label(module), button -> {
                    module.toggle();
                    button.setMessage(label(module));
                }).bounds(x, y, COLUMN_WIDTH - 24, 20).build();
                this.addRenderableWidget(toggle);
                toggleButtons.add(toggle);
                toggleModules.add(module);

                if (!module.settings().isEmpty()) {
                    this.addRenderableWidget(Button.builder(Component.literal("..."),
                            button -> this.minecraft.gui.setScreen(new ModuleSettingsScreen(module, this)))
                            .bounds(x + COLUMN_WIDTH - 22, y, 22, 20).build());
                }
                y += ROW_HEIGHT;
            }
        }

        this.addRenderableWidget(Button.builder(Component.literal("Close"), button -> this.onClose())
                .bounds(this.width / 2 - 40, this.height - 28, 80, 20).build());
    }

    private static Component label(Module module) {
        String state = module.isEnabled() ? "\u00a7aON" : "\u00a7cOFF";
        return Component.literal(module.name() + "  " + state);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        graphics.text(this.font, "Nitro Client", this.width / 2 - this.font.width("Nitro Client") / 2, 10, 0xFF55FFFF, true);

        Module.Category[] categories = Module.Category.values();
        int totalWidth = categories.length * COLUMN_WIDTH + (categories.length - 1) * GAP;
        int startX = (this.width - totalWidth) / 2;
        for (int c = 0; c < categories.length; c++) {
            int x = startX + c * (COLUMN_WIDTH + GAP);
            graphics.text(this.font, categories[c].label(), x, TOP, 0xFFFFFFFF, true);
        }

        // Tooltip-style description of the hovered module.
        for (int i = 0; i < toggleButtons.size(); i++) {
            Button b = toggleButtons.get(i);
            if (mouseX >= b.getX() && mouseX < b.getX() + b.getWidth() && mouseY >= b.getY() && mouseY < b.getY() + b.getHeight()) {
                String text = toggleModules.get(i).description();
                graphics.text(this.font, text, this.width / 2 - this.font.width(text) / 2, this.height - 46, 0xFFAAAAAA, true);
                break;
            }
        }
    }

    @Override
    public void onClose() {
        Config.save();
        this.minecraft.gui.setScreen(null);
    }
}
