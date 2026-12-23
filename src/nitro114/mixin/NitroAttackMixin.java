package nitro114.mixin;

import net.minecraft.class_636;
import nitro114.Client;
import net.minecraft.class_1657;
import net.minecraft.class_1297;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_636.class, remap = false)
public class NitroAttackMixin {
    @Inject(method = "method_2918(Lnet/minecraft/class_1657;Lnet/minecraft/class_1297;)V", at = @At("HEAD"), remap = false, require = 1)
    private void nitro$nitroattackmixin0(class_1657 player, class_1297 target, CallbackInfo ci) {
        Client.attacked(player);
    }
}
