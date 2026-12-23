package larppvp.mixin;

import net.minecraft.class_757;
import net.minecraft.class_310;
import larppvp.MotionBlur;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_757.class, remap = false)
public class WorldMixin {
    @Inject(method = "method_3188(FJ)V", at = @At("TAIL"), remap = false, require = 0)
    private void larppvp$blur(float delta, long nanos, CallbackInfo ci) {
        MotionBlur.apply(class_310.method_1551());
    }
}
