package dev.nitroclient.ui;

import dev.nitroclient.core.Config;
import dev.nitroclient.core.Module;
import dev.nitroclient.core.Setting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Settings for one module. Toggles flip on click; numbers have - and + buttons. */
public class ModuleSettingsScreen extends Screen {
    private final Module module;
    private final Screen parent;

    public ModuleSettingsScreen(Module module, Screen parent) {
        super(Component.literal(module.name() + " settings"));
        this.module = module;
        this.parent = parent;
    }

    @Override
    protected void init() {
        int rowWidth = 220;
        int x = this.width / 2 - rowWidth / 2;
        int y = 44;

        for (Setting setting : module.settings()) {
            if (setting.isToggle()) {
                this.addRenderableWidget(Button.builder(label(setting), button -> {
                    setting.flip();
                    button.setMessage(label(setting));
                }).bounds(x, y, rowWidth, 20).build());
            } else {
                Button valueButton = Button.builder(label(setting), button -> {
                }).bounds(x + 24, y, rowWidth - 48, 20).build();
                valueButton.active = false;
                this.addRenderableWidget(valueButton);

                this.addRenderableWidget(Button.builder(Component.literal("-"), button -> {
                    setting.nudge(-1);
                    valueButton.setMessage(label(setting));
                }).bounds(x, y, 20, 20).build());

                this.addRenderableWidget(Button.builder(Component.literal("+"), button -> {
                    setting.nudge(1);
                    valueButton.setMessage(label(setting));
                }).bounds(x + rowWidth - 20, y, 20, 20).build());
            }
            y += 24;
        }

        this.addRenderableWidget(Button.builder(Component.literal("Back"), button -> this.onClose())
                .bounds(this.width / 2 - 40, Math.min(y + 8, this.height - 28), 80, 20).build());
    }

    private static Component label(Setting setting) {
        String value = setting.isToggle() ? (setting.asBool() ? "\u00a7aON" : "\u00a7cOFF") : setting.display();
        return Component.literal(setting.name() + ": " + value);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        String title = module.name();
        graphics.text(this.font, title, this.width / 2 - this.font.width(title) / 2, 16, 0xFF55FFFF, true);
        String desc = module.description();
        graphics.text(this.font, desc, this.width / 2 - this.font.width(desc) / 2, 28, 0xFFAAAAAA, true);
    }

    @Override
    public void onClose() {
        Config.save();
        this.minecraft.gui.setScreen(parent);
    }
}
