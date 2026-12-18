# Nitro Client (Fabric mod for Minecraft Java 26.3)

A client-side mod with: HUD, Free Cam, X-Ray, Aim Assist, Auto Clicker, Anti Miss Click,
No Hit Delay, Hitbox, W-Tap, No Fall, Performance, Auto Bridge.

> Use it in singleplayer, on your own server, or where cheats are explicitly allowed.
> Most public servers detect and ban this kind of mod.

## 1. Get the .jar

You need the **.jar built from this source**. Pick ONE way:

### Option A: build online, nothing to install
1. Create a free GitHub account and a new empty repository.
2. Upload every file in this folder (keep the folder structure, including `.github/workflows/build.yml`).
3. Open the repository's **Actions** tab, open the latest "Build jar" run.
4. Download the **nitroclient-jar** artifact. Inside is `nitroclient-1.0.0.jar`.

### Option B: build on your PC
1. Install **JDK 25** (Temurin from adoptium.net is fine) and **Gradle 9.6.0**.
2. In this folder run, once: `gradle wrapper --gradle-version 9.6.0`
3. Then build: `./gradlew build` (Windows: `gradlew.bat build`)
4. The jar is `build/libs/nitroclient-1.0.0.jar`. Ignore the `-sources.jar`.

## 2. Install
1. Install **Fabric Loader 0.19.5 or newer** for Minecraft **26.3** (fabricmc.net/use).
2. Put **Fabric API 0.165.0+26.3** (same "+26.3" ending) and `nitroclient-1.0.0.jar` in `.minecraft/mods`.
3. Start the game with the Fabric profile and Java 25.

## 3. Use
- **Right Shift** opens the menu. Click a module to toggle it, click `...` for its settings.
- Every module also has a toggle key, unbound by default:
  Options > Controls > Key Binds > **Nitro Client**.
- Settings save to `config/nitroclient.properties`.

## What each module does
| Module | Notes |
|---|---|
| HUD | Coordinates, FPS, list of active modules. Stays on across restarts. |
| Free Cam | Camera flies freely; your body stays still. Space = up, Shift = down. |
| X-Ray | Draws boxes through walls on nearby ores (diamond, gold, iron, ancient debris, etc.). It is an ore finder overlay; it does not make terrain see-through. |
| Aim Assist | Smoothly pulls aim to the closest target in a view cone. |
| Auto Clicker | Randomized CPS while you hold attack. |
| Anti Miss Click | Discards left clicks that would only hit air. |
| No Hit Delay | Clears the click lockout after missed swings. |
| Hitbox | Enlarges the target box your crosshair uses (via one mixin). |
| W-Tap | Releases W briefly after each sprint hit. |
| No Fall | Resets fall distance before landing so no damage is taken. |
| Performance | Lowers render distance, particles, clouds, etc. and restores your old values when turned off. |
| Auto Bridge | Places blocks under and ahead of you while you walk. |

## If the build fails
This project was written without being able to compile against 26.3, so expect to fix at most a
few lines. Error messages name the file and line. The places most likely to need a tweak:
- `NitroClient.java` imports `net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper`.
  If that package does not exist, check the Fabric API's key mapping package name for 26.3.
- `Canvas.java` and the two `ui/` screens use `GuiGraphicsExtractor` and `extractRenderState`.
- `Reflect`-based features (Auto Clicker, No Hit Delay, No Fall, Free Cam camera switch,
  W-Tap key re-sync, Performance options) fail softly: the module tells you in chat which
  game field or method it could not find instead of crashing.
- A module that throws an error is switched off automatically and the game keeps running.
