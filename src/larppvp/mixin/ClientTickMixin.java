package larppvp.mixin;

import net.minecraft.class_310;
import larppvp.Features;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_310.class, remap = false)
public class ClientTickMixin {
    @Inject(method = "method_1574()V", at = @At("HEAD"), remap = false, require = 1)
    private void larppvp$tick(CallbackInfo ci) {
        Features.tick((class_310) (Object) this);
    }
}
