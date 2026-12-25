//! What each module does on a tick or a frame. The Rust twin of the Java modules.

use crate::core::Id;
use crate::state::{FreeCamState, ItemSets, State};
use crate::util::{self, V3};
use mod_api::{ClientHost, EntityRef, Hand, LivingRef};

/// True when the player is in a world and no screen (menu, inventory, chat) is open.
fn playing_free(host: &dyn ClientHost) -> bool {
    host.local_player().is_some() && host.current_screen().is_none() && host.mod_screen().is_none()
}

fn key_down(host: &dyn ClientHost, name: &str) -> bool {
    host.mapping_physical_down(name).ok().flatten().unwrap_or(false)
}

fn is_dead(host: &dyn ClientHost, me: EntityRef) -> bool {
    LivingRef::new(me).health(host).is_none_or(|h| h <= 0.0)
}

fn items<'a>(st: &'a mut State, host: &dyn ClientHost) -> &'a ItemSets {
    st.rt.items.get_or_insert_with(|| ItemSets::build(host))
}

/// The hit range the game really allows right now (3 blocks in vanilla).
fn real_reach(host: &dyn ClientHost, me: EntityRef) -> f64 {
    let l = LivingRef::new(me);
    for id in ["minecraft:entity_interaction_range", "minecraft:player.entity_interaction_range"] {
        if let Some(v) = l.attribute_value(host, id) {
            return v;
        }
    }
    3.0
}

fn hotbar(host: &dyn ClientHost) -> Vec<Option<mod_api::ItemStack>> {
    host.local_inventory().map(|v| v.into_iter().take(9).collect()).unwrap_or_default()
}

fn swing_attack(host: &mut dyn ClientHost) {
    let _ = host.click_mapping("key.attack");
}

// ---------------------------------------------------------------------------------------------
// enable / disable
// ---------------------------------------------------------------------------------------------

/// Runs once when a module is switched on or off (on the next client tick, with a host in hand).
pub fn on_switch(st: &mut State, host: &mut dyn ClientHost, id: Id, on: bool) {
    match (id, on) {
        (Id::KillAura, true) => {
            st.rt.ka_target = None;
            st.rt.ka_since = 100;
            st.rt.ka_ready = false;
        }
        (Id::KillAura, false) => {
            st.rt.ka_target = None;
            st.rt.ka_ready = false;
            st.rt.fire_at = None;
        }
        (Id::AimAssist, false) => st.rt.aa_target = None,
        (Id::AutoClicker, true) => {
            st.rt.ac_acc = 0.0;
            roll_cps(st);
        }
        (Id::ShieldBreaker, true) => {
            st.rt.sb_prev = None;
            st.rt.sb_idle = 0;
        }
        (Id::ShieldBreaker, false) => restore_slot(host, &mut st.rt.sb_prev),
        (Id::MaceUtility, false) => restore_slot(host, &mut st.rt.mu_prev),
        (Id::AutoTotem, true) => st.rt.at_wait = 0,
        (Id::WTap, false) => {
            if st.rt.wt_remaining > 0 {
                st.rt.wt_remaining = 0;
                resync_key(host, "key.forward");
            }
        }
        (Id::AutoSprint, false) => resync_key(host, "key.sprint"),
        (Id::AutoBridge, true) => st.rt.ab_cooldown = 0,
        (Id::FreeCam, true) => enable_free_cam(st, host),
        (Id::FreeCam, false) => disable_free_cam(st, host),
        (Id::Fullbright, true) => {
            if host.set_fullbright(true) {
                st.rt.fb_on = true;
            }
        }
        (Id::Fullbright, false) => {
            if st.rt.fb_on {
                host.set_fullbright(false);
            }
            st.rt.fb_on = false;
        }
        (Id::XRay, _) => {
            st.rt.xr_results.clear();
            st.rt.xr_queue.clear();
            st.rt.xr_visible.clear();
            st.rt.xr_cooldown = 0;
            st.rt.xr_refresh = 0;
            st.rt.xr_mask = xray_mask(st);
        }
        (Id::StorageEsp, _) => {
            st.rt.se_markers.clear();
            st.rt.se_timer = 0;
        }
        (Id::Performance, true) => performance_on(st, host),
        (Id::Performance, false) => performance_off(st, host),
        (Id::Reach, false) => st.rt.reach_restore = true,
        _ => {}
    }
}

fn restore_slot(host: &mut dyn ClientHost, slot: &mut Option<u8>) {
    if let Some(s) = slot.take() {
        let _ = host.select_hotbar_slot(s);
    }
}

/// Lets go of a key a module was holding down, handing it back to the physical keyboard.
fn resync_key(host: &mut dyn ClientHost, key: &str) {
    let physical = key_down(host, key);
    let _ = host.set_mapping_down(key, physical);
}

fn roll_cps(st: &mut State) {
    let (a, b) = {
        let m = st.m(Id::AutoClicker);
        (m.num("Min CPS"), m.num("Max CPS"))
    };
    let (lo, hi) = (a.min(b), a.max(b));
    st.rt.ac_cps = lo + st.rt.rng.next_f64() * (hi - lo);
}

// ---------------------------------------------------------------------------------------------
// start of tick
// ---------------------------------------------------------------------------------------------

pub fn tick_pre(st: &mut State, host: &mut dyn ClientHost) {
    st.rt.tick += 1;
    let Some((player, me)) = util::me(host) else { return };
    st.rt.my_uuid = me.known_uuid(host);
    let free = playing_free(host);
    let spectator = player.is_spectator(host).unwrap_or(false);
    let dead = is_dead(host, me);

    if st.on(Id::FreeCam) {
        free_cam_tick(st, host, free);
    }
    if st.on(Id::AutoSprint) && !st.on(Id::FreeCam) && key_down(host, "key.forward") && !me.is_shift_key_down(host).unwrap_or(false) {
        let _ = host.set_mapping_down("key.sprint", true);
    }
    if st.on(Id::Fly) {
        fly_tick(st, host, player, me, spectator);
    }
    if st.on(Id::WTap) && st.rt.wt_remaining < 0 {
        let (ticks, only_sprint) = {
            let m = st.m(Id::WTap);
            (m.int("Release ticks"), m.on("Only while sprinting"))
        };
        let sprinting = me.is_sprinting(host).unwrap_or(false);
        st.rt.wt_remaining = if only_sprint && !sprinting { 0 } else { ticks.max(1) };
    }
    if st.on(Id::WTap) && st.rt.wt_remaining > 0 {
        let _ = host.set_mapping_down("key.forward", false);
    }
    if st.on(Id::Velocity) {
        velocity_tick(st, host, me);
    }
    if st.on(Id::KillAura) {
        kill_aura_start(st, host, me, free && !spectator && !dead);
    }
    if st.on(Id::MaceUtility) && free && !spectator && !dead {
        mace_tick(st, host, me);
    }
    if st.on(Id::ShieldBreaker) {
        shield_breaker_tick(st, host, me);
    }
    if st.on(Id::NoFall) {
        no_fall_tick(st, host, player, me, spectator);
    }
}

// ---------------------------------------------------------------------------------------------
// end of tick
// ---------------------------------------------------------------------------------------------

pub fn tick_post(st: &mut State, host: &mut dyn ClientHost) {
    let Some((player, me)) = util::me(host) else { return };
    let free = playing_free(host);
    let spectator = player.is_spectator(host).unwrap_or(false);

    if st.on(Id::WTap) && st.rt.wt_remaining > 0 {
        st.rt.wt_remaining -= 1;
        if st.rt.wt_remaining == 0 {
            resync_key(host, "key.forward");
        }
    }
    if st.on(Id::AutoClicker) {
        auto_clicker_tick(st, host, free);
    }
    if st.on(Id::AutoTotem) {
        auto_totem_tick(st, host, me, spectator);
    }
    if st.on(Id::AutoBridge) {
        auto_bridge_tick(st, host, player, me, free && !spectator);
    }
    if st.on(Id::Fullbright) && !st.rt.fb_on && host.set_fullbright(true) {
        st.rt.fb_on = true;
    }
    if st.on(Id::XRay) {
        crate::scan::xray_tick(st, host, me);
    }
    if st.on(Id::StorageEsp) {
        crate::scan::storage_tick(st, host, me);
    }
}

// ---------------------------------------------------------------------------------------------
// every rendered frame
// ---------------------------------------------------------------------------------------------

pub fn frame_pre(st: &mut State, host: &mut dyn ClientHost, partial: f32) {
    let Some((_, me)) = util::me(host) else { return };
    let free = playing_free(host);
    if st.on(Id::FreeCam) {
        free_cam_look(st, host);
        return;
    }
    if !free || is_dead(host, me) {
        return;
    }
    if st.on(Id::AimAssist) {
        aim_assist_frame(st, host, me, partial);
    }
    if st.on(Id::KillAura) && st.m(Id::KillAura).on("Face target") {
        if let (Some(t), Some(from)) = (st.rt.ka_target, me.eye_position(host)) {
            if let Some(aim) = util::aim_point(host, t, partial, 0.8) {
                util::look_at(host, from, aim, 1.0, true);
            }
        }
    }
}

fn aim_assist_frame(st: &mut State, host: &mut dyn ClientHost, me: EntityRef, partial: f32) {
    let (range, fov, strength, height, players, only_attacking, vertical, sticky) = {
        let m = st.m(Id::AimAssist);
        (
            m.num("Range"),
            m.num("FOV"),
            m.num("Strength") as f32,
            m.num("Aim height"),
            m.on("Players only"),
            m.on("Only while attacking"),
            m.on("Vertical"),
            m.on("Stick to target"),
        )
    };
    if only_attacking && !key_down(host, "key.attack") {
        st.rt.aa_target = None;
        return;
    }
    let keep = sticky && util::still_good(host, &mut st.rt.kinds, me, st.rt.aa_target, partial, range, fov, players, height);
    if !keep {
        st.rt.aa_target = util::best_target(host, &mut st.rt.kinds, me, partial, range, fov, players, height);
    }
    let Some(t) = st.rt.aa_target else { return };
    let (Some(from), Some(aim)) = (me.eye_position(host), util::aim_point(host, t, partial, height)) else { return };
    util::look_at(host, from, aim, strength, vertical);
}

// ---------------------------------------------------------------------------------------------
// combat
// ---------------------------------------------------------------------------------------------

fn kill_aura_start(st: &mut State, host: &mut dyn ClientHost, me: EntityRef, active: bool) {
    st.rt.ka_since = st.rt.ka_since.saturating_add(1);
    st.rt.ka_ready = false;
    if !active {
        st.rt.ka_target = None;
        return;
    }
    let (range, players, face, wait_cd, cps) = {
        let m = st.m(Id::KillAura);
        (m.num("Range"), m.on("Players only"), m.on("Face target"), m.on("Wait for cooldown"), m.num("CPS (if no cooldown)"))
    };
    let reach = range.min(real_reach(host, me));
    // Pick a little further than the reach (distances are to the body), then check the exact reach.
    let pick = reach + 0.8;
    if !util::still_good(host, &mut st.rt.kinds, me, st.rt.ka_target, 1.0, pick, 360.0, players, 0.8) {
        st.rt.ka_target = util::best_target(host, &mut st.rt.kinds, me, 1.0, pick, 360.0, players, 0.8);
    }
    let Some(target) = st.rt.ka_target else { return };
    let (Some(eye), Some(aim)) = (me.eye_position(host), util::aim_point(host, target, 1.0, 0.8)) else { return };
    if face {
        util::look_at(host, eye, aim, 1.0, true);
    }
    st.rt.ka_ready = if wait_cd {
        host.local_attack_strength_scale(0.0).is_some_and(|s| s >= 0.95)
    } else {
        f64::from(st.rt.ka_since) >= (20.0 / cps).round().max(1.0)
    };
    if !st.rt.ka_ready {
        return;
    }
    // Attack inside the real reach only: the server ignores hits from further away.
    let Some(bb) = target.bounding_box(host) else { return };
    let eye_now = me.eye_position(host).unwrap_or(eye);
    if util::dist_sq_to_box(eye_now, bb) > reach * reach {
        return;
    }
    st.rt.ka_ready = false;
    st.rt.fire_at = Some(target);
    swing_attack(host);
    st.rt.ka_since = 0;
}

/// `client_attack_target`: Kill Aura and Mace Utility name their target, Hitbox widens the one you aim at.
pub fn attack_targets(st: &mut State, host: &dyn ClientHost, targets: &mut Vec<EntityRef>) {
    if let Some(t) = st.rt.fire_at.take() {
        targets.clear();
        targets.push(t);
        notify_attack(st);
        return;
    }
    if st.on(Id::Hitbox) {
        let (expand, players_only) = {
            let m = st.m(Id::Hitbox);
            (m.num("Expand"), m.on("Expand players only"))
        };
        if expand > 0.0 && targets.is_empty() {
            if let Some(t) = expanded_hit(st, host, expand, players_only) {
                targets.push(t);
            }
        }
    }
    if !targets.is_empty() {
        notify_attack(st);
    }
}

fn notify_attack(st: &mut State) {
    if st.on(Id::WTap) && st.rt.wt_remaining == 0 {
        st.rt.wt_remaining = -1; // resolved on the next tick, where a host can read the keys
    }
}

/// The entity the look ray hits once every hitbox is `expand` blocks bigger.
fn expanded_hit(st: &mut State, host: &dyn ClientHost, expand: f64, players_only: bool) -> Option<EntityRef> {
    let (_, me) = util::me(host)?;
    let eye = me.eye_position(host)?;
    let rot = host.local_rotation()?;
    let (yaw, pitch) = (f64::from(rot[0]).to_radians(), f64::from(rot[1]).to_radians());
    let dir = [-yaw.sin() * pitch.cos(), -pitch.sin(), yaw.cos() * pitch.cos()];
    let reach = real_reach(host, me) + expand;
    let mut best: Option<(f64, EntityRef)> = None;
    for e in util::living_entities(host, me) {
        if !util::valid_target(host, &mut st.rt.kinds, e, false) {
            continue;
        }
        if players_only && !st.rt.kinds.is_player(host, e) {
            continue;
        }
        let Some(bb) = e.bounding_box(host) else { continue };
        let b = [
            [bb[0][0] - expand, bb[0][1] - expand, bb[0][2] - expand],
            [bb[1][0] + expand, bb[1][1] + expand, bb[1][2] + expand],
        ];
        if let Some(t) = ray_box(eye, dir, b) {
            if t <= reach && best.is_none_or(|(bt, _)| t < bt) {
                best = Some((t, e));
            }
        }
    }
    best.map(|(_, e)| e)
}

/// Distance along a ray to a box, or None when it misses (slab method).
pub fn ray_box(o: V3, d: V3, b: [V3; 2]) -> Option<f64> {
    let (mut tmin, mut tmax) = (0.0_f64, f64::MAX);
    for i in 0..3 {
        if d[i].abs() < 1e-9 {
            if o[i] < b[0][i] || o[i] > b[1][i] {
                return None;
            }
        } else {
            let (mut t1, mut t2) = ((b[0][i] - o[i]) / d[i], (b[1][i] - o[i]) / d[i]);
            if t1 > t2 {
                std::mem::swap(&mut t1, &mut t2);
            }
            tmin = tmin.max(t1);
            tmax = tmax.min(t2);
            if tmin > tmax {
                return None;
            }
        }
    }
    Some(tmin)
}

fn auto_clicker_tick(st: &mut State, host: &mut dyn ClientHost, free: bool) {
    let (hold_only, entities_only, respect_cd) = {
        let m = st.m(Id::AutoClicker);
        (m.on("Only while holding attack"), m.on("Entities only"), m.on("Respect attack cooldown"))
    };
    if !free || (hold_only && !key_down(host, "key.attack")) {
        st.rt.ac_acc = 0.0;
        return;
    }
    st.rt.ac_acc += st.rt.ac_cps / 20.0;
    let mut guard = 0;
    while st.rt.ac_acc >= 1.0 && guard < 3 {
        guard += 1;
        st.rt.ac_acc -= 1.0;
        roll_cps(st);
        let on_entity = host.crosshair_living();
        if entities_only && !on_entity {
            continue;
        }
        if respect_cd && on_entity && host.local_attack_strength_scale(0.0).is_some_and(|s| s < 0.9) {
            continue;
        }
        swing_attack(host);
    }
    st.rt.ac_acc = st.rt.ac_acc.min(1.0);
}

fn shield_breaker_tick(st: &mut State, host: &mut dyn ClientHost, me: EntityRef) {
    let (switch_back, delay) = {
        let m = st.m(Id::ShieldBreaker);
        (m.on("Switch back"), m.int("Switch back delay (ticks)"))
    };
    let target = if st.on(Id::KillAura) && st.rt.ka_target.is_some() {
        st.rt.ka_target
    } else {
        host.crosshair_target().and_then(|c| match c {
            mod_api::CrosshairTarget::Entity { entity, .. } => Some(entity),
            _ => None,
        })
    };
    let blocking = target.is_some_and(|t| LivingRef::new(t).is_blocking(host).unwrap_or(false));
    let selected = host.local_selected_slot().unwrap_or(0);
    if blocking {
        st.rt.sb_idle = 0;
        let held_axe = LivingRef::new(me)
            .hand_item(host, Hand::Main)
            .is_some_and(|s| items(st, host).axes.contains(&s.item()));
        if !held_axe {
            let slots = hotbar(host);
            let axes = items(st, host).axes.clone();
            if let Some(i) = slots.iter().position(|s| s.as_ref().is_some_and(|s| axes.contains(&s.item()))) {
                if st.rt.sb_prev.is_none() {
                    st.rt.sb_prev = Some(selected);
                }
                let _ = host.select_hotbar_slot(i as u8);
            }
        }
    } else if st.rt.sb_prev.is_some() {
        st.rt.sb_idle += 1;
        if switch_back && st.rt.sb_idle >= delay {
            restore_slot(host, &mut st.rt.sb_prev);
            st.rt.sb_idle = 0;
        }
    }
}

fn auto_totem_tick(st: &mut State, host: &mut dyn ClientHost, me: EntityRef, spectator: bool) {
    if spectator || host.current_screen().is_some() {
        return;
    }
    let totem = items(st, host).totem;
    let Some(totem) = totem else { return };
    let off = LivingRef::new(me).hand_item(host, Hand::Off);
    if off.as_ref().is_some_and(|s| s.item() == totem) {
        st.rt.at_wait = 2;
        return;
    }
    if off.is_some() {
        return;
    }
    if st.rt.at_wait > 0 {
        st.rt.at_wait -= 1;
        return;
    }
    let Some(inv) = host.local_inventory() else { return };
    let Some(slot) = inv.iter().position(|s| s.as_ref().is_some_and(|s| s.item() == totem)) else { return };
    let selected = host.local_selected_slot().unwrap_or(0);
    // Bring the totem into the selected hotbar slot, then swap that slot with the offhand.
    if slot as u8 != selected && !host.swap_inventory_slots(slot as u8, selected) {
        return;
    }
    let _ = host.click_mapping("key.swapOffhand");
    st.rt.at_wait = 2;
}

fn mace_tick(st: &mut State, host: &mut dyn ClientHost, me: EntityRef) {
    let (range, min_fall, switch, players, face) = {
        let m = st.m(Id::MaceUtility);
        (m.num("Range"), m.num("Min fall (blocks)"), m.on("Switch to mace"), m.on("Players only"), m.on("Face target"))
    };
    let on_ground = host.local_is_on_ground();
    let y = me.position(host).map_or(0.0, |p| p[1]);
    if on_ground || me.is_in_water(host).unwrap_or(false) {
        st.rt.mu_fall_start = None;
        if on_ground {
            restore_slot(host, &mut st.rt.mu_prev);
        }
        return;
    }
    let start = *st.rt.mu_fall_start.get_or_insert(y);
    if y > start {
        st.rt.mu_fall_start = Some(y);
    }
    if start - y < min_fall {
        return;
    }
    let Some(target) = util::best_target(host, &mut st.rt.kinds, me, 1.0, range, 360.0, players, 0.8) else { return };
    let mace = items(st, host).mace;
    let Some(mace) = mace else { return };
    let held_mace = |host: &dyn ClientHost| LivingRef::new(me).hand_item(host, Hand::Main).is_some_and(|s| s.item() == mace);
    if !held_mace(host) {
        if !switch {
            return;
        }
        let slots = hotbar(host);
        let Some(i) = slots.iter().position(|s| s.as_ref().is_some_and(|s| s.item() == mace)) else { return };
        if st.rt.mu_prev.is_none() {
            st.rt.mu_prev = host.local_selected_slot();
        }
        let _ = host.select_hotbar_slot(i as u8);
        return; // the slot change applies this tick; the hit follows on the next one
    }
    if host.local_attack_strength_scale(0.0).is_some_and(|s| s < 0.9) {
        return;
    }
    if face {
        if let (Some(from), Some(aim)) = (me.eye_position(host), util::aim_point(host, target, 1.0, 0.8)) {
            util::look_at(host, from, aim, 1.0, true);
        }
    }
    st.rt.fire_at = Some(target);
    swing_attack(host);
}

fn velocity_tick(st: &mut State, host: &mut dyn ClientHost, me: EntityRef) {
    let (h, v, chance) = {
        let m = st.m(Id::Velocity);
        (m.num("Horizontal %") / 100.0, m.num("Vertical %") / 100.0, m.num("Chance %"))
    };
    let hurt = me.hurt_time(host).unwrap_or(0);
    let vel = me.velocity(host).unwrap_or([0.0; 3]);
    // The hit and the push can arrive on different ticks, so keep a short window after a new hit.
    if hurt > 0 && st.rt.ve_last_hurt == 0 {
        st.rt.ve_window = 4;
    } else if st.rt.ve_window > 0 {
        st.rt.ve_window -= 1;
    }
    st.rt.ve_last_hurt = hurt;
    if st.rt.ve_window > 0 {
        let prev = st.rt.ve_prev_vel;
        let jump = (vel[0] - prev[0]).hypot(vel[2] - prev[2]).max((vel[1] - prev[1]).abs());
        if jump > 0.15 {
            st.rt.ve_window = 0;
            if chance >= 100.0 || st.rt.rng.next_f64() * 100.0 < chance {
                host.set_local_player_velocity([vel[0] * h, vel[1] * v, vel[2] * h]);
                st.rt.ve_prev_vel = [vel[0] * h, vel[1] * v, vel[2] * h];
                return;
            }
        }
    }
    st.rt.ve_prev_vel = vel;
}

// ---------------------------------------------------------------------------------------------
// movement
// ---------------------------------------------------------------------------------------------

fn fly_tick(st: &mut State, host: &mut dyn ClientHost, player: mod_api::PlayerRef, me: EntityRef, spectator: bool) {
    if spectator || host.local_is_fall_flying() || host.local_is_flying() || st.on(Id::FreeCam) {
        return;
    }
    let (speed, vspeed) = {
        let m = st.m(Id::Fly);
        (m.num("Speed"), m.num("Vertical speed"))
    };
    let _ = (player, me);
    let yaw = host.local_rotation().map_or(0.0, |r| r[0]);
    let dir = util::move_direction(host, yaw);
    let (vx, vz) = dir.map_or((0.0, 0.0), |d| (d[0] * speed, d[1] * speed));
    let mut vy = 0.0;
    if key_down(host, "key.jump") {
        vy += vspeed;
    }
    if key_down(host, "key.sneak") {
        vy -= vspeed;
    }
    host.set_local_player_velocity([vx, vy, vz]);
}

fn no_fall_tick(st: &mut State, host: &mut dyn ClientHost, player: mod_api::PlayerRef, me: EntityRef, spectator: bool) {
    let _ = st;
    if spectator || player.is_creative(host).unwrap_or(false) || host.local_is_fall_flying() || host.local_is_on_ground() {
        return;
    }
    let falling = me.velocity(host).is_some_and(|v| v[1] < -0.5);
    if falling {
        // Claim the ground in the next move packet, so the server's fall counter resets.
        host.set_local_player_on_ground(true);
    }
}

fn enable_free_cam(st: &mut State, host: &mut dyn ClientHost) {
    let (Some(cam), Some(rot)) = (host.camera(), host.local_rotation()) else {
        st.set_enabled(Id::FreeCam, false);
        return;
    };
    st.rt.fc = Some(FreeCamState { pos: cam.position, prev: cam.position, yaw: cam.yaw, pitch: cam.pitch, saved_rot: rot });
    st.rt.fc_announced = false;
}

fn disable_free_cam(st: &mut State, host: &mut dyn ClientHost) {
    if let Some(fc) = st.rt.fc.take() {
        let _ = host.set_local_rotation(fc.saved_rot[0], fc.saved_rot[1]);
    }
    for key in ["key.forward", "key.back", "key.left", "key.right", "key.jump", "key.sneak", "key.sprint", "key.attack", "key.use"] {
        resync_key(host, key);
    }
}

/// Mouse looking: the game turns the player, so read how far and give the turn to the camera instead.
fn free_cam_look(st: &mut State, host: &mut dyn ClientHost) {
    let Some(mut fc) = st.rt.fc else { return };
    let Some(rot) = host.local_rotation() else { return };
    if host.current_screen().is_none() && host.mod_screen().is_none() {
        fc.yaw += util::wrap_degrees(rot[0] - fc.saved_rot[0]);
        fc.pitch = (fc.pitch + (rot[1] - fc.saved_rot[1])).clamp(-90.0, 90.0);
    }
    let _ = host.set_local_rotation(fc.saved_rot[0], fc.saved_rot[1]);
    st.rt.fc = Some(fc);
}

fn free_cam_tick(st: &mut State, host: &mut dyn ClientHost, free: bool) {
    let Some(mut fc) = st.rt.fc else { return };
    let Some((_, me)) = util::me(host) else { return };
    let (speed, fast, limit_chunks, max_dist) = {
        let m = st.m(Id::FreeCam);
        (m.num("Speed"), m.on("Sprint = 3x speed"), m.on("Stay inside loaded chunks"), m.num("Max distance"))
    };
    if !st.rt.fc_announced && limit_chunks {
        st.rt.fc_announced = true;
        let chunks = host.graphics_options().render_distance;
        let lim = (max_dist).min(((chunks - 1) as f64 * 16.0).max(8.0));
        st.notice(format!("Free Cam range: {} blocks", lim as i32));
    }
    let k = |name: &str| free && key_down(host, name);
    let forward = f64::from(i32::from(k("key.forward")) - i32::from(k("key.back")));
    let strafe = f64::from(i32::from(k("key.right")) - i32::from(k("key.left")));
    let vertical = f64::from(i32::from(k("key.jump")) - i32::from(k("key.sneak")));
    let sprint = k("key.sprint");
    // Hide the keys from the real player.
    for key in ["key.forward", "key.back", "key.left", "key.right", "key.jump", "key.sneak", "key.sprint", "key.attack", "key.use"] {
        let _ = host.set_mapping_down(key, false);
    }
    let yaw = f64::from(fc.yaw).to_radians();
    let pitch = f64::from(fc.pitch).to_radians();
    let look = [-yaw.sin() * pitch.cos(), -pitch.sin(), yaw.cos() * pitch.cos()];
    let right = [-yaw.cos(), 0.0, -yaw.sin()];
    let mut mv = [
        look[0] * forward + right[0] * strafe,
        look[1] * forward + vertical,
        look[2] * forward + right[2] * strafe,
    ];
    let len = (mv[0] * mv[0] + mv[1] * mv[1] + mv[2] * mv[2]).sqrt();
    if len > 1.0 {
        for c in &mut mv {
            *c /= len;
        }
    }
    let step = speed * 0.5 * if sprint && fast { 3.0 } else { 1.0 };
    fc.prev = fc.pos;
    for i in 0..3 {
        fc.pos[i] += mv[i] * step;
    }
    if let Some(p) = me.position(host) {
        let limit = if limit_chunks {
            let chunks = host.graphics_options().render_distance;
            max_dist.min(((chunks - 1) as f64 * 16.0).max(8.0))
        } else {
            max_dist
        };
        let (dx, dz) = (fc.pos[0] - p[0], fc.pos[2] - p[2]);
        let flat = dx.hypot(dz);
        if flat > limit {
            fc.pos[0] = p[0] + dx / flat * limit;
            fc.pos[2] = p[2] + dz / flat * limit;
        }
        fc.pos[1] = fc.pos[1].clamp(p[1] - 256.0, p[1] + 256.0);
    }
    st.rt.fc = Some(fc);
}

fn auto_bridge_tick(st: &mut State, host: &mut dyn ClientHost, player: mod_api::PlayerRef, me: EntityRef, active: bool) {
    if st.rt.ab_cooldown > 0 {
        st.rt.ab_cooldown -= 1;
        return;
    }
    let (delay, ahead, auto_switch, sneak_only) = {
        let m = st.m(Id::AutoBridge);
        (m.int("Delay (ticks)"), m.num("Look ahead"), m.on("Auto switch to blocks"), m.on("Only while sneaking"))
    };
    if !active || (sneak_only && !me.is_shift_key_down(host).unwrap_or(false)) {
        return;
    }
    let Some(level) = player.level(host) else { return };
    let Some(p) = me.position(host) else { return };
    let under = block_at(p[0], p[1] - 0.5, p[2]);
    let air: Vec<mod_api::BlockKey> = ["minecraft:air", "minecraft:cave_air", "minecraft:void_air"].iter().filter_map(|n| host.block_key(n)).collect();
    let empty = |host: &dyn ClientHost, pos: [i32; 3]| -> bool { level.block(host, pos).is_some_and(|b| air.contains(&b)) };
    let mut target = None;
    if empty(host, under) {
        target = Some(under);
    } else if host.local_is_on_ground() {
        let yaw = host.local_rotation().map_or(0.0, |r| r[0]);
        if let Some(d) = util::move_direction(host, yaw) {
            let a = block_at(p[0] + d[0] * ahead, p[1] - 0.5, p[2] + d[1] * ahead);
            if a != under && empty(host, a) {
                target = Some(a);
            }
        }
    }
    let Some(target) = target else { return };
    let block_items = items(st, host).blocks.clone();
    let holding_block = LivingRef::new(me).hand_item(host, Hand::Main).is_some_and(|s| block_items.contains(&s.item()));
    if !holding_block {
        if !auto_switch {
            return;
        }
        let slots = hotbar(host);
        let Some(i) = slots.iter().position(|s| s.as_ref().is_some_and(|s| block_items.contains(&s.item()))) else { return };
        let _ = host.select_hotbar_slot(i as u8);
        return; // placing continues once the new slot is selected
    }
    // Right-click the face of a solid neighbour, like a player would.
    const SIDES: [([i32; 3], u8); 5] = [([0, -1, 0], 1), ([0, 0, -1], 3), ([0, 0, 1], 2), ([-1, 0, 0], 5), ([1, 0, 0], 4)];
    for (off, face) in SIDES {
        let n = [target[0] + off[0], target[1] + off[1], target[2] + off[2]];
        if empty(host, n) {
            continue;
        }
        if host.send_use_item_on(n, face, false) {
            st.rt.ab_cooldown = delay;
        }
        return;
    }
}

fn block_at(x: f64, y: f64, z: f64) -> [i32; 3] {
    [x.floor() as i32, y.floor() as i32, z.floor() as i32]
}

// ---------------------------------------------------------------------------------------------
// misc
// ---------------------------------------------------------------------------------------------

use mod_api::{ClientOption as O, ClientOptionValue as V};

fn performance_on(st: &mut State, host: &mut dyn ClientHost) {
    let (rd, sd, entity, particles) = {
        let m = st.m(Id::Performance);
        (m.int("Render distance"), m.int("Simulation distance"), m.on("Short entity distance"), m.on("Minimal particles"))
    };
    let g = host.graphics_options();
    st.rt.perf_saved.clear();
    let set = |host: &mut dyn ClientHost, o: O, old: V, new: V, saved: &mut Vec<(O, V)>| {
        if host.set_client_option(o.clone(), new).is_ok() {
            saved.push((o, old));
        }
    };
    let mut saved = Vec::new();
    set(host, O::RenderDistance, V::Int(g.render_distance), V::Int(rd), &mut saved);
    set(host, O::SimulationDistance, V::Int(sd.min(rd).max(5)), V::Int(sd), &mut saved);
    // Keep the old simulation distance, not the clamp above.
    if let Some(entry) = saved.iter_mut().find(|(o, _)| *o == O::SimulationDistance) {
        entry.1 = V::Int(g.simulation_distance);
    }
    if entity {
        set(host, O::EntityDistance, V::Float(f64::from(g.entity_distance)), V::Float(0.5), &mut saved);
    }
    if particles {
        set(host, O::Particles, V::Int(i32::from(g.particles)), V::Int(2), &mut saved);
    }
    let n = saved.len();
    st.rt.perf_saved = saved;
    st.notice(format!("Performance mode on ({n} options changed)"));
}

fn performance_off(st: &mut State, host: &mut dyn ClientHost) {
    for (o, v) in std::mem::take(&mut st.rt.perf_saved) {
        let _ = host.set_client_option(o, v);
    }
}

fn xray_mask(st: &State) -> u8 {
    let m = st.m(Id::XRay);
    u8::from(m.on("Coal")) | (u8::from(m.on("Iron")) << 1) | (u8::from(m.on("Copper")) << 2)
}

pub fn xray_mask_now(st: &State) -> u8 {
    xray_mask(st)
}

/// The No Hit Delay and Fast Place part of `client_click_input`.
pub fn click_input(st: &State, input: &mut mod_api::ClickInput) {
    if st.on(Id::NoHitDelay) {
        input.miss_time = 0;
    }
    if st.on(Id::FastPlace) {
        input.right_click_delay = 0;
        input.use_delay = 0;
    }
}

// ---------------------------------------------------------------------------------------------
// Reach (server side: only where this game also runs the server)
// ---------------------------------------------------------------------------------------------

/// Raises the player's interaction ranges on the integrated server. The client has no way to
/// change an attribute, so on a server that is not this game, Reach does nothing.
pub fn reach_server(st: &mut State, host: &mut dyn mod_api::ServerHost) {
    const ENTITY: &str = "minecraft:entity_interaction_range";
    const BLOCK: &str = "minecraft:block_interaction_range";
    let Some(uuid) = st.rt.my_uuid else { return };
    let on = st.on(Id::Reach);
    if !on && !st.rt.reach_restore {
        return;
    }
    let Some(player) = host.player(uuid) else { return };
    let living = LivingRef::new(player.entity());
    if on {
        if st.rt.reach_orig.is_none() {
            if let (Some(e), Some(b)) = (living.attribute_base(host, ENTITY), living.attribute_base(host, BLOCK)) {
                st.rt.reach_orig = Some((e, b));
            }
        }
        let (hit, block) = {
            let m = st.m(Id::Reach);
            (m.num("Hit range"), m.num("Block range"))
        };
        living.set_attribute_base(host, ENTITY, hit);
        living.set_attribute_base(host, BLOCK, block);
    } else {
        if let Some((e, b)) = st.rt.reach_orig.take() {
            living.set_attribute_base(host, ENTITY, e);
            living.set_attribute_base(host, BLOCK, b);
        }
        st.rt.reach_restore = false;
    }
}
