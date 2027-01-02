#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

mod badge;
mod config;
mod deeplink;
mod http_proxy;
mod notify;
mod shortcuts;
mod updater;

use config::{DesktopPreferences, DesktopRuntimeConfig};
use http_proxy::{ProxyHttpRequest, ProxyHttpResponse};
use notify::{DesktopNotificationRequest, DesktopNotificationResult, SystemNotificationStatus};
use std::sync::atomic::{AtomicBool, AtomicU64, Ordering};
use std::sync::{Mutex, OnceLock};
use tauri::menu::{CheckMenuItem, Menu, MenuItem, PredefinedMenuItem};
use tauri::tray::{MouseButton, MouseButtonState, TrayIconBuilder, TrayIconEvent};
use tauri::{AppHandle, Emitter, Manager, WindowEvent};
use tauri_plugin_autostart::{MacosLauncher, ManagerExt as AutostartManagerExt};
use tauri_plugin_deep_link::DeepLinkExt;
use updater::{DesktopRuntimeInfo, DownloadUpdateRequest, VerifiedUpdatePackage};

static ALLOW_EXIT: AtomicBool = AtomicBool::new(false);
static LAST_WINDOW_SAVE_TICK: AtomicU64 = AtomicU64::new(0);
static DND_MENU_ITEM: OnceLock<Mutex<Option<CheckMenuItem<tauri::Wry>>>> = OnceLock::new();

fn dnd_menu_slot() -> &'static Mutex<Option<CheckMenuItem<tauri::Wry>>> {
    DND_MENU_ITEM.get_or_init(|| Mutex::new(None))
}

fn sync_tray_dnd_checked(active: bool) {
    if let Ok(guard) = dnd_menu_slot().lock() {
        if let Some(item) = guard.as_ref() {
            let _ = item.set_checked(active);
        }
    }
}

fn show_and_focus_main_window(app: &AppHandle) {
    if let Some(window) = app.get_webview_window("main") {
        let _ = window.unminimize();
        let _ = window.show();
        let _ = window.set_focus();
    }
    if let Some(route) = notify::take_recent_notification_route() {
        let _ = app.emit("cloudflow://navigate-route", route);
    }
}

#[tauri::command]
fn load_desktop_config() -> Result<DesktopRuntimeConfig, String> {
    config::read_desktop_config()
}

#[tauri::command]
fn save_desktop_config(
    api_base_url: String,
    ws_base_url: Option<String>,
) -> Result<DesktopRuntimeConfig, String> {
    config::write_desktop_config(api_base_url, ws_base_url)
}

#[tauri::command]
fn get_desktop_preferences() -> DesktopPreferences {
    config::read_preferences()
}

#[tauri::command]
fn save_desktop_preferences(
    app: AppHandle,
    prefs: DesktopPreferences,
) -> Result<DesktopPreferences, String> {
    let saved = config::write_preferences(&prefs)?;
    let dnd_active = config::is_dnd_active(&saved, config::now_epoch_ms());
    sync_tray_dnd_checked(dnd_active);
    let _ = app.emit("cloudflow://prefs-updated", saved.clone());
    Ok(saved)
}

#[tauri::command]
fn set_dnd_mode(
    app: AppHandle,
    mode: String,
    until_epoch_ms: Option<u64>,
) -> Result<DesktopPreferences, String> {
    let normalized = mode.trim().to_ascii_uppercase();
    if !matches!(normalized.as_str(), "OFF" | "MANUAL" | "ONE_HOUR" | "TODAY") {
        return Err("免打扰模式仅支持 OFF / MANUAL / ONE_HOUR / TODAY".to_string());
    }
    let mut prefs = config::read_preferences();
    prefs.dnd_mode = normalized;
    prefs.dnd_until_epoch_ms = if prefs.dnd_mode == "OFF" || prefs.dnd_mode == "MANUAL" {
        None
    } else {
        until_epoch_ms
    };
    let saved = config::write_preferences(&prefs)?;
    sync_tray_dnd_checked(config::is_dnd_active(&saved, config::now_epoch_ms()));
    let _ = app.emit("cloudflow://prefs-updated", saved.clone());
    Ok(saved)
}

#[tauri::command]
fn get_autostart_enabled(app: AppHandle) -> Result<bool, String> {
    app.autolaunch()
        .is_enabled()
        .map_err(|err| format!("查询开机自启状态失败: {err}"))
}

#[tauri::command]
fn set_autostart_enabled(app: AppHandle, enabled: bool) -> Result<bool, String> {
    let manager = app.autolaunch();
    if enabled {
        manager
            .enable()
            .map_err(|err| format!("开启开机自启失败: {err}"))?;
    } else {
        manager
            .disable()
            .map_err(|err| format!("关闭开机自启失败: {err}"))?;
    }
    manager
        .is_enabled()
        .map_err(|err| format!("验证开机自启状态失败: {err}"))
}

#[tauri::command]
fn update_global_shortcut(app: AppHandle, shortcut: String) -> Result<DesktopPreferences, String> {
    let registered = shortcuts::apply_global_shortcut(&app, &shortcut)?;
    let mut prefs = config::read_preferences();
    prefs.global_shortcut = registered;
    let saved = config::write_preferences(&prefs)?;
    let _ = app.emit("cloudflow://prefs-updated", saved.clone());
    Ok(saved)
}

#[tauri::command]
fn consume_pending_deep_links() -> Vec<String> {
    deeplink::take_pending_deep_links()
}

#[tauri::command]
fn set_unread_badge(app: AppHandle, count: u32) -> Result<(), String> {
    badge::apply_unread_badge(&app, count)
}

#[tauri::command]
fn send_desktop_notification(
    app: AppHandle,
    request: DesktopNotificationRequest,
) -> Result<DesktopNotificationResult, String> {
    notify::send_desktop_notification(&app, request)
}

#[tauri::command]
fn get_system_notification_status(app: AppHandle) -> SystemNotificationStatus {
    notify::get_system_notification_status(&app)
}

#[tauri::command]
fn open_windows_notification_settings() -> Result<(), String> {
    notify::open_windows_notification_settings()
}

#[tauri::command]
fn get_desktop_runtime_info() -> DesktopRuntimeInfo {
    updater::get_runtime_info()
}

#[tauri::command]
async fn download_and_verify_update(
    app: AppHandle,
    request: DownloadUpdateRequest,
) -> Result<VerifiedUpdatePackage, String> {
    updater::download_and_verify_update(&app, request).await
}

#[tauri::command]
fn install_verified_update(
    app: AppHandle,
    file_path: String,
    expected_sha256: String,
    installer_type: String,
) -> Result<(), String> {
    updater::launch_verified_installer(&file_path, &expected_sha256, &installer_type)?;
    ALLOW_EXIT.store(true, Ordering::SeqCst);
    let handle = app.clone();
    std::thread::spawn(move || {
        std::thread::sleep(std::time::Duration::from_millis(350));
        handle.exit(0);
    });
    Ok(())
}

#[tauri::command]
async fn proxy_http_request(request: ProxyHttpRequest) -> Result<ProxyHttpResponse, String> {
    http_proxy::execute_proxy_request(request).await
}

#[tauri::command]
fn hide_to_tray(app: AppHandle) {
    if let Some(window) = app.get_webview_window("main") {
        let _ = window.hide();
    }
}

#[tauri::command]
fn exit_app(app: AppHandle) {
    ALLOW_EXIT.store(true, Ordering::SeqCst);
    app.exit(0);
}

fn setup_tray(app: &tauri::App, initial_dnd: bool) -> tauri::Result<()> {
    let show_item = MenuItem::with_id(app, "show", "显示主窗口", true, None::<&str>)?;
    let dnd_item = CheckMenuItem::with_id(app, "dnd", "免打扰模式", true, initial_dnd, None::<&str>)?;
    let update_item = MenuItem::with_id(app, "check-update", "检查版本更新", true, None::<&str>)?;
    let server_item = MenuItem::with_id(app, "server", "切换企业服务器", true, None::<&str>)?;
    let separator = PredefinedMenuItem::separator(app)?;
    let quit_item = MenuItem::with_id(app, "quit", "退出 CloudFlow Pro", true, None::<&str>)?;

    if let Ok(mut guard) = dnd_menu_slot().lock() {
        *guard = Some(dnd_item.clone());
    }

    let menu = Menu::with_items(
        app,
        &[
            &show_item,
            &dnd_item,
            &update_item,
            &server_item,
            &separator,
            &quit_item,
        ],
    )?;

    let mut builder = TrayIconBuilder::with_id(badge::MAIN_TRAY_ID)
        .menu(&menu)
        .tooltip("CloudFlow Pro 企业协同工作台")
        .show_menu_on_left_click(false)
        .on_menu_event(|app, event| match event.id().as_ref() {
            "show" => show_and_focus_main_window(app),
            "dnd" => {
                let mut prefs = config::read_preferences();
                let currently_active = config::is_dnd_active(&prefs, config::now_epoch_ms());
                if currently_active {
                    prefs.dnd_mode = "OFF".to_string();
                    prefs.dnd_until_epoch_ms = None;
                } else {
                    prefs.dnd_mode = "MANUAL".to_string();
                    prefs.dnd_until_epoch_ms = None;
                }
                if let Ok(saved) = config::write_preferences(&prefs) {
                    sync_tray_dnd_checked(!currently_active);
                    let _ = app.emit("cloudflow://prefs-updated", saved);
                }
            }
            "check-update" => {
                show_and_focus_main_window(app);
                let _ = app.emit("cloudflow://check-update-manual", ());
            }
            "server" => {
                show_and_focus_main_window(app);
                let _ = app.emit("cloudflow://open-server-config", ());
            }
            "quit" => {
                ALLOW_EXIT.store(true, Ordering::SeqCst);
                app.exit(0);
            }
            _ => {}
        })
        .on_tray_icon_event(|tray, event| {
            if let TrayIconEvent::Click {
                button: MouseButton::Left,
                button_state: MouseButtonState::Up,
                ..
            } = event
            {
                show_and_focus_main_window(tray.app_handle());
            }
        });

    if let Some(icon) = app.default_window_icon().cloned() {
        builder = builder.icon(icon);
    }

    builder.build(app)?;
    Ok(())
}

fn schedule_debounced_window_state_save(window: tauri::Window) {
    let ticket = LAST_WINDOW_SAVE_TICK.fetch_add(1, Ordering::SeqCst) + 1;
    std::thread::spawn(move || {
        std::thread::sleep(std::time::Duration::from_millis(500));
        if LAST_WINDOW_SAVE_TICK.load(Ordering::SeqCst) == ticket {
            if let Some(webview_window) = window.app_handle().get_webview_window(window.label()) {
                config::capture_and_save_window_state(&webview_window);
            }
        }
    });
}

fn main() {
    let args: Vec<String> = std::env::args().collect();
    let launched_with_minimized_arg = args.iter().any(|arg| arg == "--minimized");

    tauri::Builder::default()
        .plugin(tauri_plugin_single_instance::init(|app, argv, _cwd| {
            show_and_focus_main_window(app);
            if let Some(url) = deeplink::extract_deep_link_from_args(&argv) {
                deeplink::dispatch_deep_link(app, &url);
            }
        }))
        .plugin(tauri_plugin_autostart::init(
            MacosLauncher::LaunchAgent,
            Some(vec!["--minimized"]),
        ))
        .plugin(tauri_plugin_global_shortcut::Builder::new().build())
        .plugin(tauri_plugin_deep_link::init())
        .plugin(tauri_plugin_notification::init())
        .setup(move |app| {
            let prefs = config::read_preferences();
            let initial_dnd = config::is_dnd_active(&prefs, config::now_epoch_ms());
            setup_tray(app, initial_dnd)?;

            // 注册自定义协议 cloudflow:// 与 Windows 通知 AUMID（纯用户态 HKCU，无需 UAC）
            #[cfg(target_os = "windows")]
            {
                let _ = app.deep_link().register("cloudflow");
                let _ = notify::ensure_windows_aumid_registered(app.handle());
            }

            // 监听运行期深链唤起
            let deep_link_handle = app.handle().clone();
            app.deep_link().on_open_url(move |event| {
                show_and_focus_main_window(&deep_link_handle);
                for url in event.urls() {
                    deeplink::dispatch_deep_link(&deep_link_handle, url.as_str());
                }
            });

            // 捕获冷启动参数中的 cloudflow:// 深链
            if let Some(cold_url) = deeplink::extract_deep_link_from_args(&args) {
                deeplink::dispatch_deep_link(app.handle(), &cold_url);
            }

            // 注册全局快捷键（失败静默记录，绝不阻塞主程序启动）
            if !prefs.global_shortcut.trim().is_empty() {
                if let Err(err) = shortcuts::apply_global_shortcut(app.handle(), &prefs.global_shortcut) {
                    eprintln!("[CloudFlow Desktop] {err}");
                }
            }

            // 恢复多屏安全窗口几何状态，并根据 --minimized 决定是否静默常驻托盘
            if let Some(main_window) = app.get_webview_window("main") {
                config::restore_window_state_safely(&main_window);
                let should_stay_hidden = launched_with_minimized_arg && prefs.start_minimized;
                if !should_stay_hidden {
                    let _ = main_window.show();
                    let _ = main_window.set_focus();
                }
            }

            Ok(())
        })
        .on_window_event(|window, event| match event {
            WindowEvent::CloseRequested { api, .. } => {
                if let Some(webview_window) = window.app_handle().get_webview_window(window.label()) {
                    config::capture_and_save_window_state(&webview_window);
                }
                if !ALLOW_EXIT.load(Ordering::SeqCst) {
                    api.prevent_close();
                    let _ = window.hide();
                }
            }
            WindowEvent::Moved(_) | WindowEvent::Resized(_) => {
                schedule_debounced_window_state_save(window.clone());
            }
            WindowEvent::Focused(true) => {
                // 聚焦窗口时自动清除任务栏闪烁提示
                let _ = window.request_user_attention(None);
            }
            _ => {}
        })
        .invoke_handler(tauri::generate_handler![
            load_desktop_config,
            save_desktop_config,
            get_desktop_preferences,
            save_desktop_preferences,
            set_dnd_mode,
            get_autostart_enabled,
            set_autostart_enabled,
            update_global_shortcut,
            consume_pending_deep_links,
            set_unread_badge,
            send_desktop_notification,
            get_system_notification_status,
            open_windows_notification_settings,
            get_desktop_runtime_info,
            download_and_verify_update,
            install_verified_update,
            proxy_http_request,
            hide_to_tray,
            exit_app
        ])
        .run(tauri::generate_context!())
        .expect("failed to run CloudFlow Pro desktop app");
}
