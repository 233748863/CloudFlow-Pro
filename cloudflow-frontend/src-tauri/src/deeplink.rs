use std::sync::{Mutex, OnceLock};
use tauri::{AppHandle, Emitter};

const MAX_DEEP_LINK_LEN: usize = 2048;

static PENDING_LINKS: OnceLock<Mutex<Vec<String>>> = OnceLock::new();

fn queue() -> &'static Mutex<Vec<String>> {
    PENDING_LINKS.get_or_init(|| Mutex::new(Vec::new()))
}

pub fn sanitize_deep_link_url(raw: &str) -> Option<String> {
    if raw.chars().any(|ch| ch.is_control()) {
        return None;
    }
    let trimmed = raw.trim_matches(|ch| ch == ' ' || ch == '"');
    if trimmed.is_empty() || trimmed.len() > MAX_DEEP_LINK_LEN {
        return None;
    }
    if !trimmed.to_ascii_lowercase().starts_with("cloudflow://") {
        return None;
    }
    Some(trimmed.to_string())
}

pub fn extract_deep_link_from_args<I, S>(args: I) -> Option<String>
where
    I: IntoIterator<Item = S>,
    S: AsRef<str>,
{
    for arg in args {
        if let Some(valid) = sanitize_deep_link_url(arg.as_ref()) {
            return Some(valid);
        }
    }
    None
}

pub fn dispatch_deep_link(app: &AppHandle, raw_url: &str) {
    let Some(valid_url) = sanitize_deep_link_url(raw_url) else {
        return;
    };
    if let Ok(mut pending) = queue().lock() {
        if pending.len() >= 10 {
            pending.remove(0);
        }
        pending.push(valid_url.clone());
    }
    let _ = app.emit("cloudflow://deep-link", valid_url);
}

pub fn take_pending_deep_links() -> Vec<String> {
    if let Ok(mut pending) = queue().lock() {
        let items = pending.clone();
        pending.clear();
        return items;
    }
    Vec::new()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_sanitize_deep_link_rejects_non_cloudflow() {
        assert!(sanitize_deep_link_url("https://evil.com").is_none());
        assert!(sanitize_deep_link_url("javascript:alert(1)").is_none());
        assert!(sanitize_deep_link_url("cloudflow://open?path=/dashboard\r\n").is_none());
        assert_eq!(
            sanitize_deep_link_url("cloudflow://open?path=/workflow/task/12").as_deref(),
            Some("cloudflow://open?path=/workflow/task/12")
        );
    }
}
