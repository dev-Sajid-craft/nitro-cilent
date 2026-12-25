//! The Nitro Client menu (the Rust twin of `ClickGuiScreen.java`): category tabs, search,
//! module cards with settings, and the Presets tab. It is a Horizon mod screen, opened with the
//! menu key (Right Shift by default, rebindable in Controls).

use crate::core::{self, Cat, Id, Switches, PRESET_SLOTS};
use crate::state::State;
use mod_api::{ClientHost, DrawContext, Flow};

const PANEL_W: f32 = 430.0;
const SIDEBAR_W: f32 = 84.0;
const HEADER_H: f32 = 22.0;
const ROW_H: f32 = 18.0;
const SET_H: f32 = 14.0;

const C_PANEL: u32 = 0xE812_1220;
const C_SIDE: u32 = 0xF00B_0B16;
const C_CARD: u32 = 0xFF1C_1C2E;
const C_CARD_HOT: u32 = 0xFF26_2640;
const C_ACCENT: u32 = 0xFF55_FFFF;
const C_ON: u32 = 0xFF55_FF55;
const C_OFF: u32 = 0xFF88_8899;
const C_TEXT: u32 = 0xFFFF_FFFF;
const C_DIM: u32 = 0xFFAA_AABB;

#[derive(Default)]
pub struct Ui {
    pub cat: usize,
    pub search: String,
    pub search_focus: bool,
    pub scroll: f32,
    pub expanded: Option<Id>,
    /// A slider being dragged: module and setting index.
    pub drag: Option<(Id, usize)>,
    /// GUI size at the last draw, so input can lay the menu out the same way.
    pub size: [f32; 2],
    pub message: String,
    /// The menu asked to be closed (done on the next tick, where a mutable host exists).
    pub want_close: bool,
}

#[derive(Clone, Copy, PartialEq, Debug)]
enum Act {
    Cat(usize),
    Search,
    Toggle(Id),
    Expand(Id),
    Flip(Id, usize),
    Slider(Id, usize),
    ResetModule(Id),
    ResetAll,
    BuiltIn(usize),
    SaveSlot(usize),
    LoadSlot(usize),
}

struct Item {
    rect: [f32; 4],
    act: Act,
}

struct Layout {
    panel: [f32; 4],
    list: [f32; 4],
    items: Vec<Item>,
    max_scroll: f32,
}

fn inside(r: [f32; 4], p: [f32; 2]) -> bool {
    p[0] >= r[0] && p[0] < r[0] + r[2] && p[1] >= r[1] && p[1] < r[1] + r[3]
}

fn visible_modules(st: &State) -> Vec<Id> {
    let cat = Cat::ALL[st.ui.cat.min(Cat::ALL.len() - 1)];
    let q = st.ui.search.trim().to_lowercase();
    st.modules
        .iter()
        .filter(|m| if q.is_empty() { m.cat == cat } else { m.name.to_lowercase().contains(&q) })
        .map(|m| m.id)
        .collect()
}

fn layout(st: &State) -> Layout {
    let size = if st.ui.size[0] > 0.0 { st.ui.size } else { [854.0, 480.0] };
    let ph = (size[1] - 16.0).clamp(160.0, 300.0);
    let panel = [((size[0] - PANEL_W) / 2.0).floor(), ((size[1] - ph) / 2.0).floor(), PANEL_W, ph];
    let mut items = Vec::new();
    // Category tabs.
    for (i, _) in Cat::ALL.iter().enumerate() {
        items.push(Item { rect: [panel[0] + 4.0, panel[1] + HEADER_H + 6.0 + i as f32 * 20.0, SIDEBAR_W - 8.0, 17.0], act: Act::Cat(i) });
    }
    let cx = panel[0] + SIDEBAR_W + 4.0;
    let cw = panel[2] - SIDEBAR_W - 8.0;
    items.push(Item { rect: [cx, panel[1] + HEADER_H + 4.0, cw - 70.0, 15.0], act: Act::Search });
    items.push(Item { rect: [cx + cw - 66.0, panel[1] + HEADER_H + 4.0, 66.0, 15.0], act: Act::ResetAll });
    let list = [cx, panel[1] + HEADER_H + 23.0, cw, panel[3] - HEADER_H - 38.0];
    let preset_tab = st.ui.search.trim().is_empty() && Cat::ALL[st.ui.cat.min(4)] == Cat::Presets;

    let mut y = list[1] - st.ui.scroll;
    let push = |items: &mut Vec<Item>, rect: [f32; 4], act: Act| {
        // Only rows fully inside the list can be hit (the rest is scrolled out of view).
        if rect[1] >= list[1] && rect[1] + rect[3] <= list[1] + list[3] {
            items.push(Item { rect, act });
        }
    };
    let mut content_h = 0.0;
    if preset_tab {
        for i in 0..core::BUILT_IN_PRESETS.len() {
            push(&mut items, [cx, y, cw, ROW_H - 2.0], Act::BuiltIn(i));
            y += ROW_H;
            content_h += ROW_H;
        }
        for slot in 1..=PRESET_SLOTS {
            push(&mut items, [cx, y, cw / 2.0 - 2.0, ROW_H - 2.0], Act::SaveSlot(slot));
            push(&mut items, [cx + cw / 2.0, y, cw / 2.0 - 2.0, ROW_H - 2.0], Act::LoadSlot(slot));
            y += ROW_H;
            content_h += ROW_H;
        }
    } else {
        for id in visible_modules(st) {
            push(&mut items, [cx, y, cw - 22.0, ROW_H - 2.0], Act::Expand(id));
            push(&mut items, [cx + cw - 20.0, y, 20.0, ROW_H - 2.0], Act::Toggle(id));
            y += ROW_H;
            content_h += ROW_H;
            if st.ui.expanded == Some(id) {
                for (i, s) in st.m(id).settings.iter().enumerate() {
                    if s.is_toggle() {
                        push(&mut items, [cx + 6.0, y, cw - 12.0, SET_H - 1.0], Act::Flip(id, i));
                    } else {
                        push(&mut items, [cx + cw - 116.0, y + 2.0, 104.0, SET_H - 5.0], Act::Slider(id, i));
                    }
                    y += SET_H;
                    content_h += SET_H;
                }
                push(&mut items, [cx + 6.0, y, 90.0, SET_H - 1.0], Act::ResetModule(id));
                y += SET_H + 3.0;
                content_h += SET_H + 3.0;
            }
        }
    }
    let max_scroll = (content_h - list[3]).max(0.0);
    Layout { panel, list, items, max_scroll }
}

fn slider_rect(st: &State, id: Id, idx: usize) -> Option<[f32; 4]> {
    layout(st).items.iter().find(|i| i.act == Act::Slider(id, idx)).map(|i| i.rect)
}

fn set_slider(st: &mut State, id: Id, idx: usize, mouse_x: f32, rect: [f32; 4]) {
    let f = f64::from(((mouse_x - rect[0]) / rect[2]).clamp(0.0, 1.0));
    if let Some(s) = st.m_mut(id).settings.get_mut(idx) {
        s.set_fraction(f);
    }
    st.dirty = true;
}

// ---------------------------------------------------------------------------------------------
// drawing
// ---------------------------------------------------------------------------------------------

pub fn draw(st: &mut State, d: &mut dyn DrawContext, mouse: [f32; 2]) {
    st.ui.size = d.size();
    let lay = layout(st);
    // Keep the scroll inside the content (the content can shrink when a card collapses).
    if st.ui.scroll > lay.max_scroll {
        st.ui.scroll = lay.max_scroll;
    }
    let [x, y, w, h] = lay.panel;
    let size = d.size();
    d.fill([0.0, 0.0, size[0], size[1]], 0x6000_0000);
    d.fill(lay.panel, C_PANEL);
    d.fill([x, y, w, HEADER_H], C_SIDE);
    d.text(concat!("Nitro Client ", env!("CARGO_PKG_VERSION"), " (Rust edition)"), [x + 8.0, y + 7.0], C_ACCENT, true);
    d.fill([x, y + HEADER_H, SIDEBAR_W, h - HEADER_H], C_SIDE);
    let hint = "Right Shift / Esc: close";
    let hw = d.text_width(hint);
    d.text(hint, [x + w - hw - 6.0, y + 7.0], C_DIM, false);

    let _ = d.push_clip(lay.list);
    for item in &lay.items {
        let hot = inside(item.rect, mouse);
        let r = item.rect;
        match item.act {
            Act::Cat(i) => {
                let active = i == st.ui.cat && st.ui.search.trim().is_empty();
                d.fill(r, if active { C_CARD_HOT } else if hot { C_CARD } else { 0 });
                d.text(Cat::ALL[i].label(), [r[0] + 6.0, r[1] + 5.0], if active { C_ACCENT } else { C_TEXT }, true);
            }
            Act::Search => {
                d.fill(r, if st.ui.search_focus { 0xFF2A_2A44 } else { C_CARD });
                let caret = if st.ui.search_focus && (st.rt.tick / 10) % 2 == 0 { "_" } else { "" };
                let text = if st.ui.search.is_empty() && !st.ui.search_focus { "Search modules...".to_string() } else { format!("{}{caret}", st.ui.search) };
                d.text(&text, [r[0] + 4.0, r[1] + 4.0], if st.ui.search.is_empty() { C_OFF } else { C_TEXT }, false);
            }
            Act::ResetAll => {
                d.fill(r, if hot { 0xFF66_2222 } else { 0xFF44_1818 });
                d.text("Reset all", [r[0] + 12.0, r[1] + 4.0], C_TEXT, false);
            }
            Act::Expand(id) => {
                let m = st.m(id);
                d.fill(r, if hot { C_CARD_HOT } else { C_CARD });
                d.text(m.name, [r[0] + 6.0, r[1] + 5.0], if m.enabled { C_ON } else { C_TEXT }, true);
                if hot {
                    let tip = m.desc;
                    let tw = d.text_width(tip);
                    d.text(tip, [(r[0] + r[2] - tw - 6.0).max(r[0] + 100.0), r[1] + 5.0], C_DIM, false);
                }
            }
            Act::Toggle(id) => {
                let on = st.on(id);
                d.fill(r, if on { 0xFF22_8833 } else if hot { 0xFF55_5566 } else { 0xFF33_3344 });
                d.text(if on { "ON" } else { "off" }, [r[0] + if on { 4.0 } else { 3.0 }, r[1] + 5.0], C_TEXT, false);
            }
            Act::Flip(id, i) => {
                let s = &st.m(id).settings[i];
                d.fill(r, if hot { 0xFF22_2238 } else { 0xFF18_1828 });
                d.text(s.name, [r[0] + 4.0, r[1] + 3.0], C_TEXT, false);
                let v = s.display();
                let vw = d.text_width(&v);
                d.text(&v, [r[0] + r[2] - vw - 4.0, r[1] + 3.0], if s.as_bool() { C_ON } else { C_OFF }, false);
            }
            Act::Slider(id, i) => {
                let s = &st.m(id).settings[i];
                d.fill(r, 0xFF30_3048);
                d.fill([r[0], r[1], r[2] * s.fraction() as f32, r[3]], 0xFF2A_9AAA);
                let v = s.display();
                let vw = d.text_width(&v);
                d.text(&v, [r[0] + (r[2] - vw) / 2.0, r[1] - 1.0], C_TEXT, false);
                // The label sits at the left of the card.
                d.text(s.name, [lay.list[0] + 10.0, r[1] - 1.0], C_TEXT, false);
            }
            Act::ResetModule(_) => {
                d.fill(r, if hot { 0xFF66_2222 } else { 0xFF44_1818 });
                d.text("Reset module", [r[0] + 6.0, r[1] + 3.0], C_TEXT, false);
            }
            Act::BuiltIn(i) => {
                d.fill(r, if hot { C_CARD_HOT } else { C_CARD });
                d.text(&format!("Load preset: {}", core::BUILT_IN_PRESETS[i]), [r[0] + 6.0, r[1] + 5.0], C_ACCENT, true);
            }
            Act::SaveSlot(n) => {
                d.fill(r, if hot { C_CARD_HOT } else { C_CARD });
                d.text(&format!("Save to slot {n}"), [r[0] + 6.0, r[1] + 5.0], C_TEXT, true);
            }
            Act::LoadSlot(n) => {
                d.fill(r, if hot { C_CARD_HOT } else { C_CARD });
                d.text(&format!("Load slot {n}"), [r[0] + 6.0, r[1] + 5.0], C_ON, true);
            }
        }
    }
    let _ = d.pop_clip();
    if !st.ui.message.is_empty() {
        d.text(&st.ui.message, [lay.list[0] + 2.0, y + h - 12.0], C_DIM, false);
    }
}

// ---------------------------------------------------------------------------------------------
// input
// ---------------------------------------------------------------------------------------------

pub fn mouse_pressed(st: &mut State, host: &dyn ClientHost, mouse: [f32; 2], button: i32) -> Flow {
    let lay = layout(st);
    if !inside(lay.panel, mouse) {
        return Flow::Cancel;
    }
    st.ui.search_focus = false;
    let Some(hit) = lay.items.iter().rev().find(|i| inside(i.rect, mouse) && inside(clip_for(i, &lay), mouse)) else {
        return Flow::Cancel;
    };
    match hit.act {
        Act::Cat(i) => {
            st.ui.cat = i;
            st.ui.search.clear();
            st.ui.scroll = 0.0;
            st.ui.expanded = None;
        }
        Act::Search => st.ui.search_focus = true,
        Act::ResetAll => {
            for m in &mut st.modules {
                m.reset_settings();
            }
            st.ui.message = "All settings reset (modules keep their on/off state)".into();
            st.dirty = true;
        }
        Act::Expand(id) => {
            if button == 1 {
                st.toggle(id);
            } else {
                st.ui.expanded = if st.ui.expanded == Some(id) { None } else { Some(id) };
            }
        }
        Act::Toggle(id) => st.toggle(id),
        Act::Flip(id, i) => {
            if let Some(s) = st.m_mut(id).settings.get_mut(i) {
                s.flip();
            }
            st.dirty = true;
        }
        Act::Slider(id, i) => {
            st.ui.drag = Some((id, i));
            set_slider(st, id, i, mouse[0], hit.rect);
        }
        Act::ResetModule(id) => {
            st.m_mut(id).reset_settings();
            st.dirty = true;
        }
        Act::BuiltIn(i) => apply_built_in(st, core::BUILT_IN_PRESETS[i]),
        Act::SaveSlot(n) => save_slot(st, host, n),
        Act::LoadSlot(n) => load_slot(st, host, n),
    }
    Flow::Cancel
}

/// Items are clipped to the list, except the fixed header controls.
fn clip_for(item: &Item, lay: &Layout) -> [f32; 4] {
    match item.act {
        Act::Cat(_) | Act::Search | Act::ResetAll => lay.panel,
        _ => lay.list,
    }
}

pub fn mouse_released(st: &mut State) {
    st.ui.drag = None;
}

pub fn mouse_dragged(st: &mut State, mouse: [f32; 2]) -> Flow {
    if let Some((id, i)) = st.ui.drag {
        if let Some(r) = slider_rect(st, id, i) {
            set_slider(st, id, i, mouse[0], r);
        }
    }
    Flow::Cancel
}

pub fn mouse_scrolled(st: &mut State, dy: f64) -> Flow {
    let max = layout(st).max_scroll;
    st.ui.scroll = (st.ui.scroll - dy as f32 * 18.0).clamp(0.0, max);
    Flow::Cancel
}

pub fn key_pressed(st: &mut State, key: &str, is_menu_key: bool) -> Flow {
    if is_menu_key && !st.ui.search_focus {
        st.ui.want_close = true;
        return Flow::Cancel;
    }
    if st.ui.search_focus {
        match key {
            "key.keyboard.backspace" => {
                st.ui.search.pop();
                return Flow::Cancel;
            }
            "key.keyboard.enter" | "key.keyboard.keypad.enter" => {
                st.ui.search_focus = false;
                return Flow::Cancel;
            }
            "key.keyboard.escape" => {
                st.ui.search_focus = false;
                return Flow::Cancel;
            }
            _ => {}
        }
    }
    Flow::Continue
}

pub fn char_typed(st: &mut State, c: char) -> Flow {
    if st.ui.search_focus && !c.is_control() && st.ui.search.chars().count() < 24 {
        st.ui.search.push(c);
        st.ui.scroll = 0.0;
        return Flow::Cancel;
    }
    Flow::Continue
}

// ---------------------------------------------------------------------------------------------
// presets and saving
// ---------------------------------------------------------------------------------------------

/// Applies saved settings text and queues the on/off changes it causes.
pub fn load_text(st: &mut State, text: &str, apply_enabled: bool) {
    let before: Vec<(Id, bool)> = st.modules.iter().map(|m| (m.id, m.enabled)).collect();
    core::deserialize(&mut st.modules, text, apply_enabled);
    for (id, was) in before {
        let now = st.m(id).enabled;
        if now != was {
            st.changed.push((id, now));
        }
    }
    st.dirty = true;
}

fn apply_built_in(st: &mut State, name: &str) {
    let Some(keys) = core::built_in_preset(name) else { return };
    let ids: Vec<(Id, bool)> = st.modules.iter().filter(|m| m.id != Id::Hud).map(|m| (m.id, keys.contains(&m.key().as_str()))).collect();
    for (id, on) in ids {
        st.set_enabled(id, on);
    }
    st.ui.message = format!("Loaded preset {name}");
}

fn save_slot(st: &mut State, host: &dyn ClientHost, n: usize) {
    let text = core::serialize(&st.modules, Switches::All);
    let ok = core::slot_path(n).is_some_and(|p| host.data_files().write(&p, text.as_bytes()).is_ok());
    st.ui.message = if ok { format!("Saved slot {n}") } else { format!("Could not save slot {n}") };
}

fn load_slot(st: &mut State, host: &dyn ClientHost, n: usize) {
    let bytes = core::slot_path(n).and_then(|p| host.data_files().read(&p).ok());
    match bytes.and_then(|b| String::from_utf8(b).ok()) {
        Some(text) => {
            load_text(st, &text, true);
            st.ui.message = format!("Loaded slot {n}");
        }
        None => st.ui.message = format!("Slot {n} is empty"),
    }
}

pub fn save_settings(st: &mut State, host: &dyn ClientHost) {
    let text = core::serialize(&st.modules, Switches::HudOnly);
    if core::settings_path().is_some_and(|p| host.data_files().write(&p, text.as_bytes()).is_ok()) {
        st.dirty = false;
    }
}

pub fn load_settings(st: &mut State, host: &dyn ClientHost) {
    if let Some(text) = core::settings_path().and_then(|p| host.data_files().read(&p).ok()).and_then(|b| String::from_utf8(b).ok()) {
        load_text(st, &text, false);
    }
    st.dirty = false;
}
