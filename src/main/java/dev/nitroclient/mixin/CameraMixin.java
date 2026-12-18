package dev.nitroclient.mixin;

import dev.nitroclient.core.ModuleManager;
import dev.nitroclient.modules.movement.FreeCam;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks the camera update that runs once per frame:
 * - at the start, modules that turn your view (Aim Assist, Kill Aura) get a per-frame callback, so locking on is smooth;
 * - at the end, Free Cam overrides the camera position and rotation.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "update", at = @At("HEAD"), require = 0)
    private void nitroclient$head(DeltaTracker tracker, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if ((Object) this == mc.gameRenderer.mainCamera()) {
            ModuleManager.preRender(mc, tracker.getGameTimeDeltaPartialTick(false));
        }
    }

    @Inject(method = "update", at = @At("TAIL"), require = 0)
    private void nitroclient$tail(DeltaTracker tracker, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if ((Object) this != mc.gameRenderer.mainCamera()) {
            return;
        }
        FreeCam freeCam = ModuleManager.get(FreeCam.class);
        if (freeCam != null && freeCam.isEnabled() && freeCam.hasCamera()) {
            float partial = tracker.getGameTimeDeltaPartialTick(false);
            setPosition(freeCam.x(partial), freeCam.y(partial), freeCam.z(partial));
            setRotation(freeCam.yaw(), freeCam.pitch());
            detached = true;
        }
    }
}
