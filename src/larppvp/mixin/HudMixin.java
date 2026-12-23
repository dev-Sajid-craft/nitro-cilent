package larppvp.mixin;

import net.minecraft.class_329;
import net.minecraft.class_310;
import larppvp.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_329.class, remap = false)
public class HudMixin {
    @Inject(method = "method_1753(F)V", at = @At("TAIL"), remap = false, require = 0)
    private void larppvp$hud(float delta, CallbackInfo ci) {
        Hud.render(class_310.method_1551());
    }
}
