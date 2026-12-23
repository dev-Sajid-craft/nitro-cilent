package nitro114.mixin;

import net.minecraft.class_310;
import nitro114.Client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_310.class, remap = false)
public class NitroTickMixin {
    @Inject(method = "method_1574()V", at = @At("HEAD"), remap = false, require = 1)
    private void nitro$nitrotickmixin0(CallbackInfo ci) {
        Client.startTick((class_310) (Object) this);
    }
    @Inject(method = "method_1574()V", at = @At("TAIL"), remap = false, require = 1)
    private void nitro$nitrotickmixin1(CallbackInfo ci) {
        Client.endTick((class_310) (Object) this);
    }
}
