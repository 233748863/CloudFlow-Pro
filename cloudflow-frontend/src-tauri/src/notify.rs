use crate::badge;
use crate::config;
use serde::{Deserialize, Serialize};
use std::sync::{Mutex, OnceLock};
use tauri::{AppHandle, Emitter, Manager};
use tauri_plugin_notification::NotificationExt;

const APP_ICON_PNG_BYTES: &[u8] = include_bytes!("../icons/128x128.png");

#[derive(Debug, Clone)]
struct PendingNotificationAction {
    route: String,
    created_at_ms: u64,
}

static PENDING_ACTION: OnceLock<Mutex<Option<PendingNotificationAction>>> = OnceLock::new();

fn pending_action_slot() -> &'static Mutex<Option<PendingNotificationAction>> {
    PENDING_ACTION.get_or_init(|| Mutex::new(None))
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct DesktopNotificationRequest {
    pub title: String,
    pub body: String,
    pub route: Option<String>,
    pub category: Option<String>,
    pub urgent: Option<bool>,
    pub force: Option<bool>,
}

#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct DesktopNotificationResult {
    pub dispatched: bool,
    pub reason: String,
}

#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct SystemNotificationStatus {
    pub os_toast_enabled: bool,
    pub app_toast_enabled: bool,
    pub aumid_registered: bool,
    pub aumid: String,
}

fn sanitize_route(route: Option<String>) -> Option<String> {
    route
        .map(|s| s.trim().to_string())
        .filter(|s| s.starts_with('/') && !s.starts_with("//") && s.len() <= 512)
}

pub fn record_notification_route(route: Option<String>) {
    let cleaned = sanitize_route(route);
    if let Ok(mut slot) = pending_action_slot().lock() {
        *slot = cleaned.map(|r| PendingNotificationAction {
            route: r,
            created_at_ms: config::now_epoch_ms(),
        });
    }
}

pub fn take_recent_notification_route() -> Option<String> {
    let now = config::now_epoch_ms();
    if let Ok(mut slot) = pending_action_slot().lock() {
        if let Some(action) = slot.take() {
            if now.saturating_sub(action.created_at_ms) <= 10 * 60 * 1000 {
                return Some(action.route);
            }
        }
    }
    None
}

fn focus_and_navigate(app: &AppHandle, route: Option<String>) {
    if let Some(window) = app.get_webview_window("main") {
        let _ = window.unminimize();
        let _ = window.show();
        let _ = window.set_focus();
    }
    if let Some(target_route) = route {
        if let Ok(mut slot) = pending_action_slot().lock() {
            *slot = None;
        }
        let _ = app.emit("cloudflow://navigate-route", target_route);
    }
}

/// 为当前用户注册 CloudFlow Pro 的 Windows AUMID（纯 HKCU 用户态，无需 UAC，确保免安装便携 .exe 也能正常触发 WinRT Toast 并展示应用名与新版图标）
#[cfg(target_os = "windows")]
pub fn ensure_windows_aumid_registered(app: &AppHandle) -> bool {
    use winreg::enums::HKEY_CURRENT_USER;
    use winreg::RegKey;

    let aumid = app.config().identifier.as_str();
    let icon_path = config::config_dir()
        .ok()
        .and_then(|dir| {
            let _ = std::fs::create_dir_all(&dir);
            let p = dir.join("app-icon.png");
            std::fs::write(&p, APP_ICON_PNG_BYTES).ok().map(|_| p)
        });

    let hkcu = RegKey::predef(HKEY_CURRENT_USER);
    let subkey = format!("Software\\Classes\\AppUserModelId\\{aumid}");
    let Ok((key, _)) = hkcu.create_subkey(&subkey) else {
        return false;
    };
    let _ = key.set_value("DisplayName", &"CloudFlow Pro");
    let _ = key.set_value("IconBackgroundColor", &"FF18181B");
    let _ = key.set_value("ShowInSettings", &1u32);
    if let Some(path) = icon_path {
        let _ = key.set_value("IconUri", &path.to_string_lossy().to_string());
    }
    true
}

#[cfg(not(target_os = "windows"))]
pub fn ensure_windows_aumid_registered(_app: &AppHandle) -> bool {
    true
}

#[cfg(target_os = "windows")]
pub fn get_system_notification_status(app: &AppHandle) -> SystemNotificationStatus {
    use winreg::enums::HKEY_CURRENT_USER;
    use winreg::RegKey;

    let aumid = app.config().identifier.clone();
    let hkcu = RegKey::predef(HKEY_CURRENT_USER);

    // 1. Windows 全局「获取来自应用和其他发送者的通知」开关（不存在时默认开启 = 1）
    let os_toast_enabled = hkcu
        .open_subkey("Software\\Microsoft\\Windows\\CurrentVersion\\PushNotifications")
        .ok()
        .and_then(|k| k.get_value::<u32, _>("ToastEnabled").ok())
        .map(|val| val != 0)
        .unwrap_or(true);

    // 2. Windows 针对 CloudFlow Pro 的应用级通知开关（不存在时默认开启 = 1）
    let app_key_path = format!(
        "Software\\Microsoft\\Windows\\CurrentVersion\\Notifications\\Settings\\{aumid}"
    );
    let app_toast_enabled = hkcu
        .open_subkey(&app_key_path)
        .ok()
        .and_then(|k| k.get_value::<u32, _>("Enabled").ok())
        .map(|val| val != 0)
        .unwrap_or(true);

    let aumid_key_path = format!("Software\\Classes\\AppUserModelId\\{aumid}");
    let aumid_registered = hkcu.open_subkey(&aumid_key_path).is_ok();

    SystemNotificationStatus {
        os_toast_enabled,
        app_toast_enabled,
        aumid_registered,
        aumid,
    }
}

#[cfg(not(target_os = "windows"))]
pub fn get_system_notification_status(app: &AppHandle) -> SystemNotificationStatus {
    SystemNotificationStatus {
        os_toast_enabled: true,
        app_toast_enabled: true,
        aumid_registered: true,
        aumid: app.config().identifier.clone(),
    }
}

#[cfg(target_os = "windows")]
pub fn open_windows_notification_settings() -> Result<(), String> {
    use std::os::windows::process::CommandExt;
    use std::process::Command;

    const CREATE_NO_WINDOW: u32 = 0x0800_0000;
    Command::new("cmd")
        .args(["/C", "start", "", "ms-settings:notifications"])
        .creation_flags(CREATE_NO_WINDOW)
        .spawn()
        .map_err(|err| format!("打开 Windows 系统通知设置失败: {err}"))?;
    Ok(())
}

#[cfg(not(target_os = "windows"))]
pub fn open_windows_notification_settings() -> Result<(), String> {
    Err("仅 Windows 支持打开系统通知设置".to_string())
}

#[cfg(target_os = "windows")]
fn show_windows_clickable_toast(
    app: &AppHandle,
    title: &str,
    body: &str,
    summary: &str,
    route: Option<String>,
) -> Result<(), String> {
    use tauri_winrt_notification::{Duration, Sound, Toast};

    let _ = ensure_windows_aumid_registered(app);
    let app_id = app.config().identifier.as_str();
    let app_for_click = app.clone();
    let route_for_click = route.clone();

    let build_toast = |id: &str| {
        let handle = app_for_click.clone();
        let target = route_for_click.clone();
        Toast::new(id)
            .title(title)
            .text1(body)
            .text2(summary)
            .sound(Some(Sound::Default))
            .duration(Duration::Short)
            .on_activated(move |_action| {
                focus_and_navigate(&handle, target.clone());
                Ok(())
            })
    };

    match build_toast(app_id).show() {
        Ok(()) => Ok(()),
        Err(_) => build_toast(Toast::POWERSHELL_APP_ID)
            .show()
            .map_err(|err| format!("发送 Windows WinRT 通知失败: {err}")),
    }
}

pub fn send_desktop_notification(
    app: &AppHandle,
    req: DesktopNotificationRequest,
) -> Result<DesktopNotificationResult, String> {
    let force = req.force.unwrap_or(false);
    let prefs = config::read_preferences();

    // 真实核查操作系统通知状态，若 Windows 已关闭通知则诚实回报，绝不静默假报成功
    let os_status = get_system_notification_status(app);
    if !os_status.os_toast_enabled {
        return Ok(DesktopNotificationResult {
            dispatched: false,
            reason: "os_notifications_disabled".to_string(),
        });
    }
    if !os_status.app_toast_enabled {
        return Ok(DesktopNotificationResult {
            dispatched: false,
            reason: "os_app_notifications_disabled".to_string(),
        });
    }

    if !force {
        if !prefs.notifications_enabled {
            return Ok(DesktopNotificationResult {
                dispatched: false,
                reason: "disabled".to_string(),
            });
        }
        if config::is_dnd_active(&prefs, config::now_epoch_ms()) {
            return Ok(DesktopNotificationResult {
                dispatched: false,
                reason: "dnd".to_string(),
            });
        }
        let category = req.category.as_deref().unwrap_or("APPROVAL");
        let category_allowed = match category {
            "APPROVAL" => prefs.notify_approval,
            "TICKET_RISK" => prefs.notify_ticket_risk,
            "ANNOUNCEMENT" => prefs.notify_announcement,
            _ => true,
        };
        if !category_allowed {
            return Ok(DesktopNotificationResult {
                dispatched: false,
                reason: "category_muted".to_string(),
            });
        }

        // 防骚扰：主窗口可见且处于前台聚焦状态时不重复弹系统原生通知
        if let Some(window) = app.get_webview_window("main") {
            let visible = window.is_visible().unwrap_or(false);
            let minimized = window.is_minimized().unwrap_or(false);
            let focused = window.is_focused().unwrap_or(false);
            if visible && !minimized && focused {
                return Ok(DesktopNotificationResult {
                    dispatched: false,
                    reason: "window_focused".to_string(),
                });
            }
        }
    }

    let title = req.title.trim();
    if title.is_empty() {
        return Err("通知标题不能为空".to_string());
    }
    let body = req.body.trim();
    let safe_route = sanitize_route(req.route);
    let summary = match req.category.as_deref() {
        Some("APPROVAL") => "CloudFlow 审批待办",
        Some("TICKET_RISK") => "CloudFlow 工单与预警",
        Some("ANNOUNCEMENT") => "CloudFlow 系统公告",
        _ => "CloudFlow Pro",
    };

    record_notification_route(safe_route.clone());

    #[cfg(target_os = "windows")]
    let shown_by_winrt = show_windows_clickable_toast(app, title, body, summary, safe_route).is_ok();
    #[cfg(not(target_os = "windows"))]
    let shown_by_winrt = false;

    if !shown_by_winrt {
        app.notification()
            .builder()
            .title(title)
            .body(body)
            .summary(summary)
            .show()
            .map_err(|err| format!("发送 Windows 系统通知失败: {err}"))?;
    }

    if prefs.flash_taskbar_on_urgent && req.urgent.unwrap_or(false) {
        badge::flash_taskbar_if_unfocused(app, false);
    }

    Ok(DesktopNotificationResult {
        dispatched: true,
        reason: "shown".to_string(),
    })
}
