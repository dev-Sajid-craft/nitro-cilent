# Nitro Client

A free utility client for Minecraft Java (Fabric), made for **singleplayer, your own server and PvP-bot practice**.
Public servers ban hacked clients, so use it responsibly. There is no anti-cheat bypass in this client.

Made by **Sajid (dev-Sajid-craft)** with **Claude (Anthropic)**.

## Downloads
See [Releases](../../releases): one page with every version, newest first. **One jar works on Minecraft 26.2 and 26.3** (`nitroclient-1.0.7.jar`).

| Minecraft | Fabric API |
|---|---|
| 26.3 | 0.165.0+26.3 |
| 26.2 | 0.161.2+26.2 |

Needs Java 25 and Fabric Loader 0.19.5+. Put the jar and Fabric API in your `mods` folder.
The release page also lists the older versions (1.0.3 and 1.0.2) below the newest one.

## Menu
Press **Right Ctrl** (change it in Options > Controls > Key Binds > Nitro Client). Categories on the left, a **search bar** on top, module cards in the middle.
Click a card to turn the module on (it turns blue), click the small **>** on a card for its settings.
Every module has a **Reset** button, and the sidebar has **Reset all**. The **Presets** tab has PvP and Building
setups plus 3 slots to save your own.

## Modules
**Combat:** Aim Assist, Auto Clicker, Kill Aura, Shield Breaker, Auto Totem, Mace Utility, Reach, Hitbox, No Hit Delay, W-Tap, Velocity
**Movement:** Fly, Free Cam, Auto Sprint, No Fall, Auto Bridge
**Render:** HUD (coordinates, FPS, ping; no client name on screen), X-Ray, ESP, Storage ESP, Health Bars, Fullbright
**Misc:** Performance, Fast Place, Anti AFK, Item Duper

## Notes
- Anti AFK steps forward and back every 2 minutes (adjustable) while you are idle.
- Item Duper: turn it on, then press Right Alt to copy the held stack. In your own world it works directly. On another server it sends `/give`, so you need operator there.
- Reach is also checked by the server. In singleplayer it matches the slider; elsewhere the server's own limit decides.
- Free Cam stays inside the area your render distance loads, because the server only sends chunks around your body.
- Kill Aura only hits inside your real reach (3 blocks in vanilla). Turn on Reach to hit from further away.
- Velocity only changes what your own game does; servers with anti-cheat may still move you.
