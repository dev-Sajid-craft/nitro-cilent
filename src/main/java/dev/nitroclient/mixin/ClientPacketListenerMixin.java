package dev.nitroclient.mixin;

import dev.nitroclient.core.ModuleManager;
import dev.nitroclient.modules.combat.Velocity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** After the game applies a server push to the player, the Velocity module scales it. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {

    @Inject(method = "handleSetEntityMotion", at = @At("TAIL"), require = 0)
    private void nitroclient$velocity(ClientboundSetEntityMotionPacket packet, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.isSameThread() || packet.id() != mc.player.getId()) {
            return;
        }
        Velocity velocity = ModuleManager.get(Velocity.class);
        if (velocity != null && velocity.isEnabled()) {
            velocity.apply(mc.player);
        }
    }
}
