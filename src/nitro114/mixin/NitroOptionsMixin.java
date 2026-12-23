package nitro114.mixin;

import net.minecraft.class_315;
import nitro114.Keys;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_315.class, remap = false)
public class NitroOptionsMixin {
    @Inject(method = "method_1636()V", at = @At("HEAD"), remap = false, require = 1)
    private void nitro$nitrooptionsmixin0(CallbackInfo ci) {
        Keys.register((class_315) (Object) this);
    }
}
