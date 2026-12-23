package larppvp.mixin;

import net.minecraft.class_315;
import larppvp.Keys;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_315.class, remap = false)
public class OptionsMixin {
    // GameOptions.load: add our keys first so saved bindings are read back
    @Inject(method = "method_1636()V", at = @At("HEAD"), remap = false, require = 1)
    private void larppvp$keys(CallbackInfo ci) {
        Keys.register((class_315) (Object) this);
    }
}
