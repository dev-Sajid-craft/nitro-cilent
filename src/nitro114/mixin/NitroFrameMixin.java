package nitro114.mixin;

import net.minecraft.class_757;
import nitro114.Client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_757.class, remap = false)
public class NitroFrameMixin {
    @Inject(method = "method_3188(FJ)V", at = @At("HEAD"), remap = false, require = 1)
    private void nitro$nitroframemixin0(float delta, long nanos, CallbackInfo ci) {
        Client.frame();
    }
}
