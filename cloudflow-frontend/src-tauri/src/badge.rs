use tauri::image::Image;
use tauri::{AppHandle, Manager, UserAttentionType};

const BADGE_SIZE: usize = 32;
pub const MAIN_TRAY_ID: &str = "main-tray";

/// 5x7 像素位图字形，覆盖数字 0-9 与加号 '+'
fn glyph_5x7(ch: char) -> [u8; 7] {
    match ch {
        '0' => [
            0b01110,
            0b10001,
            0b10011,
            0b10101,
            0b11001,
            0b10001,
            0b01110,
        ],
        '1' => [
            0b00100,
            0b01100,
            0b00100,
            0b00100,
            0b00100,
            0b00100,
            0b01110,
        ],
        '2' => [
            0b01110,
            0b10001,
            0b00001,
            0b00110,
            0b01000,
            0b10000,
            0b11111,
        ],
        '3' => [
            0b11110,
            0b00001,
            0b00001,
            0b01110,
            0b00001,
            0b00001,
            0b11110,
        ],
        '4' => [
            0b00010,
            0b00110,
            0b01010,
            0b10010,
            0b11111,
            0b00010,
            0b00010,
        ],
        '5' => [
            0b11111,
            0b10000,
            0b11110,
            0b00001,
            0b00001,
            0b10001,
            0b01110,
        ],
        '6' => [
            0b00110,
            0b01000,
            0b10000,
            0b11110,
            0b10001,
            0b10001,
            0b01110,
        ],
        '7' => [
            0b11111,
            0b00001,
            0b00010,
            0b00100,
            0b01000,
            0b01000,
            0b01000,
        ],
        '8' => [
            0b01110,
            0b10001,
            0b10001,
            0b01110,
            0b10001,
            0b10001,
            0b01110,
        ],
        '9' => [
            0b01110,
            0b10001,
            0b10001,
            0b01111,
            0b00001,
            0b00010,
            0b01100,
        ],
        '+' => [
            0b00000,
            0b00100,
            0b00100,
            0b11111,
            0b00100,
            0b00100,
            0b00000,
        ],
        _ => [0; 7],
    }
}

fn draw_char(buf: &mut [u8], ch: char, start_x: usize, start_y: usize, scale: usize) {
    let rows = glyph_5x7(ch);
    for (row_idx, bits) in rows.iter().enumerate() {
        for col_idx in 0..5 {
            if (bits & (1 << (4 - col_idx))) != 0 {
                for dy in 0..scale {
                    for dx in 0..scale {
                        let px = start_x + col_idx * scale + dx;
                        let py = start_y + row_idx * scale + dy;
                        if px < BADGE_SIZE && py < BADGE_SIZE {
                            let idx = (py * BADGE_SIZE + px) * 4;
                            buf[idx] = 255;
                            buf[idx + 1] = 255;
                            buf[idx + 2] = 255;
                            buf[idx + 3] = 255;
                        }
                    }
                }
            }
        }
    }
}

/// 生成 32x32 抗锯齿红色未读数字叠加角标（1..99 或 99+）
pub fn render_badge_rgba(count: u32) -> Vec<u8> {
    let mut rgba = vec![0u8; BADGE_SIZE * BADGE_SIZE * 4];
    let center = (BADGE_SIZE as f32) / 2.0 - 0.5;
    let outer_r = 15.0_f32;
    let inner_r = 13.4_f32;

    for y in 0..BADGE_SIZE {
        for x in 0..BADGE_SIZE {
            let dx = x as f32 - center;
            let dy = y as f32 - center;
            let dist = (dx * dx + dy * dy).sqrt();
            let idx = (y * BADGE_SIZE + x) * 4;

            if dist <= inner_r {
                // 企业级警示红 #DC2626
                rgba[idx] = 220;
                rgba[idx + 1] = 38;
                rgba[idx + 2] = 38;
                rgba[idx + 3] = 255;
            } else if dist <= outer_r {
                // 白色外描边（抗锯齿），兼容浅色/深色 Windows 任务栏
                let alpha = ((outer_r - dist) / (outer_r - inner_r)).clamp(0.0, 1.0);
                let edge_alpha = if dist <= outer_r - 0.8 { 1.0 } else { alpha };
                rgba[idx] = 255;
                rgba[idx + 1] = 255;
                rgba[idx + 2] = 255;
                rgba[idx + 3] = (edge_alpha * 255.0).round() as u8;
            }
        }
    }

    let label = if count > 99 {
        "99+".to_string()
    } else {
        count.to_string()
    };
    let chars: Vec<char> = label.chars().collect();

    match chars.len() {
        1 => {
            // 单位数字放大 2x 居中（宽 10，高 14）
            draw_char(&mut rgba, chars[0], 11, 9, 2);
        }
        2 => {
            // 两位数字放大 2x（10 + 2 + 10 = 22，高 14）
            draw_char(&mut rgba, chars[0], 5, 9, 2);
            draw_char(&mut rgba, chars[1], 17, 9, 2);
        }
        _ => {
            // 99+ 使用 1x 紧凑居中（宽 17，高度加粗到 2x 行高便于辨认）
            // 3 字符：5 + 1 + 5 + 1 + 5 = 17，从 x=7, y=12 开始绘制
            draw_char(&mut rgba, chars[0], 7, 12, 1);
            draw_char(&mut rgba, chars[1], 13, 12, 1);
            draw_char(&mut rgba, chars[2], 19, 12, 1);
            // 向下加粗 1px 提高高 DPI 可读性
            draw_char(&mut rgba, chars[0], 7, 13, 1);
            draw_char(&mut rgba, chars[1], 13, 13, 1);
            draw_char(&mut rgba, chars[2], 19, 13, 1);
        }
    }

    rgba
}

pub fn apply_unread_badge(app: &AppHandle, count: u32) -> Result<(), String> {
    if let Some(window) = app.get_webview_window("main") {
        if count == 0 {
            window
                .set_overlay_icon(None)
                .map_err(|err| format!("Failed to clear taskbar badge: {err}"))?;
        } else {
            let rgba = render_badge_rgba(count);
            let image = Image::new_owned(rgba, BADGE_SIZE as u32, BADGE_SIZE as u32);
            window
                .set_overlay_icon(Some(image))
                .map_err(|err| format!("Failed to set taskbar badge: {err}"))?;
        }
    }

    if let Some(tray) = app.tray_by_id(MAIN_TRAY_ID) {
        let tooltip = if count > 0 {
            format!("CloudFlow Pro（{} 项待办/未读）", count)
        } else {
            "CloudFlow Pro 企业协同工作台".to_string()
        };
        let _ = tray.set_tooltip(Some(tooltip));
    }

    Ok(())
}

pub fn flash_taskbar_if_unfocused(app: &AppHandle, urgent: bool) {
    if let Some(window) = app.get_webview_window("main") {
        let focused = window.is_focused().unwrap_or(false);
        let visible = window.is_visible().unwrap_or(false);
        if focused && visible {
            return;
        }
        let attention = if urgent {
            UserAttentionType::Critical
        } else {
            UserAttentionType::Informational
        };
        let _ = window.request_user_attention(Some(attention));
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_badge_rgba_dimensions_and_pixels() {
        let buf1 = render_badge_rgba(3);
        assert_eq!(buf1.len(), BADGE_SIZE * BADGE_SIZE * 4);
        assert!(buf1.iter().any(|&v| v == 220));

        let buf99 = render_badge_rgba(128);
        assert_eq!(buf99.len(), BADGE_SIZE * BADGE_SIZE * 4);
        assert!(buf99.iter().any(|&v| v == 255));
    }
}
