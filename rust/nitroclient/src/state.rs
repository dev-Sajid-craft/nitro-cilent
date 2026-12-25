//! The shared state of the client: every module, the per-module runtime values and the menu.

use crate::core::{self, Id, Module};
use crate::ui::Ui;
use crate::util::{KindCache, Rng, V3};
use mod_api::{BlockKey, ClientHost, EntityRef, Identifier, ItemKey};
use std::collections::{HashMap, HashSet, VecDeque};

/// The mod id, which names the menu screen and the key bindings.
pub const MOD_ID: &str = "nitroclient";

/// Items the modules look for, resolved once from the registries.
#[derive(Default)]
pub struct ItemSets {
    pub totem: Option<ItemKey>,
    pub mace: Option<ItemKey>,
    pub axes: HashSet<ItemKey>,
    /// Items that are blocks (an item and a block share an id).
    pub blocks: HashSet<ItemKey>,
}

impl ItemSets {
    pub fn build(host: &dyn ClientHost) -> Self {
        let mut sets = ItemSets::default();
        let item = |id: &str| -> Option<ItemKey> { host.item_key(&Identifier::try_from(id.to_string()).ok()?) };
        sets.totem = item("minecraft:totem_of_undying");
        sets.mace = item("minecraft:mace");
        for tier in ["wooden", "stone", "copper", "iron", "golden", "diamond", "netherite"] {
            if let Some(k) = item(&format!("minecraft:{tier}_axe")) {
                sets.axes.insert(k);
            }
        }
        if let Some(ids) = host.registry_entries("minecraft:item") {
            for id in ids {
                let text = id.to_string();
                if host.block_key(&text).is_some() {
                    if let Some(k) = item(&text) {
                        sets.blocks.insert(k);
                    }
                }
            }
        }
        sets
    }
}

/// One ore found by X-Ray.
#[derive(Clone, Copy)]
pub struct Marker {
    pub pos: [i32; 3],
    pub rgb: u32,
    pub dist_sq: f64,
}

/// Which ores X-Ray knows: block, color, and the group a setting can switch off.
pub struct Ore {
    pub key: BlockKey,
    pub rgb: u32,
    /// 0 always shown, 1 coal, 2 iron, 3 copper.
    pub kind: u8,
}

/// The free camera of Free Cam.
#[derive(Clone, Copy)]
pub struct FreeCamState {
    pub pos: V3,
    pub prev: V3,
    pub yaw: f32,
    pub pitch: f32,
    /// Where the player looked when the camera was last left alone, to read mouse movement.
    pub saved_rot: [f32; 2],
}

/// Everything the modules remember between ticks and frames.
pub struct Rt {
    pub kinds: KindCache,
    pub rng: Rng,
    pub items: Option<ItemSets>,
    pub my_uuid: Option<u128>,
    pub tick: u64,

    pub ka_target: Option<EntityRef>,
    pub ka_since: u32,
    pub ka_ready: bool,
    /// The target the next attack click is aimed at (read by `client_attack_target`).
    pub fire_at: Option<EntityRef>,
    pub aa_target: Option<EntityRef>,
    pub ac_acc: f64,
    pub ac_cps: f64,
    pub sb_prev: Option<u8>,
    pub sb_idle: i32,
    pub at_wait: i32,
    pub mu_prev: Option<u8>,
    pub mu_fall_start: Option<f64>,
    pub wt_remaining: i32,
    pub ve_last_hurt: i32,
    pub ve_window: i32,
    pub ve_prev_vel: V3,
    pub ab_cooldown: i32,
    pub fc: Option<FreeCamState>,
    pub fc_announced: bool,
    pub fb_on: bool,

    pub ores: Option<Vec<Ore>>,
    pub xr_results: HashMap<(i32, i32, i32), Vec<Marker>>,
    pub xr_queue: VecDeque<(i32, i32, i32)>,
    pub xr_visible: Vec<Marker>,
    pub xr_cooldown: i32,
    pub xr_refresh: i32,
    pub xr_mask: u8,
    pub xr_pending: Option<((i32, i32, i32), i32)>,
    pub se_markers: Vec<Marker>,
    pub se_timer: i32,
    pub perf_saved: Vec<(mod_api::ClientOption, mod_api::ClientOptionValue)>,
    pub reach_restore: bool,
    pub reach_orig: Option<(f64, f64)>,

    pub fps: u32,
    pub fps_frames: u32,
    pub fps_window_ms: u64,
    pub partial: f32,
}

impl Rt {
    pub fn new() -> Self {
        Self {
            kinds: KindCache::default(),
            rng: Rng::new(0x9E37_79B9_7F4A_7C15),
            items: None,
            my_uuid: None,
            tick: 0,
            ka_target: None,
            ka_since: 100,
            ka_ready: false,
            fire_at: None,
            aa_target: None,
            ac_acc: 0.0,
            ac_cps: 10.0,
            sb_prev: None,
            sb_idle: 0,
            at_wait: 0,
            mu_prev: None,
            mu_fall_start: None,
            wt_remaining: 0,
            ve_last_hurt: 0,
            ve_window: 0,
            ve_prev_vel: [0.0; 3],
            ab_cooldown: 0,
            fc: None,
            fc_announced: false,
            fb_on: false,
            ores: None,
            xr_results: HashMap::new(),
            xr_queue: VecDeque::new(),
            xr_visible: Vec::new(),
            xr_cooldown: 0,
            xr_refresh: 0,
            xr_mask: 0,
            xr_pending: None,
            se_markers: Vec::new(),
            se_timer: 0,
            perf_saved: Vec::new(),
            reach_restore: false,
            reach_orig: None,
            fps: 0,
            fps_frames: 0,
            fps_window_ms: 0,
            partial: 1.0,
        }
    }
}

/// The whole mod state, behind one lock in `Mod`.
pub struct State {
    pub modules: Vec<Module>,
    pub rt: Rt,
    pub ui: Ui,
    /// Settings were loaded from disk (done once, when the first world frame arrives).
    pub loaded: bool,
    /// Something changed that should be written to disk.
    pub dirty: bool,
    /// A message for the action bar (module toggles, preset loads).
    pub notices: VecDeque<String>,
    /// Modules whose switch changed this tick: (module, now on).
    pub changed: Vec<(Id, bool)>,
}

impl State {
    pub fn new() -> Self {
        Self {
            modules: core::all_modules(),
            rt: Rt::new(),
            ui: Ui::default(),
            loaded: false,
            dirty: false,
            notices: VecDeque::new(),
            changed: Vec::new(),
        }
    }

    pub fn m(&self, id: Id) -> &Module {
        self.modules.iter().find(|m| m.id == id).expect("every module is registered")
    }

    pub fn m_mut(&mut self, id: Id) -> &mut Module {
        self.modules.iter_mut().find(|m| m.id == id).expect("every module is registered")
    }

    pub fn on(&self, id: Id) -> bool {
        self.m(id).enabled
    }

    pub fn notice(&mut self, text: impl Into<String>) {
        if self.notices.len() < 4 {
            self.notices.push_back(text.into());
        }
    }

    /// Flips a module and records the change, so its enable/disable work runs on the next tick.
    pub fn set_enabled(&mut self, id: Id, on: bool) {
        let m = self.m_mut(id);
        if m.enabled == on {
            return;
        }
        m.enabled = on;
        let name = m.name;
        self.changed.push((id, on));
        self.dirty = true;
        self.notice(format!("{name} {}", if on { "on" } else { "off" }));
    }

    pub fn toggle(&mut self, id: Id) {
        let next = !self.on(id);
        self.set_enabled(id, next);
    }
}
