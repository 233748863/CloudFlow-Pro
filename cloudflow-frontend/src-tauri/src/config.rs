use serde::{Deserialize, Serialize};
use std::path::PathBuf;
use std::time::{SystemTime, UNIX_EPOCH};
use tauri::{PhysicalPosition, PhysicalSize, WebviewWindow};

pub const DEFAULT_API_BASE_URL: &str = "http://localhost:9000";
pub const DEFAULT_GLOBAL_SHORTCUT: &str = "Alt+Shift+C";
pub const MIN_WINDOW_WIDTH: u32 = 1024;
pub const MIN_WINDOW_HEIGHT: u32 = 640;
pub const DEFAULT_WINDOW_WIDTH: u32 = 1360;
pub const DEFAULT_WINDOW_HEIGHT: u32 = 860;

const CONFIG_DIR_NAME: &str = "CloudFlow Pro";
const CONFIG_FILE_NAME: &str = "desktop-config.json";
const PREFS_FILE_NAME: &str = "desktop-prefs.json";
const WINDOW_STATE_FILE_NAME: &str = "window-state.json";

#[derive(Debug, Deserialize, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct DesktopConfigFile {
    pub api_base_url: Option<String>,
    pub ws_base_url: Option<String>,
}

#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct DesktopRuntimeConfig {
    pub api_base_url: String,
    pub ws_base_url: Option<String>,
    pub config_path: String,
    pub source: String,
}

#[derive(Debug, Clone, Deserialize, Serialize)]
#[serde(rename_all = "camelCase", default)]
pub struct DesktopPreferences {
    pub notifications_enabled: bool,
    pub notify_approval: bool,
    pub notify_ticket_risk: bool,
    pub notify_announcement: bool,
    pub flash_taskbar_on_urgent: bool,
    /// OFF | MANUAL | ONE_HOUR | TODAY
    pub dnd_mode: String,
    pub dnd_until_epoch_ms: Option<u64>,
    pub global_shortcut: String,
    pub start_minimized: bool,
    pub skipped_version_code: Option<i32>,
}

impl Default for DesktopPreferences {
    fn default() -> Self {
        Self {
            notifications_enabled: true,
            notify_approval: true,
            notify_ticket_risk: true,
            notify_announcement: true,
            flash_taskbar_on_urgent: true,
            dnd_mode: "OFF".to_string(),
            dnd_until_epoch_ms: None,
            global_shortcut: DEFAULT_GLOBAL_SHORTCUT.to_string(),
            start_minimized: false,
            skipped_version_code: None,
        }
    }
}

#[derive(Debug, Clone, Deserialize, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct WindowStateFile {
    pub x: i32,
    pub y: i32,
    pub width: u32,
    pub height: u32,
    pub maximized: bool,
}

#[derive(Debug, Clone, Copy)]
pub struct RectArea {
    pub x: i32,
    pub y: i32,
    pub width: i32,
    pub height: i32,
}

pub fn now_epoch_ms() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as u64)
        .unwrap_or(0)
}

pub fn is_dnd_active(prefs: &DesktopPreferences, now_ms: u64) -> bool {
    match prefs.dnd_mode.as_str() {
        "MANUAL" => true,
        "ONE_HOUR" | "TODAY" => prefs
            .dnd_until_epoch_ms
            .map(|until| until > now_ms)
            .unwrap_or(false),
        _ => false,
    }
}

pub fn normalize_base_url(value: Option<String>) -> Option<String> {
    value
        .map(|item| item.trim().trim_end_matches('/').to_string())
        .filter(|item| !item.is_empty())
}

pub fn is_allowed_http_url(url: &str) -> bool {
    let lower = url.to_ascii_lowercase();
    lower.starts_with("http://") || lower.starts_with("https://")
}

pub fn config_dir() -> Result<PathBuf, String> {
    if let Some(appdata) = std::env::var_os("APPDATA") {
        return Ok(PathBuf::from(appdata).join(CONFIG_DIR_NAME));
    }
    if let Some(xdg) = std::env::var_os("XDG_CONFIG_HOME") {
        return Ok(PathBuf::from(xdg).join(CONFIG_DIR_NAME));
    }
    if let Some(home) = std::env::var_os("HOME") {
        return Ok(PathBuf::from(home).join(".config").join(CONFIG_DIR_NAME));
    }
    Err("Cannot locate runtime config directory".to_string())
}

fn ensure_config_file_path(file_name: &str) -> Result<PathBuf, String> {
    let dir = config_dir()?;
    std::fs::create_dir_all(&dir)
        .map_err(|err| format!("Failed to create desktop config directory: {err}"))?;
    Ok(dir.join(file_name))
}

pub fn read_desktop_config() -> Result<DesktopRuntimeConfig, String> {
    let path = ensure_config_file_path(CONFIG_FILE_NAME)?;
    let fallback = || DesktopRuntimeConfig {
        api_base_url: DEFAULT_API_BASE_URL.to_string(),
        ws_base_url: None,
        config_path: path.to_string_lossy().to_string(),
        source: "default".to_string(),
    };

    let content = match std::fs::read_to_string(&path) {
        Ok(content) => content,
        Err(err) if err.kind() == std::io::ErrorKind::NotFound => return Ok(fallback()),
        Err(err) => return Err(format!("Failed to read desktop config file: {err}")),
    };

    let file: DesktopConfigFile = serde_json::from_str(&content)
        .map_err(|err| format!("Invalid desktop config JSON: {err}"))?;

    let api_base_url = normalize_base_url(file.api_base_url)
        .filter(|url| is_allowed_http_url(url))
        .unwrap_or_else(|| DEFAULT_API_BASE_URL.to_string());

    Ok(DesktopRuntimeConfig {
        api_base_url,
        ws_base_url: normalize_base_url(file.ws_base_url),
        config_path: path.to_string_lossy().to_string(),
        source: "file".to_string(),
    })
}

pub fn write_desktop_config(
    api_base_url: String,
    ws_base_url: Option<String>,
) -> Result<DesktopRuntimeConfig, String> {
    let normalized_api = normalize_base_url(Some(api_base_url))
        .filter(|url| is_allowed_http_url(url))
        .ok_or_else(|| "API base URL must start with http:// or https://".to_string())?;
    let normalized_ws = normalize_base_url(ws_base_url);
    let path = ensure_config_file_path(CONFIG_FILE_NAME)?;

    let payload = DesktopConfigFile {
        api_base_url: Some(normalized_api.clone()),
        ws_base_url: normalized_ws.clone(),
    };
    let serialized = serde_json::to_string_pretty(&payload)
        .map_err(|err| format!("Failed to serialize desktop config: {err}"))?;
    std::fs::write(&path, serialized)
        .map_err(|err| format!("Failed to write desktop config file: {err}"))?;

    Ok(DesktopRuntimeConfig {
        api_base_url: normalized_api,
        ws_base_url: normalized_ws,
        config_path: path.to_string_lossy().to_string(),
        source: "file".to_string(),
    })
}

pub fn read_preferences() -> DesktopPreferences {
    let Ok(path) = ensure_config_file_path(PREFS_FILE_NAME) else {
        return DesktopPreferences::default();
    };
    let Ok(content) = std::fs::read_to_string(&path) else {
        return DesktopPreferences::default();
    };
    let mut prefs: DesktopPreferences = serde_json::from_str(&content).unwrap_or_default();
    // 若定时免打扰已到期，自动回落为 OFF
    if matches!(prefs.dnd_mode.as_str(), "ONE_HOUR" | "TODAY") {
        let expired = prefs
            .dnd_until_epoch_ms
            .map(|until| until <= now_epoch_ms())
            .unwrap_or(true);
        if expired {
            prefs.dnd_mode = "OFF".to_string();
            prefs.dnd_until_epoch_ms = None;
            let _ = write_preferences(&prefs);
        }
    }
    prefs
}

pub fn write_preferences(prefs: &DesktopPreferences) -> Result<DesktopPreferences, String> {
    let path = ensure_config_file_path(PREFS_FILE_NAME)?;
    let serialized = serde_json::to_string_pretty(prefs)
        .map_err(|err| format!("Failed to serialize desktop preferences: {err}"))?;
    std::fs::write(&path, serialized)
        .map_err(|err| format!("Failed to write desktop preferences: {err}"))?;
    Ok(prefs.clone())
}

pub fn read_window_state() -> Option<WindowStateFile> {
    let path = ensure_config_file_path(WINDOW_STATE_FILE_NAME).ok()?;
    let content = std::fs::read_to_string(path).ok()?;
    serde_json::from_str(&content).ok()
}

pub fn write_window_state(state: &WindowStateFile) -> Result<(), String> {
    if state.width < MIN_WINDOW_WIDTH || state.height < MIN_WINDOW_HEIGHT {
        return Ok(());
    }
    let path = ensure_config_file_path(WINDOW_STATE_FILE_NAME)?;
    let serialized = serde_json::to_string_pretty(state)
        .map_err(|err| format!("Failed to serialize window state: {err}"))?;
    std::fs::write(&path, serialized)
        .map_err(|err| format!("Failed to write window state: {err}"))?;
    Ok(())
}

pub fn is_window_rect_visible_on_any_monitor(
    state: &WindowStateFile,
    monitors: &[RectArea],
) -> bool {
    if state.width < MIN_WINDOW_WIDTH || state.height < MIN_WINDOW_HEIGHT {
        return false;
    }
    if monitors.is_empty() {
        return false;
    }
    let win_left = state.x;
    let win_top = state.y;
    let win_right = state.x.saturating_add(state.width as i32);
    let win_bottom = state.y.saturating_add(state.height as i32);

    monitors.iter().any(|mon| {
        let mon_left = mon.x;
        let mon_top = mon.y;
        let mon_right = mon.x.saturating_add(mon.width);
        let mon_bottom = mon.y.saturating_add(mon.height);

        let overlap_w = (win_right.min(mon_right) - win_left.max(mon_left)).max(0);
        let overlap_h = (win_bottom.min(mon_bottom) - win_top.max(mon_top)).max(0);
        // 至少有 160x100 物理像素可见，且标题栏顶部在屏幕工作区垂直范围内（可拖动）
        overlap_w >= 160 && overlap_h >= 100 && win_top >= mon_top - 16 && win_top <= mon_bottom - 48
    })
}

pub fn restore_window_state_safely(window: &WebviewWindow) {
    let monitors: Vec<RectArea> = window
        .available_monitors()
        .unwrap_or_default()
        .into_iter()
        .map(|monitor| {
            let area = monitor.work_area();
            RectArea {
                x: area.position.x,
                y: area.position.y,
                width: area.size.width as i32,
                height: area.size.height as i32,
            }
        })
        .collect();

    if let Some(saved) = read_window_state() {
        if is_window_rect_visible_on_any_monitor(&saved, &monitors) {
            let _ = window.set_size(PhysicalSize::new(saved.width, saved.height));
            let _ = window.set_position(PhysicalPosition::new(saved.x, saved.y));
            if saved.maximized {
                let _ = window.maximize();
            }
            return;
        }
    }

    // 副屏拔出或首次启动：回落至默认安全尺寸并居中当前主屏
    let _ = window.set_size(tauri::LogicalSize::new(
        DEFAULT_WINDOW_WIDTH as f64,
        DEFAULT_WINDOW_HEIGHT as f64,
    ));
    let _ = window.center();
}

pub fn capture_and_save_window_state(window: &WebviewWindow) {
    let Ok(minimized) = window.is_minimized() else {
        return;
    };
    if minimized {
        return;
    }
    let maximized = window.is_maximized().unwrap_or(false);
    if maximized {
        // 最大化时保留之前非最大化坐标尺寸，只更新 maximized 标志，避免还原时撑满屏幕
        let mut next = read_window_state().unwrap_or(WindowStateFile {
            x: 120,
            y: 80,
            width: DEFAULT_WINDOW_WIDTH,
            height: DEFAULT_WINDOW_HEIGHT,
            maximized: true,
        });
        next.maximized = true;
        let _ = write_window_state(&next);
        return;
    }

    if let (Ok(pos), Ok(size)) = (window.outer_position(), window.outer_size()) {
        // Windows 最小化瞬态常报 -32000 坐标，直接过滤
        if pos.x <= -10000 || pos.y <= -10000 {
            return;
        }
        let state = WindowStateFile {
            x: pos.x,
            y: pos.y,
            width: size.width,
            height: size.height,
            maximized: false,
        };
        let _ = write_window_state(&state);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_window_visible_on_disconnected_secondary_monitor_falls_back() {
        let primary = vec![RectArea {
            x: 0,
            y: 0,
            width: 1920,
            height: 1040,
        }];
        let on_removed_right_monitor = WindowStateFile {
            x: 2000,
            y: 100,
            width: 1360,
            height: 860,
            maximized: false,
        };
        assert!(!is_window_rect_visible_on_any_monitor(
            &on_removed_right_monitor,
            &primary
        ));

        let valid_primary = WindowStateFile {
            x: 160,
            y: 90,
            width: 1360,
            height: 860,
            maximized: false,
        };
        assert!(is_window_rect_visible_on_any_monitor(
            &valid_primary,
            &primary
        ));
    }

    #[test]
    fn test_dnd_expiry() {
        let mut prefs = DesktopPreferences::default();
        assert!(!is_dnd_active(&prefs, 1_000));

        prefs.dnd_mode = "ONE_HOUR".to_string();
        prefs.dnd_until_epoch_ms = Some(5_000);
        assert!(is_dnd_active(&prefs, 4_999));
        assert!(!is_dnd_active(&prefs, 5_000));

        prefs.dnd_mode = "MANUAL".to_string();
        assert!(is_dnd_active(&prefs, 999_999));
    }
}
