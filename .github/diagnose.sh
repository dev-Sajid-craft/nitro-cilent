#!/usr/bin/env bash
# Prints the real 26.3 class shapes so the code can be matched to them.
JAR=""
for j in $(find "$HOME/.gradle" "$GITHUB_WORKSPACE" -name '*.jar' -size +5M 2>/dev/null); do
  if unzip -l "$j" 2>/dev/null | grep -q 'net/minecraft/client/Minecraft.class'; then JAR="$j"; break; fi
done
echo "MCJAR=$JAR"
[ -z "$JAR" ] && exit 0
show() { echo; echo "===== $1 ====="; javap -p -cp "$JAR" "$1" 2>&1 | sed 's/^Compiled from.*//' | grep -E "$2" ; }
show 'com.mojang.blaze3d.platform.InputConstants$Type' '.'
show 'com.mojang.blaze3d.platform.InputConstants' 'KEY_RSHIFT|KEY_RIGHT_SHIFT|UNKNOWN|static .*(Key|key)'
show 'net.minecraft.client.KeyMapping' 'KeyMapping\(|setAll|consumeClick|isDown|setDown|class|Category'
show 'net.minecraft.client.Options' 'hide|Hide|gui|Gui|hud|Hud|fov\(|renderDistance|simulationDistance|entityDistance|particles|cloud|graphics|entityShadows|keyUp|keyAttack|keyUse|keySprint|keyJump|keyShift'
show 'net.minecraft.client.gui.Gui' 'hide|Hide|screen|Screen|hud|Hud'
show 'net.minecraft.client.Minecraft' 'startAttack|missTime|setCameraEntity|hitResult|gameMode|getCameraEntity|gui|screen'
show 'net.minecraft.world.entity.LivingEntity' 'swing|Swing'
show 'net.minecraft.world.entity.EntityType' 'ARMOR|armor'
show 'net.minecraft.world.entity.Entity' 'getPickRadius|fallDistance|yRotO|xRotO|getViewYRot|getViewXRot|getEyePosition|blockPosition'
show 'net.minecraft.client.multiplayer.MultiPlayerGameMode' 'useItemOn'
show 'net.minecraft.world.entity.player.Inventory' 'setSelectedSlot|selected|getSelectedSlot|getItem'
show 'net.minecraft.world.phys.Vec3' ' x| y| z|x\(|y\(|z\(|cross|scale|length'
show 'net.minecraft.network.protocol.game.ServerboundMovePlayerPacket$StatusOnly' 'StatusOnly\('
show 'net.minecraft.client.player.RemotePlayer' 'RemotePlayer\('
show 'net.minecraft.client.gui.GuiGraphicsExtractor' 'fill\(|outline\(|text\('
show 'net.minecraft.client.player.LocalPlayer' 'getAttackStrengthScale|isShiftKeyDown|swing'
show 'net.minecraft.client.OptionInstance' 'get\(|set\('
