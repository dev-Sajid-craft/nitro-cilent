# Nitro Client - Rust edition (Horizon)

Nitro Client 1.0.5 for the **Rust edition of Minecraft** ([Horizon](https://github.com/horizon-rust/horizon)),
a port of the Fabric edition 1.0.4. Same 24 modules, same names, ranges and defaults.
For **singleplayer, your own server and PvP-bot practice**. There is no anti-cheat bypass.

Made by **Sajid (dev-Sajid-craft)** with **Claude (Anthropic)**.

> **Status: untested in game.** The code compiles against the SDK of all three Horizon nightlies below and every
> `.hmod` passes `cargo horizon-mod check`, but nobody has launched it yet. Treat 1.0.5 as a first test build and
> report what breaks.

## Which file
A Horizon native mod is Rust source that the launcher builds for your instance, and one file fits exactly one nightly.
Download the file that matches the Horizon build your instance runs:

| Horizon nightly | Game | File |
|---|---|---|
| `c666da0` (2026-12-20) | 26.3 | `nitroclient-rust-1.0.5-mc26.3-nightly-c666da0.hmod` |
| `4d72ee1` (2026-12-23) | 26.4.1 | `nitroclient-rust-1.0.5-mc26.4.1-nightly-4d72ee1.hmod` |
| `fe2aeab` (2026-12-23) | 26.4.1 | `nitroclient-rust-1.0.5-mc26.4.1-nightly-fe2aeab.hmod` |

## Install
Install it from the launcher's **Mods** page, or copy the file into the **`horizon-native-mods/`** folder of your
instance (the folder with `options.txt`). The launcher builds it the first time, which can take a few minutes. A new mod is off until you turn it on in **Mods**
(or add the line `mod.nitroclient:true` to `horizon-mods.txt`).

## Menu
Press **Right Shift** (rebind it in Options > Controls > Nitro Client). Categories on the left, a search bar on top,
module cards in the middle. Click a card to open its settings, click **ON/off** (or right-click the card) to switch
the module. **Reset module** and **Reset all** restore defaults. The **Presets** tab has PvP and Building plus
3 save slots. Settings are saved in `horizon-mod-data/nitroclient/`.

## How it differs from the Fabric edition
Horizon's mod API is not Fabric's, so a few things work differently:
- **Reach** only works in singleplayer and on a LAN world you host (the integrated server). On other servers the server decides.
- **Hitbox** "Expand" is emulated: your hit is aimed against bigger boxes. "Show hitboxes" draws projected wireframes.
- **No Fall** claims "on ground" while you fall fast. Servers with anti-cheat may flag that.
- **X-Ray** has no bulk block scan, so it reads blocks one by one, nearest first. The picture fills in over a few seconds.
- **ESP, Health Bars, Storage ESP, X-Ray** draw 2D lines over the screen (visible through walls), not 3D outlines.
- **Auto Totem** moves the totem into your selected hotbar slot, then uses the swap-offhand key.
- **Performance** changes render/simulation distance, entity distance and particles. It writes `options.txt` while on
  and puts the old values back when you turn it off. "No clouds" and "No entity shadows" are not available in this API.
- **HUD** has no ping (the client API has no ping read).
- No per-module key binds, only the menu key.

## Build the packages yourself
`rust/scripts/pack-hmod.sh [output-dir]` makes the three `.hmod` files. To type-check, unpack the Horizon SDK of a
nightly into `rust/nitroclient/.horizon/sdk/api` and run `cargo check`.
