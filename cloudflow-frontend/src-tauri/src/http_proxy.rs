use crate::config;
use base64::engine::general_purpose::STANDARD as BASE64;
use base64::Engine;
use reqwest::header::{HeaderMap, HeaderName, HeaderValue};
use reqwest::Method;
use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::time::Duration;
use url::Url;

const DEFAULT_TIMEOUT_MS: u64 = 30_000;
const MAX_TIMEOUT_MS: u64 = 300_000;
const MAX_REQUEST_BODY_BYTES: usize = 210 * 1024 * 1024;
const MAX_RESPONSE_BODY_BYTES: usize = 128 * 1024 * 1024;

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ProxyHttpRequest {
    pub method: String,
    pub url: String,
    pub headers: Option<HashMap<String, String>>,
    pub body_base64: Option<String>,
    pub timeout_ms: Option<u64>,
    /// 仅在切换私有服务器连通性探测（GET /auth/bootstrap）时允许访问未保存的目标地址
    pub allow_bootstrap_probe: Option<bool>,
}

#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct ProxyHttpResponse {
    pub status: u16,
    pub status_text: String,
    pub headers: HashMap<String, String>,
    pub body_base64: String,
}

fn same_origin(left: &Url, right: &Url) -> bool {
    left.scheme().eq_ignore_ascii_case(right.scheme())
        && left.host_str().map(|s| s.to_ascii_lowercase())
            == right.host_str().map(|s| s.to_ascii_lowercase())
        && left.port_or_known_default() == right.port_or_known_default()
}

pub fn validate_proxy_target(
    raw_url: &str,
    configured_api_base: &str,
    method: &str,
    allow_bootstrap_probe: bool,
) -> Result<Url, String> {
    let target = Url::parse(raw_url.trim())
        .map_err(|err| format!("请求地址无效: {err}"))?;
    if !matches!(target.scheme(), "http" | "https") {
        return Err("安全拦截：桌面代理仅允许 http:// 或 https:// 协议".to_string());
    }

    if allow_bootstrap_probe
        && method.eq_ignore_ascii_case("GET")
        && target.path().ends_with("/auth/bootstrap")
    {
        return Ok(target);
    }

    let configured = Url::parse(configured_api_base.trim())
        .map_err(|err| format!("当前已配置的私有服务器地址无效: {err}"))?;
    if !same_origin(&target, &configured) {
        return Err(format!(
            "安全拦截：拒绝代理非当前私有服务器域名的请求（目标: {}, 当前配置: {}）",
            target.origin().ascii_serialization(),
            configured.origin().ascii_serialization()
        ));
    }
    Ok(target)
}

pub async fn execute_proxy_request(req: ProxyHttpRequest) -> Result<ProxyHttpResponse, String> {
    let configured_api = config::read_desktop_config()
        .map(|cfg| cfg.api_base_url)
        .unwrap_or_else(|_| config::DEFAULT_API_BASE_URL.to_string());

    let method_upper = req.method.trim().to_ascii_uppercase();
    let method = Method::from_bytes(method_upper.as_bytes())
        .map_err(|_| format!("不支持的 HTTP 方法: {}", req.method))?;

    let target_url = validate_proxy_target(
        &req.url,
        &configured_api,
        &method_upper,
        req.allow_bootstrap_probe.unwrap_or(false),
    )?;

    let timeout_ms = req
        .timeout_ms
        .unwrap_or(DEFAULT_TIMEOUT_MS)
        .clamp(1_000, MAX_TIMEOUT_MS);

    let client = reqwest::Client::builder()
        .connect_timeout(Duration::from_secs(10))
        .timeout(Duration::from_millis(timeout_ms))
        .build()
        .map_err(|err| format!("初始化桌面 HTTP 传输层失败: {err}"))?;

    let mut header_map = HeaderMap::new();
    if let Some(raw_headers) = req.headers {
        for (key, value) in raw_headers {
            let lower = key.trim().to_ascii_lowercase();
            // 剥离浏览器受限来源头，避免私有化网关未放行 http://tauri.localhost 触发 CORS 403
            if matches!(
                lower.as_str(),
                "origin" | "referer" | "host" | "content-length" | "connection"
            ) {
                continue;
            }
            if let (Ok(name), Ok(val)) = (
                HeaderName::from_bytes(key.trim().as_bytes()),
                HeaderValue::from_str(value.trim()),
            ) {
                header_map.insert(name, val);
            }
        }
    }

    let mut builder = client.request(method, target_url).headers(header_map);

    if let Some(b64) = req.body_base64 {
        if !b64.is_empty() {
            let bytes = BASE64
                .decode(b64.as_bytes())
                .map_err(|err| format!("请求体 Base64 解码失败: {err}"))?;
            if bytes.len() > MAX_REQUEST_BODY_BYTES {
                return Err("请求体超过 210 MiB 上限".to_string());
            }
            builder = builder.body(bytes);
        }
    }

    let response = builder
        .send()
        .await
        .map_err(|err| format!("无法连接目标服务器: {err}"))?;

    let status = response.status();
    let status_code = status.as_u16();
    let status_text = status.canonical_reason().unwrap_or("").to_string();

    let mut resp_headers = HashMap::new();
    for (name, value) in response.headers().iter() {
        if let Ok(val_str) = value.to_str() {
            resp_headers.insert(name.as_str().to_ascii_lowercase(), val_str.to_string());
        }
    }

    if let Some(len) = response.content_length() {
        if (len as usize) > MAX_RESPONSE_BODY_BYTES {
            return Err("响应体超过 128 MiB 代理上限".to_string());
        }
    }

    let resp_bytes = response
        .bytes()
        .await
        .map_err(|err| format!("读取服务器响应数据失败: {err}"))?;
    if resp_bytes.len() > MAX_RESPONSE_BODY_BYTES {
        return Err("响应体超过 128 MiB 代理上限".to_string());
    }

    Ok(ProxyHttpResponse {
        status: status_code,
        status_text,
        headers: resp_headers,
        body_base64: BASE64.encode(&resp_bytes),
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_proxy_same_origin_guard() {
        assert!(validate_proxy_target(
            "http://192.168.1.173:19000/auth/bootstrap",
            "http://192.168.1.173:19000",
            "GET",
            false
        )
        .is_ok());

        // 禁止代理任意第三方 URL（防 SSRF）
        assert!(validate_proxy_target(
            "http://169.254.169.254/latest/meta-data",
            "http://192.168.1.173:19000",
            "GET",
            false
        )
        .is_err());

        // 允许切服弹窗做 GET /auth/bootstrap 探测
        assert!(validate_proxy_target(
            "http://10.0.0.8:9000/auth/bootstrap",
            "http://192.168.1.173:19000",
            "GET",
            true
        )
        .is_ok());

        // 即使 allow_bootstrap_probe=true 也禁止非 /auth/bootstrap 或非 GET
        assert!(validate_proxy_target(
            "http://10.0.0.8:9000/auth/login",
            "http://192.168.1.173:19000",
            "POST",
            true
        )
        .is_err());
    }
}
