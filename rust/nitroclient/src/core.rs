//! Settings, module definitions, presets and the settings file.
//!
//! The names, ranges and defaults match the Java (Fabric) edition of Nitro Client 1.0.4, so
//! the two editions behave alike.

use mod_api::ConfigPath;

/// A module's category tab in the menu.
#[derive(Clone, Copy, PartialEq, Eq, Debug)]
pub enum Cat {
    Combat,
    Movement,
    Render,
    Misc,
    Presets,
}

impl Cat {
    pub const ALL: [Cat; 5] = [Cat::Combat, Cat::Movement, Cat::Render, Cat::Misc, Cat::Presets];

    pub fn label(self) -> &'static str {
        match self {
            Cat::Combat => "Combat",
            Cat::Movement => "Movement",
            Cat::Render => "Render",
            Cat::Misc => "Misc",
            Cat::Presets => "Presets",
        }
    }
}

/// Every module of the client.
#[derive(Clone, Copy, PartialEq, Eq, Debug, Hash)]
pub enum Id {
    AimAssist,
    AutoClicker,
    KillAura,
    ShieldBreaker,
    AutoTotem,
    MaceUtility,
    Reach,
    Hitbox,
    NoHitDelay,
    WTap,
    Velocity,
    Fly,
    FreeCam,
    AutoSprint,
    NoFall,
    AutoBridge,
    Hud,
    XRay,
    Esp,
    StorageEsp,
    HealthBars,
    Fullbright,
    Performance,
    FastPlace,
}

/// One adjustable value: an on/off toggle or a number in a range.
#[derive(Clone, Debug)]
pub struct Setting {
    pub name: &'static str,
    toggle: bool,
    min: f64,
    max: f64,
    step: f64,
    default: f64,
    value: f64,
}

impl Setting {
    pub fn number(name: &'static str, default: f64, min: f64, max: f64, step: f64) -> Self {
        Self { name, toggle: false, min, max, step, default, value: default }
    }

    pub fn toggle(name: &'static str, default: bool) -> Self {
        let v = if default { 1.0 } else { 0.0 };
        Self { name, toggle: true, min: 0.0, max: 1.0, step: 1.0, default: v, value: v }
    }

    /// Stable key used in the settings file.
    pub fn key(&self) -> String {
        slug(self.name)
    }

    pub fn is_toggle(&self) -> bool {
        self.toggle
    }

    pub fn value(&self) -> f64 {
        self.value
    }

    pub fn as_bool(&self) -> bool {
        self.value > 0.5
    }

    pub fn as_int(&self) -> i32 {
        self.value.round() as i32
    }

    pub fn set(&mut self, v: f64) {
        if !v.is_finite() {
            return;
        }
        if self.toggle {
            self.value = if v > 0.5 { 1.0 } else { 0.0 };
            return;
        }
        let snapped = ((v - self.min) / self.step).round() * self.step + self.min;
        let clamped = snapped.clamp(self.min, self.max);
        self.value = (clamped * 10000.0).round() / 10000.0;
    }

    pub fn flip(&mut self) {
        let next = if self.as_bool() { 0.0 } else { 1.0 };
        self.set(next);
    }

    /// Position of the value inside its range, 0.0 to 1.0 (the slider).
    pub fn fraction(&self) -> f64 {
        if self.max <= self.min { 0.0 } else { (self.value - self.min) / (self.max - self.min) }
    }

    pub fn set_fraction(&mut self, f: f64) {
        self.set(self.min + f.clamp(0.0, 1.0) * (self.max - self.min));
    }

    pub fn reset(&mut self) {
        self.value = self.default;
    }

    pub fn display(&self) -> String {
        if self.toggle {
            return if self.as_bool() { "ON".into() } else { "OFF".into() };
        }
        if self.step >= 1.0 { format!("{}", self.as_int()) } else { format!("{:.2}", self.value) }
    }
}

fn slug(name: &str) -> String {
    name.to_lowercase().replace([' ', '-'], "_")
}

/// A feature: a name, a tab, a switch and its settings.
pub struct Module {
    pub id: Id,
    pub name: &'static str,
    pub cat: Cat,
    pub desc: &'static str,
    pub enabled: bool,
    pub settings: Vec<Setting>,
}

impl Module {
    fn new(id: Id, name: &'static str, cat: Cat, desc: &'static str, settings: Vec<Setting>) -> Self {
        Self { id, name, cat, desc, enabled: false, settings }
    }

    /// Stable id used for the settings file and key bindings (`kill_aura`).
    pub fn key(&self) -> String {
        slug(self.name)
    }

    fn find(&self, name: &str) -> Option<&Setting> {
        self.settings.iter().find(|s| s.name == name)
    }

    /// The value of the setting called `name` (0 when there is none).
    pub fn num(&self, name: &str) -> f64 {
        self.find(name).map_or(0.0, Setting::value)
    }

    pub fn on(&self, name: &str) -> bool {
        self.find(name).is_some_and(Setting::as_bool)
    }

    pub fn int(&self, name: &str) -> i32 {
        self.find(name).map_or(0, Setting::as_int)
    }

    pub fn reset_settings(&mut self) {
        for s in &mut self.settings {
            s.reset();
        }
    }
}

fn n(name: &'static str, d: f64, min: f64, max: f64, step: f64) -> Setting {
    Setting::number(name, d, min, max, step)
}

fn t(name: &'static str, d: bool) -> Setting {
    Setting::toggle(name, d)
}

/// The module list, in menu order.
pub fn all_modules() -> Vec<Module> {
    use Cat::*;
    use Id::*;
    let mut list = vec![
        Module::new(AimAssist, "Aim Assist", Combat, "Locks your aim onto nearby targets (360 degrees by default).", vec![
            n("Range", 5.0, 1.0, 8.0, 0.5),
            n("FOV", 360.0, 10.0, 360.0, 10.0),
            n("Strength", 1.0, 0.05, 1.0, 0.05),
            n("Aim height", 0.85, 0.1, 1.0, 0.05),
            t("Players only", true),
            t("Only while attacking", true),
            t("Vertical", true),
            t("Stick to target", true),
        ]),
        Module::new(AutoClicker, "Auto Clicker", Combat, "Repeats left clicks while you hold the attack button.", vec![
            n("Min CPS", 8.0, 1.0, 20.0, 1.0),
            n("Max CPS", 12.0, 1.0, 20.0, 1.0),
            t("Only while holding attack", true),
            t("Entities only", true),
            t("Respect attack cooldown", true),
        ]),
        Module::new(KillAura, "Kill Aura", Combat, "Automatically attacks the nearest target in reach (turn on Reach for more distance).", vec![
            n("Range", 4.0, 2.0, 6.0, 0.1),
            t("Players only", true),
            t("Face target", true),
            t("Wait for cooldown", true),
            n("CPS (if no cooldown)", 8.0, 1.0, 20.0, 1.0),
        ]),
        Module::new(ShieldBreaker, "Shield Breaker", Combat, "Swaps to an axe when your target is blocking with a shield.", vec![
            t("Switch back", true),
            n("Switch back delay (ticks)", 6.0, 1.0, 20.0, 1.0),
        ]),
        Module::new(AutoTotem, "Auto Totem", Combat, "Refills your offhand with a totem after one pops.", vec![]),
        Module::new(MaceUtility, "Mace Utility", Combat, "Auto-hits with a mace while you fall onto a target.", vec![
            n("Range", 4.0, 2.0, 6.0, 0.5),
            n("Min fall (blocks)", 1.5, 1.5, 10.0, 0.5),
            t("Switch to mace", true),
            t("Players only", true),
            t("Face target", true),
        ]),
        Module::new(Reach, "Reach", Combat, "Increases how far you can hit entities (and reach blocks).", vec![
            n("Hit range", 4.0, 3.0, 6.0, 0.1),
            n("Block range", 4.5, 4.5, 8.0, 0.5),
        ]),
        Module::new(Hitbox, "Hitbox", Combat, "Shows entity hitboxes (like F3+B). Optional: expand them.", vec![
            t("Show hitboxes", true),
            n("Expand", 0.0, 0.0, 1.0, 0.05),
            t("Expand players only", true),
        ]),
        Module::new(NoHitDelay, "No Hit Delay", Combat, "Removes the delay after missed swings.", vec![]),
        Module::new(WTap, "W-Tap", Combat, "Resets your sprint after each hit.", vec![
            n("Release ticks", 2.0, 1.0, 4.0, 1.0),
            t("Only while sprinting", true),
        ]),
        Module::new(Velocity, "Velocity", Combat, "Reduces the knockback you take (horizontal and vertical).", vec![
            n("Horizontal %", 0.0, 0.0, 100.0, 5.0),
            n("Vertical %", 100.0, 0.0, 100.0, 5.0),
            n("Chance %", 100.0, 0.0, 100.0, 5.0),
        ]),
        Module::new(Fly, "Fly", Movement, "Fly with WASD, Space (up) and Shift (down).", vec![
            n("Speed", 0.6, 0.1, 3.0, 0.1),
            n("Vertical speed", 0.5, 0.1, 3.0, 0.1),
        ]),
        Module::new(FreeCam, "Free Cam", Movement, "Fly the camera around while your body stays put.", vec![
            n("Speed", 1.0, 0.1, 5.0, 0.1),
            t("Sprint = 3x speed", true),
            t("Stay inside loaded chunks", true),
            n("Max distance", 160.0, 16.0, 256.0, 16.0),
        ]),
        Module::new(AutoSprint, "Auto Sprint", Movement, "Sprints automatically when you walk forward.", vec![]),
        Module::new(NoFall, "No Fall", Movement, "Cancels fall damage.", vec![]),
        Module::new(AutoBridge, "Auto Bridge", Movement, "Places blocks under and ahead of you as you walk.", vec![
            n("Delay (ticks)", 1.0, 0.0, 5.0, 1.0),
            n("Look ahead", 0.8, 0.4, 1.5, 0.1),
            t("Auto switch to blocks", true),
            t("Only while sneaking", false),
        ]),
        Module::new(Hud, "HUD", Render, "Shows coordinates, FPS, ping and the list of active modules.", vec![
            t("Coordinates", true),
            t("FPS", true),
            t("Module list", true),
        ]),
        Module::new(XRay, "X-Ray", Render, "Highlights ores through walls (light on performance).", vec![
            n("Radius", 24.0, 8.0, 48.0, 8.0),
            n("Max markers", 100.0, 20.0, 300.0, 10.0),
            n("Scan speed", 4.0, 1.0, 16.0, 1.0),
            t("Coal", true),
            t("Iron", true),
            t("Copper", false),
            t("Show distance", true),
        ]),
        Module::new(Esp, "ESP", Render, "Boxes around players and mobs, visible through walls.", vec![
            n("Range", 64.0, 16.0, 128.0, 16.0),
            t("Players", true),
            t("Mobs", false),
            t("Names", true),
        ]),
        Module::new(StorageEsp, "Storage ESP", Render, "Outlines chests, barrels and shulker boxes through walls.", vec![
            n("Range", 48.0, 16.0, 128.0, 16.0),
            t("Chests", true),
            t("Barrels", true),
            t("Ender chests", true),
            t("Shulker boxes", true),
            t("Show distance", false),
        ]),
        Module::new(HealthBars, "Health Bars", Render, "Shows other players' health above their heads.", vec![
            n("Range", 48.0, 16.0, 128.0, 16.0),
            t("Show hearts number", true),
            t("Mobs too", false),
        ]),
        Module::new(Fullbright, "Fullbright", Render, "See in the dark (client-side).", vec![]),
        Module::new(Performance, "Performance", Misc, "Temporarily lowers video settings to raise FPS.", vec![
            n("Render distance", 8.0, 4.0, 16.0, 1.0),
            n("Simulation distance", 6.0, 5.0, 12.0, 1.0),
            t("Short entity distance", true),
            t("Minimal particles", true),
            t("No clouds", true),
            t("No entity shadows", true),
        ]),
        Module::new(FastPlace, "Fast Place", Misc, "Hold right-click to place blocks faster. Nothing is automatic.", vec![]),
    ];
    // The HUD starts on, like the Java edition.
    if let Some(hud) = list.iter_mut().find(|m| m.id == Hud) {
        hud.enabled = true;
    }
    list
}

pub const PRESET_SLOTS: usize = 3;

/// The two built-in presets: the modules each one switches on.
pub fn built_in_preset(name: &str) -> Option<&'static [&'static str]> {
    match name {
        "PvP" => Some(&["auto_totem", "w_tap", "auto_sprint", "hitbox", "health_bars", "fullbright"]),
        "Building" => Some(&["fast_place", "auto_bridge", "no_fall", "auto_sprint", "fullbright"]),
        _ => None,
    }
}

pub const BUILT_IN_PRESETS: [&str; 2] = ["PvP", "Building"];

/// Which on/off switches a saved file carries.
#[derive(Clone, Copy, PartialEq, Eq)]
pub enum Switches {
    /// The main settings file keeps only the HUD switch, as the Java edition does.
    HudOnly,
    /// A preset slot remembers every switch.
    All,
}

/// Turns the settings of `modules` into text: one `module.key=value` line each.
pub fn serialize(modules: &[Module], switches: Switches) -> String {
    let mut out = String::from("# Nitro Client settings (Rust edition)\n");
    for m in modules {
        if switches == Switches::All || m.id == Id::Hud {
            out.push_str(&format!("{}.enabled={}\n", m.key(), m.enabled));
        }
        for s in &m.settings {
            out.push_str(&format!("{}.{}={}\n", m.key(), s.key(), s.value()));
        }
    }
    out
}

/// Applies saved text onto `modules`; unknown or malformed lines are skipped. `apply_enabled`
/// says whether switches are restored; the HUD switch is always restored.
pub fn deserialize(modules: &mut [Module], text: &str, apply_enabled: bool) {
    for line in text.lines() {
        let line = line.trim();
        if line.is_empty() || line.starts_with('#') {
            continue;
        }
        let Some((key, value)) = line.split_once('=') else { continue };
        let Some((module_key, rest)) = key.split_once('.') else { continue };
        let Some(m) = modules.iter_mut().find(|m| m.key() == module_key) else { continue };
        if rest == "enabled" {
            if apply_enabled || m.id == Id::Hud {
                m.enabled = value.trim() == "true";
            }
            continue;
        }
        if let Ok(v) = value.trim().parse::<f64>() {
            if let Some(s) = m.settings.iter_mut().find(|s| s.key() == rest) {
                s.set(v);
            }
        }
    }
}

pub fn settings_path() -> Option<ConfigPath> {
    ConfigPath::new("settings.txt").ok()
}

pub fn slot_path(slot: usize) -> Option<ConfigPath> {
    ConfigPath::new(&format!("preset-{slot}.txt")).ok()
}
