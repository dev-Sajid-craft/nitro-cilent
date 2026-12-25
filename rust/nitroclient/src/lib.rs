//! Nitro Client, Rust edition: the Nitro Client utility modules as a native Horizon mod.
//!
//! For singleplayer, your own server and PvP-bot practice. There is no anti-cheat bypass.
//!
//! The menu opens with Right Shift (rebindable in Controls). All state lives in one `State`
//! behind a lock; the hooks below only forward to `logic` (modules), `scan`, `view` (drawing)
//! and `ui` (menu).

mod core;
mod logic;
mod scan;
mod state;
mod ui;
mod util;
mod view;

use crate::core::Id;
use crate::state::{Rt, State, MOD_ID};
use mod_api::{
    CameraDetachedEvent, CameraPoseEvent, ClientAttackTargetEvent, ClientClickInputEvent, ClientDisconnectingEvent,
    ClientHost, ClientLevelUnloadEvent, ClientTickPostEvent, ClientTickPreEvent, ClickInput, Flow, GuiRenderPostEvent,
    Hooks, InteractionKeyMappingTriggeredEvent, KeyMappingPreEvent, KeyRegistration, MovementInputEvent, Registrar,
    RegistrationContext, RenderFramePreEvent, ScreenCharTypedPreEvent, ScreenKeyPressedPreEvent,
    ScreenMouseButtonPressedPreEvent, ScreenMouseButtonReleasedPreEvent, ScreenMouseDraggedPreEvent,
    ScreenMouseScrolledPreEvent, ScreenRenderPostEvent, ServerHost, ServerTickEvent, Text,
};
use std::sync::{Mutex, MutexGuard};

/// Mappings Free Cam takes away from the player while the camera flies.
const FREE_CAM_KEYS: [&str; 9] = [
    "key.attack", "key.use", "key.pickItem", "key.drop", "key.swapOffhand", "key.jump", "key.sneak", "key.sprint", "key.inventory",
];

struct Mod {
    state: Mutex<State>,
}

impl Default for Mod {
    fn default() -> Self {
        Self { state: Mutex::new(State::new()) }
    }
}

impl Mod {
    fn lock(&self) -> MutexGuard<'_, State> {
        // A panic in one hook must not freeze every other one.
        self.state.lock().unwrap_or_else(std::sync::PoisonError::into_inner)
    }

    fn menu_open(host: &dyn ClientHost) -> bool {
        host.mod_screen() == Some(MOD_ID)
    }
}

#[mod_api::horizon_mod]
impl Hooks for Mod {
    fn register(&self, r: &mut dyn Registrar, _cx: &RegistrationContext) {
        let mut menu = KeyRegistration::new("menu", "key.keyboard.right.shift");
        menu.label = "key.nitroclient.menu".to_owned();
        r.register_key_mapping(menu);
    }

    // -----------------------------------------------------------------------------------------
    // ticks
    // -----------------------------------------------------------------------------------------

    fn client_tick_pre(&self, host: &mut dyn ClientHost, _: &mut ClientTickPreEvent) {
        let mut st = self.lock();
        if host.local_player().is_none() {
            return;
        }
        if !st.loaded {
            st.loaded = true;
            ui::load_settings(&mut st, &*host);
        }
        if host.consume_click(MOD_ID, "menu") && host.playing() {
            st.ui.search_focus = false;
            host.mod_screen_open(MOD_ID);
        }
        if st.ui.want_close {
            st.ui.want_close = false;
            host.mod_screen_close(MOD_ID);
            ui::save_settings(&mut st, &*host);
        }
        for (id, on) in std::mem::take(&mut st.changed) {
            logic::on_switch(&mut st, host, id, on);
        }
        logic::tick_pre(&mut st, host);
    }

    fn client_tick_post(&self, host: &mut dyn ClientHost, _: &mut ClientTickPostEvent) {
        let mut st = self.lock();
        if host.local_player().is_none() {
            return;
        }
        logic::tick_post(&mut st, host);
        if let Some(line) = st.notices.pop_front() {
            let _ = host.show_action_bar(Text::literal(line));
        }
        if st.dirty && st.rt.tick % 100 == 0 {
            ui::save_settings(&mut st, &*host);
        }
    }

    fn render_frame_pre(&self, host: &mut dyn ClientHost, event: &mut RenderFramePreEvent) {
        let mut st = self.lock();
        let now = host.millis();
        st.rt.fps_frames += 1;
        if st.rt.fps_window_ms == 0 {
            st.rt.fps_window_ms = now;
        }
        if now.saturating_sub(st.rt.fps_window_ms) >= 500 {
            let secs = (now - st.rt.fps_window_ms) as f64 / 1000.0;
            st.rt.fps = (f64::from(st.rt.fps_frames) / secs).round() as u32;
            st.rt.fps_frames = 0;
            st.rt.fps_window_ms = now;
        }
        st.rt.partial = event.world_partial_tick;
        logic::frame_pre(&mut st, host, event.partial_tick);
    }

    fn client_disconnecting(&self, host: &dyn ClientHost, _: &mut ClientDisconnectingEvent) {
        let mut st = self.lock();
        if st.dirty {
            ui::save_settings(&mut st, host);
        }
    }

    fn client_level_unload(&self, host: &mut dyn ClientHost, _: &mut ClientLevelUnloadEvent<'_>) {
        let mut st = self.lock();
        // Modules that changed the game's own settings give them back before the world goes.
        for id in [Id::FreeCam, Id::Performance] {
            if st.on(id) {
                st.m_mut(id).enabled = false;
                logic::on_switch(&mut st, host, id, false);
            }
        }
        if st.dirty {
            ui::save_settings(&mut st, &*host);
        }
        let ui_state = std::mem::take(&mut st.ui);
        st.rt = Rt::new();
        st.ui = ui_state;
        st.ui.expanded = None;
        st.notices.clear();
        st.changed.clear();
        st.loaded = false;
    }

    // -----------------------------------------------------------------------------------------
    // drawing
    // -----------------------------------------------------------------------------------------

    fn gui_render_post(&self, host: &dyn ClientHost, event: &mut GuiRenderPostEvent<'_>) {
        if event.gui_hidden || host.local_player().is_none() {
            return;
        }
        let mut st = self.lock();
        view::draw_hud(&st, host, &mut *event.batch);
        view::draw_world_overlays(&mut st, host, &mut *event.batch);
    }

    fn screen_render_post(&self, host: &dyn ClientHost, event: &mut ScreenRenderPostEvent<'_>) {
        if !Self::menu_open(host) {
            return;
        }
        let mut st = self.lock();
        ui::draw(&mut st, &mut *event.draw, event.screen.mouse);
    }

    // -----------------------------------------------------------------------------------------
    // menu input
    // -----------------------------------------------------------------------------------------

    fn screen_mouse_button_pressed_pre(&self, host: &dyn ClientHost, event: &mut ScreenMouseButtonPressedPreEvent<'_>) -> Flow {
        if !Self::menu_open(host) {
            return Flow::Continue;
        }
        ui::mouse_pressed(&mut self.lock(), host, event.screen.mouse, event.button)
    }

    fn screen_mouse_button_released_pre(&self, host: &dyn ClientHost, _event: &mut ScreenMouseButtonReleasedPreEvent<'_>) -> Flow {
        if !Self::menu_open(host) {
            return Flow::Continue;
        }
        ui::mouse_released(&mut self.lock());
        Flow::Cancel
    }

    fn screen_mouse_dragged_pre(&self, host: &dyn ClientHost, event: &mut ScreenMouseDraggedPreEvent<'_>) -> Flow {
        if !Self::menu_open(host) {
            return Flow::Continue;
        }
        ui::mouse_dragged(&mut self.lock(), event.screen.mouse)
    }

    fn screen_mouse_scrolled_pre(&self, host: &dyn ClientHost, event: &mut ScreenMouseScrolledPreEvent<'_>) -> Flow {
        if !Self::menu_open(host) {
            return Flow::Continue;
        }
        ui::mouse_scrolled(&mut self.lock(), event.scroll[1])
    }

    fn screen_key_pressed_pre(&self, host: &dyn ClientHost, event: &mut ScreenKeyPressedPreEvent<'_>) -> Flow {
        if !Self::menu_open(host) {
            return Flow::Continue;
        }
        let is_menu_key = !event.repeat && host.mod_key(MOD_ID, "menu").is_some_and(|(key, _)| key == event.key);
        ui::key_pressed(&mut self.lock(), event.key, is_menu_key)
    }

    fn screen_char_typed_pre(&self, host: &dyn ClientHost, event: &mut ScreenCharTypedPreEvent<'_>) -> Flow {
        if !Self::menu_open(host) {
            return Flow::Continue;
        }
        ui::char_typed(&mut self.lock(), event.c)
    }

    // -----------------------------------------------------------------------------------------
    // Free Cam
    // -----------------------------------------------------------------------------------------

    fn camera_pose(&self, _host: &dyn ClientHost, event: &mut CameraPoseEvent<'_>) {
        let st = self.lock();
        if !st.on(Id::FreeCam) {
            return;
        }
        if let Some(fc) = st.rt.fc {
            let t = f64::from(event.partial);
            for i in 0..3 {
                event.position[i] = fc.prev[i] + (fc.pos[i] - fc.prev[i]) * t;
            }
            event.yaw = fc.yaw;
            event.pitch = fc.pitch;
        }
    }

    fn camera_detached(&self, _host: &dyn ClientHost, _: &mut CameraDetachedEvent) -> Option<bool> {
        self.lock().on(Id::FreeCam).then_some(true)
    }

    fn movement_input(&self, _host: &dyn ClientHost, event: &mut MovementInputEvent) {
        if self.lock().on(Id::FreeCam) {
            event.forward = 0.0;
            event.strafe = 0.0;
            event.jump = false;
            event.sneak = false;
        }
    }

    fn key_mapping_pre(&self, _host: &mut dyn ClientHost, event: &mut KeyMappingPreEvent<'_>) -> Flow {
        if event.pressed && FREE_CAM_KEYS.contains(&event.mapping) && self.lock().on(Id::FreeCam) {
            return Flow::Cancel;
        }
        Flow::Continue
    }

    fn interaction_key_mapping_triggered(&self, _host: &mut dyn ClientHost, _: &mut InteractionKeyMappingTriggeredEvent) -> Flow {
        if self.lock().on(Id::FreeCam) { Flow::Cancel } else { Flow::Continue }
    }

    // -----------------------------------------------------------------------------------------
    // combat hooks
    // -----------------------------------------------------------------------------------------

    fn client_attack_target(&self, host: &mut dyn ClientHost, event: &mut ClientAttackTargetEvent<'_>) -> Flow {
        let mut st = self.lock();
        logic::attack_targets(&mut st, &*host, &mut *event.targets);
        Flow::Continue
    }

    fn client_click_input(&self, _host: &mut dyn ClientHost, event: &mut ClientClickInputEvent) -> Option<ClickInput> {
        let st = self.lock();
        if !st.on(Id::NoHitDelay) && !st.on(Id::FastPlace) {
            return None;
        }
        let mut input = event.vanilla.clone();
        logic::click_input(&st, &mut input);
        Some(input)
    }

    // -----------------------------------------------------------------------------------------
    // Reach (works where this game is also the server: singleplayer and "Open to LAN")
    // -----------------------------------------------------------------------------------------

    fn server_tick(&self, host: &mut dyn ServerHost, _event: &mut ServerTickEvent<'_>) {
        let mut st = self.lock();
        logic::reach_server(&mut st, host);
    }
}
