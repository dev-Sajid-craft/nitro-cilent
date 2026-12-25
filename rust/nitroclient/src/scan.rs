//! The two scanners behind X-Ray and Storage ESP. They only collect markers; `view.rs` draws them.
//!
//! Horizon has no "give me every ore near me" call, so X-Ray reads blocks one by one, a small
//! cube ("cell") at a time, nearest first, with a fixed budget per tick. The result fills in over
//! a couple of seconds and then refreshes slowly.

use crate::core::Id;
use crate::state::{Marker, Ore, State};
use crate::util::{self, V3};
use mod_api::{ClientHost, EntityRef, LevelRef};

const CELL: i32 = 8;
/// Block reads per tick for each point of the "Scan speed" setting.
const BLOCKS_PER_SPEED: i32 = 512;
/// Ticks between two full sweeps.
const REFRESH_TICKS: i32 = 100;

/// (block name, color, group): group 0 always, 1 coal, 2 iron, 3 copper.
const ORES: &[(&str, u32, u8)] = &[
    ("diamond_ore", 0x33E6FF, 0),
    ("deepslate_diamond_ore", 0x33E6FF, 0),
    ("emerald_ore", 0x22DD55, 0),
    ("deepslate_emerald_ore", 0x22DD55, 0),
    ("gold_ore", 0xFFD633, 0),
    ("deepslate_gold_ore", 0xFFD633, 0),
    ("nether_gold_ore", 0xFFD633, 0),
    ("redstone_ore", 0xFF2222, 0),
    ("deepslate_redstone_ore", 0xFF2222, 0),
    ("lapis_ore", 0x2255FF, 0),
    ("deepslate_lapis_ore", 0x2255FF, 0),
    ("nether_quartz_ore", 0xEEEEEE, 0),
    ("ancient_debris", 0xA0522D, 0),
    ("coal_ore", 0x777777, 1),
    ("deepslate_coal_ore", 0x777777, 1),
    ("iron_ore", 0xD8AF93, 2),
    ("deepslate_iron_ore", 0xD8AF93, 2),
    ("copper_ore", 0xE07A3A, 3),
    ("deepslate_copper_ore", 0xE07A3A, 3),
];

fn build_ores(host: &dyn ClientHost) -> Vec<Ore> {
    ORES.iter()
        .filter_map(|&(name, rgb, kind)| {
            let key = host.block_key(&format!("minecraft:{name}"))?;
            Some(Ore { key, rgb, kind })
        })
        .collect()
}

fn cell_of(p: [i32; 3]) -> (i32, i32, i32) {
    (p[0].div_euclid(CELL), p[1].div_euclid(CELL), p[2].div_euclid(CELL))
}

fn level_of(host: &dyn ClientHost) -> Option<LevelRef> {
    host.local_player()?.level(host)
}

pub fn xray_tick(st: &mut State, host: &dyn ClientHost, me: EntityRef) {
    let (radius, max_markers, speed) = {
        let m = st.m(Id::XRay);
        (m.int("Radius"), m.int("Max markers") as usize, m.int("Scan speed"))
    };
    let mask = crate::logic::xray_mask_now(st);
    if mask != st.rt.xr_mask {
        st.rt.xr_mask = mask;
        st.rt.xr_results.clear();
        st.rt.xr_queue.clear();
        st.rt.xr_visible.clear();
    }
    let Some(level) = level_of(host) else { return };
    let Some(p) = me.position(host) else { return };
    let center = [p[0].floor() as i32, p[1].floor() as i32, p[2].floor() as i32];
    if st.rt.ores.is_none() {
        st.rt.ores = Some(build_ores(host));
    }
    let Some((min_y, max_y)) = level.height(host) else { return };

    // Start a sweep when the last one is done and the refresh time has passed.
    if st.rt.xr_queue.is_empty() && st.rt.xr_pending.is_none() {
        if st.rt.xr_cooldown > 0 {
            st.rt.xr_cooldown -= 1;
        } else {
            st.rt.xr_cooldown = REFRESH_TICKS;
            let c = cell_of(center);
            let reach = radius / CELL + 1;
            let mut cells = Vec::new();
            for dx in -reach..=reach {
                for dy in -reach..=reach {
                    for dz in -reach..=reach {
                        let cell = (c.0 + dx, c.1 + dy, c.2 + dz);
                        if cell.1 * CELL + CELL <= min_y || cell.1 * CELL > max_y {
                            continue;
                        }
                        cells.push((dx * dx + dy * dy + dz * dz, cell));
                    }
                }
            }
            cells.sort_by_key(|&(d, _)| d);
            st.rt.xr_queue.extend(cells.into_iter().map(|(_, cell)| cell));
            // Forget cells that left the area.
            st.rt.xr_results.retain(|k, _| (k.0 - c.0).abs() <= reach + 1 && (k.1 - c.1).abs() <= reach + 1 && (k.2 - c.2).abs() <= reach + 1);
        }
    }

    let mut budget = speed.max(1) * BLOCKS_PER_SPEED;
    let ores = st.rt.ores.take().unwrap_or_default();
    while budget > 0 {
        let Some(cell) = st.rt.xr_queue.pop_front() else { break };
        let origin = [cell.0 * CELL, cell.1 * CELL, cell.2 * CELL];
        if !level.is_loaded(host, origin) {
            st.rt.xr_results.remove(&cell);
            budget -= 1;
            continue;
        }
        let mut found = Vec::new();
        for x in 0..CELL {
            for y in 0..CELL {
                for z in 0..CELL {
                    let pos = [origin[0] + x, origin[1] + y, origin[2] + z];
                    if pos[1] < min_y || pos[1] >= max_y {
                        continue;
                    }
                    let Some(block) = level.block(host, pos) else { continue };
                    if let Some(ore) = ores.iter().find(|o| o.key == block) {
                        let shown = match ore.kind {
                            1 => mask & 1 != 0,
                            2 => mask & 2 != 0,
                            3 => mask & 4 != 0,
                            _ => true,
                        };
                        if shown {
                            found.push(Marker { pos, rgb: ore.rgb, dist_sq: 0.0 });
                        }
                    }
                }
            }
        }
        budget -= CELL * CELL * CELL;
        if found.is_empty() {
            st.rt.xr_results.remove(&cell);
        } else {
            st.rt.xr_results.insert(cell, found);
        }
    }
    st.rt.ores = Some(ores);

    // Rebuild the list that gets drawn: nearest ores first, cut to "Max markers".
    st.rt.xr_refresh -= 1;
    if st.rt.xr_refresh <= 0 {
        st.rt.xr_refresh = 5;
        let r2 = f64::from(radius * radius);
        let mut list: Vec<Marker> = st
            .rt
            .xr_results
            .values()
            .flatten()
            .filter_map(|m| {
                let d = util::dist_sq([f64::from(m.pos[0]) + 0.5, f64::from(m.pos[1]) + 0.5, f64::from(m.pos[2]) + 0.5], p);
                (d <= r2).then_some(Marker { dist_sq: d, ..*m })
            })
            .collect();
        list.sort_by(|a, b| a.dist_sq.total_cmp(&b.dist_sq));
        list.truncate(max_markers);
        st.rt.xr_visible = list;
    }
}

pub fn storage_tick(st: &mut State, host: &dyn ClientHost, me: EntityRef) {
    st.rt.se_timer -= 1;
    if st.rt.se_timer > 0 {
        return;
    }
    st.rt.se_timer = 20;
    let (range, chests, barrels, ender, shulker) = {
        let m = st.m(Id::StorageEsp);
        (m.num("Range"), m.on("Chests"), m.on("Barrels"), m.on("Ender chests"), m.on("Shulker boxes"))
    };
    let (Some(level), Some(p)) = (level_of(host), me.position(host)) else {
        st.rt.se_markers.clear();
        return;
    };
    let r = range.ceil() as i32;
    let c = [p[0].floor() as i32, p[1].floor() as i32, p[2].floor() as i32];
    let Some(list) = level.block_entities(host, [c[0] - r, c[1] - r, c[2] - r], [c[0] + r, c[1] + r, c[2] + r]) else {
        st.rt.se_markers.clear();
        return;
    };
    let mut out = Vec::new();
    for be in list {
        let name = be.id.strip_prefix("minecraft:").unwrap_or(&be.id);
        let rgb = match name {
            "chest" | "trapped_chest" if chests => 0xFFAA33,
            "barrel" if barrels => 0xC08050,
            "ender_chest" if ender => 0xB04CFF,
            "shulker_box" if shulker => 0xFF66CC,
            _ => continue,
        };
        let center: V3 = [f64::from(be.pos[0]) + 0.5, f64::from(be.pos[1]) + 0.5, f64::from(be.pos[2]) + 0.5];
        let d = util::dist_sq(center, p);
        if d <= range * range {
            out.push(Marker { pos: be.pos, rgb, dist_sq: d });
        }
    }
    st.rt.se_markers = out;
}
