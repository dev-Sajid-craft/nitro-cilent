package dev.nitroclient.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Access to private parts of the game client. Names are translated for the running game by the build. */
@Mixin(Minecraft.class)
public interface MinecraftAccessor {
    @Accessor("missTime")
    void nitroclient$setMissTime(int value);

    @Accessor("rightClickDelay")
    int nitroclient$getRightClickDelay();

    @Accessor("rightClickDelay")
    void nitroclient$setRightClickDelay(int value);

    @Invoker("startAttack")
    boolean nitroclient$startAttack();
}
