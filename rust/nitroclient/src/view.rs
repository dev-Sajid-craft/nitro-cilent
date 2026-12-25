//! Everything Nitro Client draws over the world: HUD, ESP, health bars, storage and ore
//! markers, hitbox wireframes. Horizon has no 3D line drawing for mods, so boxes are projected
//! to the screen and drawn as thin 2D lines (visible through walls, which is what ESP wants).

use crate::core::Id;
use crate::state::{Marker, State};
use crate::util::{self, V3};
use mod_api::{ClientHost, DrawContext, EntityRef, LivingRef};

const WHITE: u32 = 0xFFFF_FFFF;

fn to_screen(host: &dyn ClientHost, size: [f32; 2], p: V3) -> Option<[f32; 2]> {
    let n = host.project(p)?;
    Some([(n[0] + 1.0) / 2.0 * size[0], (1.0 - n[1]) / 2.0 * size[1]])
}

fn argb(rgb: u32, a: u32) -> u32 {
    (a << 24) | (rgb & 0x00FF_FFFF)
}

/// A line of `w` pixels between two screen points.
fn line(d: &mut dyn DrawContext, a: [f32; 2], b: [f32; 2], w: f32, color: u32) {
    let (dx, dy) = (b[0] - a[0], b[1] - a[1]);
    let len = dx.hypot(dy);
    if len < 0.01 || len > 6000.0 {
        return;
    }
    let (nx, ny) = (-dy / len * w / 2.0, dx / len * w / 2.0);
    d.quad([[a[0] + nx, a[1] + ny], [b[0] + nx, b[1] + ny], [b[0] - nx, b[1] - ny], [a[0] - nx, a[1] - ny]], color);
}

/// The 12 edges of a world box.
fn wire_box(host: &dyn ClientHost, d: &mut dyn DrawContext, bb: [V3; 2], color: u32, w: f32) {
    let size = d.size();
    let (lo, hi) = (bb[0], bb[1]);
    let corner = |i: usize| -> V3 { [if i & 1 == 0 { lo[0] } else { hi[0] }, if i & 2 == 0 { lo[1] } else { hi[1] }, if i & 4 == 0 { lo[2] } else { hi[2] }] };
    let pts: Vec<Option<[f32; 2]>> = (0..8).map(|i| to_screen(host, size, corner(i))).collect();
    for i in 0..8usize {
        for bit in [1usize, 2, 4] {
            let j = i | bit;
            if j != i {
                if let (Some(a), Some(b)) = (pts[i], pts[j]) {
                    line(d, a, b, w, color);
                }
            }
        }
    }
}

fn centered_text(d: &mut dyn DrawContext, text: &str, x: f32, y: f32, color: u32) {
    let w = d.text_width(text);
    d.text(text, [x - w / 2.0, y], color, true);
}

fn block_box(pos: [i32; 3]) -> [V3; 2] {
    let p = [f64::from(pos[0]), f64::from(pos[1]), f64::from(pos[2])];
    [p, [p[0] + 1.0, p[1] + 1.0, p[2] + 1.0]]
}

/// The box of an entity shifted to where it is drawn between two ticks.
fn entity_box(host: &dyn ClientHost, e: EntityRef, partial: f32) -> Option<[V3; 2]> {
    let bb = e.bounding_box(host)?;
    let now = e.position(host)?;
    let at = e.position_at(host, partial).unwrap_or(now);
    let s = [at[0] - now[0], at[1] - now[1], at[2] - now[2]];
    Some([[bb[0][0] + s[0], bb[0][1] + s[1], bb[0][2] + s[2]], [bb[1][0] + s[0], bb[1][1] + s[1], bb[1][2] + s[2]]])
}

pub fn draw_world_overlays(st: &mut State, host: &dyn ClientHost, d: &mut dyn DrawContext) {
    let Some((_, me)) = util::me(host) else { return };
    let Some(my_pos) = me.position(host) else { return };
    let partial = st.rt.partial;
    let size = d.size();
    let screen_free = host.current_screen().is_none();

    let want_entities = st.on(Id::Esp) || st.on(Id::HealthBars) || (st.on(Id::Hitbox) && st.m(Id::Hitbox).on("Show hitboxes"));
    if want_entities {
        let ents = util::living_entities(host, me);
        if st.on(Id::Esp) {
            let (range, players, mobs, names) = {
                let m = st.m(Id::Esp);
                (m.num("Range"), m.on("Players"), m.on("Mobs"), m.on("Names"))
            };
            for &e in &ents {
                let is_player = st.rt.kinds.is_player(host, e);
                if !util::valid_target(host, &mut st.rt.kinds, e, false) || (is_player && !players) || (!is_player && !mobs) {
                    continue;
                }
                let Some(bb) = entity_box(host, e, partial) else { continue };
                if util::dist(e.position(host).unwrap_or(my_pos), my_pos) > range {
                    continue;
                }
                let color = if is_player { 0xFF55_FFFF } else { 0xFFFF_AA00 };
                wire_box(host, d, bb, color, 1.5);
                if names && is_player {
                    if let (Some(name), Some(p)) = (e.name(host), to_screen(host, size, [(bb[0][0] + bb[1][0]) / 2.0, bb[1][1] + 0.3, (bb[0][2] + bb[1][2]) / 2.0])) {
                        centered_text(d, &name, p[0], p[1] - 10.0, color);
                    }
                }
            }
        }
        if st.on(Id::HealthBars) {
            let (range, number, mobs) = {
                let m = st.m(Id::HealthBars);
                (m.num("Range"), m.on("Show hearts number"), m.on("Mobs too"))
            };
            for &e in &ents {
                let is_player = st.rt.kinds.is_player(host, e);
                if (!is_player && !mobs) || !util::valid_target(host, &mut st.rt.kinds, e, false) {
                    continue;
                }
                let Some(pos) = e.position(host) else { continue };
                if util::dist(pos, my_pos) > range {
                    continue;
                }
                let l = LivingRef::new(e);
                let (Some(hp), Some(max)) = (l.health(host), l.max_health(host)) else { continue };
                let Some(bb) = entity_box(host, e, partial) else { continue };
                let Some(p) = to_screen(host, size, [(bb[0][0] + bb[1][0]) / 2.0, bb[1][1] + 0.35, (bb[0][2] + bb[1][2]) / 2.0]) else { continue };
                let frac = (hp / max.max(1.0)).clamp(0.0, 1.0);
                let color = if frac > 0.6 { 0xFF55_FF55 } else if frac > 0.3 { 0xFFFF_DD33 } else { 0xFFFF_4444 };
                let (w, h) = (34.0, 4.0);
                d.fill([p[0] - w / 2.0 - 1.0, p[1] - 1.0, w + 2.0, h + 2.0], 0xAA00_0000);
                d.fill([p[0] - w / 2.0, p[1], w * frac, h], color);
                if number {
                    centered_text(d, &format!("{:.1}", hp / 2.0), p[0], p[1] - 10.0, color);
                }
            }
        }
        if st.on(Id::Hitbox) && st.m(Id::Hitbox).on("Show hitboxes") {
            let expand = st.m(Id::Hitbox).num("Expand");
            for &e in &ents {
                if !util::valid_target(host, &mut st.rt.kinds, e, false) {
                    continue;
                }
                let Some(pos) = e.position(host) else { continue };
                if util::dist(pos, my_pos) > 48.0 {
                    continue;
                }
                let Some(bb) = entity_box(host, e, partial) else { continue };
                wire_box(host, d, bb, 0xFFFF_FFFF, 1.0);
                if expand > 0.0 {
                    let g = |v: V3, s: f64| [v[0] + s, v[1] + s, v[2] + s];
                    wire_box(host, d, [g(bb[0], -expand), g(bb[1], expand)], 0xAAFF_4444, 1.0);
                }
            }
        }
    }

    if st.on(Id::StorageEsp) {
        let show_dist = st.m(Id::StorageEsp).on("Show distance");
        for m in &st.rt.se_markers {
            marker(host, d, size, m, show_dist, 0xFF);
        }
    }
    if st.on(Id::XRay) {
        let show_dist = st.m(Id::XRay).on("Show distance");
        for m in &st.rt.xr_visible {
            marker(host, d, size, m, show_dist, 0xFF);
        }
    }
    let _ = screen_free;
}

fn marker(host: &dyn ClientHost, d: &mut dyn DrawContext, size: [f32; 2], m: &Marker, show_dist: bool, alpha: u32) {
    let color = argb(m.rgb, alpha);
    wire_box(host, d, block_box(m.pos), color, 1.5);
    if show_dist {
        let c = [f64::from(m.pos[0]) + 0.5, f64::from(m.pos[1]) + 1.2, f64::from(m.pos[2]) + 0.5];
        if let Some(p) = to_screen(host, size, c) {
            centered_text(d, &format!("{:.0}m", m.dist_sq.sqrt()), p[0], p[1] - 8.0, color);
        }
    }
}

pub fn draw_hud(st: &State, host: &dyn ClientHost, d: &mut dyn DrawContext) {
    if !st.on(Id::Hud) {
        return;
    }
    let m = st.m(Id::Hud);
    d.text(concat!("Nitro Client ", env!("CARGO_PKG_VERSION"), " (Rust)"), [4.0, 4.0], 0xFF55_FFFF, true);
    let mut y = 16.0;
    if m.on("Coordinates") {
        if let Some((_, me)) = util::me(host) {
            if let Some(p) = me.position(host) {
                d.text(&format!("XYZ {:.1} {:.1} {:.1}", p[0], p[1], p[2]), [4.0, y], WHITE, true);
                y += 11.0;
            }
        }
    }
    if m.on("FPS") {
        d.text(&format!("FPS {}", st.rt.fps), [4.0, y], WHITE, true);
    }
    if m.on("Module list") {
        let [w, _] = d.size();
        let mut y = 4.0;
        for module in st.modules.iter().filter(|m| m.enabled && m.id != Id::Hud) {
            let tw = d.text_width(module.name);
            d.fill([w - tw - 7.0, y - 1.0, tw + 5.0, 11.0], 0x7000_0000);
            d.text(module.name, [w - tw - 4.0, y], 0xFF55_FF55, true);
            y += 11.0;
        }
    }
}
