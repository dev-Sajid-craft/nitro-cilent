package nitro114.mixin;

import net.minecraft.class_634;
import nitro114.Client;
import net.minecraft.class_2743;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_634.class, remap = false)
public class NitroVelocityMixin {
    @Inject(method = "method_11132(Lnet/minecraft/class_2743;)V", at = @At("TAIL"), remap = false, require = 1)
    private void nitro$nitrovelocitymixin0(class_2743 packet, CallbackInfo ci) {
        Client.velocity(packet.method_11818());
    }
}
