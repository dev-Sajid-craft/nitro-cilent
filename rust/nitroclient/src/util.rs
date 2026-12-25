//! Small helpers shared by the modules: math, entity reads and target picking
//! (the Rust twin of `Util.java` and `Targets.java`).

use mod_api::{ClientHost, EntityRef, LivingRef, PlayerRef};
use std::collections::HashMap;

pub type V3 = [f64; 3];

/// The local player, if a world is open.
pub fn me(host: &dyn ClientHost) -> Option<(PlayerRef, EntityRef)> {
    let p = host.local_player()?;
    Some((p, p.entity()))
}

pub fn wrap_degrees(a: f32) -> f32 {
    let mut d = a % 360.0;
    if d >= 180.0 {
        d -= 360.0;
    }
    if d < -180.0 {
        d += 360.0;
    }
    d
}

pub fn dist(a: V3, b: V3) -> f64 {
    dist_sq(a, b).sqrt()
}

pub fn dist_sq(a: V3, b: V3) -> f64 {
    let (dx, dy, dz) = (a[0] - b[0], a[1] - b[1], a[2] - b[2]);
    dx * dx + dy * dy + dz * dz
}

/// {yaw, pitch} in Minecraft's convention for looking from one point at another.
pub fn yaw_pitch(from: V3, to: V3) -> (f32, f32) {
    let (dx, dy, dz) = (to[0] - from[0], to[1] - from[1], to[2] - from[2]);
    let horizontal = (dx * dx + dz * dz).sqrt();
    let yaw = (dz.atan2(dx).to_degrees() - 90.0) as f32;
    let pitch = (-dy.atan2(horizontal).to_degrees()) as f32;
    (yaw, pitch)
}

/// Squared distance from a point to a box (0 when inside).
pub fn dist_sq_to_box(p: V3, b: [V3; 2]) -> f64 {
    let mut s = 0.0;
    for i in 0..3 {
        let d = (b[0][i] - p[i]).max(0.0).max(p[i] - b[1][i]);
        s += d * d;
    }
    s
}

/// Maps an entity type to its id string (`minecraft:player`), built once from the registry.
#[derive(Default)]
pub struct KindCache {
    names: HashMap<u32, String>,
    filled: bool,
}

impl KindCache {
    fn fill(&mut self, host: &dyn ClientHost) {
        self.filled = true;
        for registry in ["minecraft:entity_type", "entity_type"] {
            let Some(ids) = host.registry_entries(registry) else { continue };
            for id in ids {
                let text = id.to_string();
                let Some(entry) = host.registry_entry(registry, &text) else { continue };
                if let Some(slot) = host.registry_entry_key_slot(&entry) {
                    self.names.insert(slot, text);
                }
            }
            if !self.names.is_empty() {
                break;
            }
        }
    }

    pub fn name(&mut self, host: &dyn ClientHost, e: EntityRef) -> Option<String> {
        if !self.filled {
            self.fill(host);
        }
        let kind = e.kind(host)?;
        let slot: u32 = (&kind).into();
        self.names.get(&slot).cloned()
    }

    pub fn is_player(&mut self, host: &dyn ClientHost, e: EntityRef) -> bool {
        match self.name(host, e) {
            Some(n) => n == "minecraft:player",
            // The registry could not be read: a player is the one living entity with a profile uuid.
            None => e.known_uuid(host).is_some() && LivingRef::new(e).health(host).is_some(),
        }
    }
}

/// Every living entity of the client's level (not yourself, not armor stands).
pub fn living_entities(host: &dyn ClientHost, my: EntityRef) -> Vec<EntityRef> {
    let Some(p) = host.local_player() else { return Vec::new() };
    let Some(level) = p.level(host) else { return Vec::new() };
    let Some(c) = my.position(host) else { return Vec::new() };
    let r = 160.0;
    let Some(all) = level.entities_in(host, [c[0] - r, c[1] - r, c[2] - r], [c[0] + r, c[1] + r, c[2] + r]) else {
        return Vec::new();
    };
    all.into_iter()
        .filter(|&e| e != my && e.is_alive(host) == Some(true) && LivingRef::new(e).health(host).is_some())
        .collect()
}

/// Whether `e` is something to aim at or attack.
pub fn valid_target(host: &dyn ClientHost, kinds: &mut KindCache, e: EntityRef, players_only: bool) -> bool {
    if e.is_alive(host) != Some(true) {
        return false;
    }
    if kinds.name(host, e).is_some_and(|n| n == "minecraft:armor_stand") {
        return false;
    }
    if LivingRef::new(e).health(host).is_none() {
        return false;
    }
    !players_only || kinds.is_player(host, e)
}

/// A point on the target's body. `frac` 0 is the feet, 0.9 head height, 1 the top of the head.
pub fn aim_point(host: &dyn ClientHost, e: EntityRef, partial: f32, frac: f64) -> Option<V3> {
    let p = e.position_at(host, partial)?;
    let b = e.bounding_box(host)?;
    let height = b[1][1] - b[0][1];
    Some([p[0], p[1] + height * frac, p[2]])
}

/// Angle in degrees between where the player looks and the point.
pub fn angle_to(look: (f32, f32), from: V3, point: V3) -> f64 {
    let (yaw, pitch) = yaw_pitch(from, point);
    let dyaw = wrap_degrees(yaw - look.0);
    let dpitch = pitch - look.1;
    f64::from(dyaw * dyaw + dpitch * dpitch).sqrt()
}

#[allow(clippy::too_many_arguments)]
pub fn still_good(
    host: &dyn ClientHost,
    kinds: &mut KindCache,
    my: EntityRef,
    target: Option<EntityRef>,
    partial: f32,
    range: f64,
    fov: f64,
    players_only: bool,
    frac: f64,
) -> bool {
    let Some(t) = target else { return false };
    if t == my || !valid_target(host, kinds, t, players_only) {
        return false;
    }
    let (Some(eye_pos), Some(aim), Some(rot)) = (my.eye_position(host), aim_point(host, t, partial, frac), host.local_rotation()) else {
        return false;
    };
    if dist(eye_pos, aim) > range {
        return false;
    }
    fov >= 360.0 || angle_to((rot[0], rot[1]), eye_pos, aim) <= fov / 2.0
}

/// Best target in range: the closest with a full 360 degree view, otherwise the one nearest the crosshair.
#[allow(clippy::too_many_arguments)]
pub fn best_target(
    host: &dyn ClientHost,
    kinds: &mut KindCache,
    my: EntityRef,
    partial: f32,
    range: f64,
    fov: f64,
    players_only: bool,
    frac: f64,
) -> Option<EntityRef> {
    let eye_pos = my.eye_position(host)?;
    let rot = host.local_rotation()?;
    let mut best = None;
    let mut best_score = f64::MAX;
    for e in living_entities(host, my) {
        if !valid_target(host, kinds, e, players_only) {
            continue;
        }
        let Some(aim) = aim_point(host, e, partial, frac) else { continue };
        let d = dist(eye_pos, aim);
        if d > range {
            continue;
        }
        let angle = angle_to((rot[0], rot[1]), eye_pos, aim);
        if fov < 360.0 && angle > fov / 2.0 {
            continue;
        }
        let score = if fov >= 360.0 { d } else { angle };
        if score < best_score {
            best_score = score;
            best = Some(e);
        }
    }
    best
}

/// Turns the player to look at `point`; `strength` 1.0 is an instant lock.
pub fn look_at(host: &mut dyn ClientHost, from: V3, point: V3, strength: f32, vertical: bool) {
    let Some(rot) = host.local_rotation() else { return };
    let (yaw, pitch) = yaw_pitch(from, point);
    let dyaw = wrap_degrees(yaw - rot[0]);
    let dpitch = pitch - rot[1];
    let new_yaw = rot[0] + dyaw * strength;
    let new_pitch = if vertical { (rot[1] + dpitch * strength).clamp(-90.0, 90.0) } else { rot[1] };
    let _ = host.set_local_rotation(new_yaw, new_pitch);
}

/// A tiny xorshift random source (no dependencies).
pub struct Rng(u64);

impl Rng {
    pub fn new(seed: u64) -> Self {
        Self(seed | 1)
    }

    pub fn next_f64(&mut self) -> f64 {
        let mut x = self.0;
        x ^= x << 13;
        x ^= x >> 7;
        x ^= x << 17;
        self.0 = x;
        (x >> 11) as f64 / (1u64 << 53) as f64
    }
}

/// Direction (unit vector, y = 0) the movement keys point in, relative to where the player looks.
pub fn move_direction(host: &dyn ClientHost, yaw_deg: f32) -> Option<[f64; 2]> {
    let down = |k: &str| host.mapping_physical_down(k).ok().flatten().unwrap_or(false);
    let forward = f64::from(i32::from(down("key.forward")) - i32::from(down("key.back")));
    let strafe = f64::from(i32::from(down("key.right")) - i32::from(down("key.left")));
    if forward == 0.0 && strafe == 0.0 {
        return None;
    }
    let yaw = f64::from(yaw_deg).to_radians();
    let (fx, fz) = (-yaw.sin(), yaw.cos());
    let (rx, rz) = (-yaw.cos(), -yaw.sin());
    let x = fx * forward + rx * strafe;
    let z = fz * forward + rz * strafe;
    let len = (x * x + z * z).sqrt();
    Some([x / len, z / len])
}
