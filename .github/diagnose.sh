#!/usr/bin/env bash
JAR=""
for j in $(find "$HOME/.gradle" -name 'minecraft-merged-deobf-*.jar' 2>/dev/null); do JAR="$j"; break; done
echo "MCJAR=$JAR"
[ -z "$JAR" ] && exit 0
show() { echo; echo "===== $1 ====="; javap -p -cp "$JAR" "$1" 2>&1 | sed 's/^Compiled from.*//' | grep -E "${2:-.}" | cut -c1-230; }
# camera + mouse
show net.minecraft.client.Camera 'setup|update|setPosition|setRotation|detached|Detached|position|rotation|yRot|xRot|entity|Entity|eyeHeight|partialTick'
show net.minecraft.client.MouseHandler 'turn|handleAccumulated|accumulated|onMove|isMouseGrabbed'
show net.minecraft.world.entity.Entity 'void turn|getPosition|setDeltaMovement|getDeltaMovement|double xo|double yo|double zo|getEyeY|distanceTo|setSprinting|isInvisible|noPhysics|isSprinting|getBoundingBox|getBbHeight'
show net.minecraft.client.player.LocalPlayer 'setSprinting|isSprinting|input|getAbilities|aiStep|void tick|sendPosition|hasEnoughFoodToDoExhaustiveManoeuvres|isMovingSlowly'
show net.minecraft.client.player.ClientInput 'public|keyPresses|moveVector'
show net.minecraft.world.entity.player.Abilities '.'
show net.minecraft.world.entity.player.Player 'getAbilities|getAttackStrengthScale|resetAttackStrengthTicker|InteractionRange|isBlocking|attack\(|getInventory|inventoryMenu|containerMenu'
show net.minecraft.world.entity.LivingEntity 'isBlocking|isUsingItem|getUseItem|addEffect|removeEffect|hasEffect|getAttribute\(|getMainHandItem|getOffhandItem|setItemInHand|getItemBySlot|isDeadOrDying|getHealth|getMaxHealth|getAbsorption'
# interaction
show net.minecraft.client.multiplayer.MultiPlayerGameMode 'public .*(attack|handleInventory|handleContainer|useItem|startDestroy|stopDestroy|getPlayerMode|isDestroying|tick|ensureHasSentCarriedItem)'
show net.minecraft.world.inventory.ClickType '.'
show net.minecraft.world.item.component.SwingAnimation '.'
show net.minecraft.world.entity.ai.attributes.Attributes 'INTERACTION_RANGE|STEP_HEIGHT|MOVEMENT_SPEED'
show net.minecraft.world.entity.ai.attributes.AttributeInstance 'public'
show net.minecraft.world.effect.MobEffectInstance 'MobEffectInstance\('
show net.minecraft.world.effect.MobEffects 'NIGHT_VISION'
show net.minecraft.world.item.Items 'TOTEM_OF_UNDYING|SHIELD'
show net.minecraft.tags.ItemTags 'AXES|SWORDS'
show net.minecraft.world.item.ItemStack 'public .*(is\(|getItem\(|isEmpty|get\(|has\()'
show net.minecraft.world.entity.player.Inventory 'public'
show net.minecraft.client.gui.components.debug.DebugScreenEntryList 'public|private .*(Map|List)'
show net.minecraft.client.gui.components.debug.DebugScreenEntries 'HITBOX|Hitbox'
show net.minecraft.client.renderer.entity.EntityRenderDispatcher 'itbox|HitBox'
show net.minecraft.client.KeyboardHandler 'ebug'
# chunk scanning
show net.minecraft.world.level.chunk.LevelChunkSection 'maybeHas|hasOnlyAir|getBlockState|public'
show net.minecraft.world.level.chunk.LevelChunk 'getSections|getSection\(|getMinSectionY|getSectionsCount|getMinY|getMaxY'
show net.minecraft.world.level.chunk.ChunkAccess 'getSections|getSection\(|getMinSectionY|getSectionsCount|getMinY|getMaxY|getHeight'
show net.minecraft.client.multiplayer.ClientChunkCache 'getChunk|getChunkNow'
show net.minecraft.client.multiplayer.ClientLevel 'getChunkSource|getEntities|entitiesForRendering|players\(\)'
# gui input
show net.minecraft.client.gui.screens.Screen 'mouse|key|char|isPauseScreen|extract|renderBackground|shouldCloseOnEsc|onClose|keyPressed|init\(\)'
show net.minecraft.client.input.MouseButtonEvent '.'
show net.minecraft.client.input.KeyEvent '.'
show net.minecraft.client.input.InputWithModifiers '.'
show net.minecraft.client.gui.Font 'width\(|substrByWidth|lineHeight|drawInBatch|String plainSubstrByWidth'
# startAttack body (how swinging works now)
echo; echo "===== Minecraft.startAttack bytecode calls ====="
javap -p -c -cp "$JAR" net.minecraft.client.Minecraft 2>/dev/null | awk '/private boolean startAttack\(\)/{f=1} f&&/^$/{exit} f' | grep -E "invoke|getstatic" | cut -c1-200
echo; echo "===== Minecraft.pick / continueAttack ====="
javap -p -cp "$JAR" net.minecraft.client.Minecraft 2>/dev/null | grep -E "continueAttack|pick\(|startUseItem|nextClickTime|rightClickDelay|stopDestroy"
show net.minecraft.client.renderer.GameRenderer 'pick\(|getMainCamera|mainCamera'
