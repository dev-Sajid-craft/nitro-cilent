package larppvp.mixin;

import net.minecraft.class_312;
import org.lwjgl.glfw.GLFW;
import larppvp.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_312.class, remap = false)
public class MouseMixin {
    @Inject(method = "method_1601(JIII)V", at = @At("HEAD"), remap = false, require = 0)
    private void larppvp$click(long window, int button, int action, int mods, CallbackInfo ci) {
        if (action == GLFW.GLFW_PRESS) Hud.click(button);
    }
}
