use std::sync::{Mutex, OnceLock};
use tauri::{AppHandle, Manager};
use tauri_plugin_global_shortcut::{GlobalShortcutExt, Shortcut, ShortcutState};

static ACTIVE_SHORTCUT: OnceLock<Mutex<Option<String>>> = OnceLock::new();

fn active_slot() -> &'static Mutex<Option<String>> {
    ACTIVE_SHORTCUT.get_or_init(|| Mutex::new(None))
}

fn toggle_main_window_visibility(app: &AppHandle) {
    if let Some(window) = app.get_webview_window("main") {
        let visible = window.is_visible().unwrap_or(false);
        let minimized = window.is_minimized().unwrap_or(false);
        let focused = window.is_focused().unwrap_or(false);

        if visible && !minimized && focused {
            let _ = window.hide();
        } else {
            let _ = window.unminimize();
            let _ = window.show();
            let _ = window.set_focus();
        }
    }
}

pub fn apply_global_shortcut(app: &AppHandle, raw_shortcut: &str) -> Result<String, String> {
    let trimmed = raw_shortcut.trim().to_string();
    let previous = active_slot()
        .lock()
        .ok()
        .and_then(|guard| guard.clone());

    if let Some(ref prev_str) = previous {
        if let Ok(prev_parsed) = prev_str.parse::<Shortcut>() {
            let _ = app.global_shortcut().unregister(prev_parsed);
        }
    }

    if trimmed.is_empty() {
        if let Ok(mut guard) = active_slot().lock() {
            *guard = None;
        }
        return Ok(String::new());
    }

    let parsed = trimmed
        .parse::<Shortcut>()
        .map_err(|err| format!("快捷键格式不受支持（{trimmed}）：{err}"))?;

    if let Err(err) = app.global_shortcut().on_shortcut(parsed, |app, _shortcut, event| {
        if event.state() == ShortcutState::Pressed {
            toggle_main_window_visibility(app);
        }
    }) {
        // 注册失败时尽量恢复原有快捷键
        if let Some(ref prev_str) = previous {
            if let Ok(prev_parsed) = prev_str.parse::<Shortcut>() {
                let _ = app.global_shortcut().on_shortcut(prev_parsed, |app, _shortcut, event| {
                    if event.state() == ShortcutState::Pressed {
                        toggle_main_window_visibility(app);
                    }
                });
            }
        }
        return Err(format!(
            "全局快捷键 {trimmed} 注册失败，可能已被本机其他软件占用（{err}）"
        ));
    }

    if let Ok(mut guard) = active_slot().lock() {
        *guard = Some(trimmed.clone());
    }

    Ok(trimmed)
}
