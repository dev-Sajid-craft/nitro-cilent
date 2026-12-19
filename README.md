# Nitro Client

A free utility client for Minecraft Java (Fabric), made for **singleplayer, your own server and PvP-bot practice**.
Public servers ban hacked clients, so use it responsibly. There is no anti-cheat bypass in this client.

Made by **Sajid (dev-Sajid-craft)** with **Claude (Anthropic)**.

## Downloads
See [Releases](../../releases). Pick the jar for your Minecraft version:

| Minecraft | Jar | Fabric API |
|---|---|---|
| 26.3 | `nitroclient-mc26.3-1.0.3.jar` | 0.165.0+26.3 |
| 26.2 | `nitroclient-mc26.2-1.0.3.jar` | 0.161.2+26.2 |

Needs Java 25 and Fabric Loader 0.19.5+. Put the jar and Fabric API in your `mods` folder.
The old 1.0.0 build is still available (also in `old-builds/`).

## Menu
Press **Right Shift**. One draggable window per category (Combat, Movement, Render, Misc, Presets).
Click a module to turn it on (the row turns blue), click the small **>** arrow for its settings.
Every module has a **Reset settings** row, and there is a **Reset all settings** button.
Hold **C** to zoom (changeable in Options > Controls > Key Binds > Nitro Client).

## Modules
**Combat:** Aim Assist, Auto Clicker, Kill Aura, Shield Breaker, Auto Totem (swaps in a totem when you are low or one pops), Mace Utility, Reach, Hitbox, No Hit Delay, W-Tap, Criticals, Velocity
**Movement:** Fly, Free Cam, Auto Sprint, No Fall, Auto Bridge
**Render:** HUD (coordinates, FPS, ping), X-Ray, ESP, Storage ESP, Health Bars, Zoom, Fullbright
**Misc:** Performance, Fast Place
**Presets:** built-in PvP and Building, plus 3 save slots for your own setups.

## Notes
- Reach is also checked by the server. In singleplayer it matches the slider; elsewhere the server's own limit decides.
- Free Cam stays inside the area your render distance loads, because the server only sends chunks around your body.
- Criticals and Velocity only affect your own game; servers with anti-cheat will reject them.
