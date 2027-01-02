use crate::config;
use futures_util::StreamExt;
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use std::fs::{self, File};
use std::io::{Read, Write};
use std::path::{Path, PathBuf};
use std::process::Command;
use tauri::{AppHandle, Emitter};

/// 客户端编译期整数版本号（2.0.0 => 200）
pub const APP_VERSION_CODE: i32 = 200;
/// 可选内嵌 Minisign 公钥（构建发布时通过环境变量 CLOUDFLOW_UPDATER_PUBKEY 注入）
const EMBEDDED_UPDATER_PUBKEY: Option<&str> = option_env!("CLOUDFLOW_UPDATER_PUBKEY");
const MAX_INSTALLER_BYTES: u64 = 200 * 1024 * 1024; // 200 MiB

#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct DesktopRuntimeInfo {
    pub version: String,
    pub version_code: i32,
    pub os_type: String,
    pub arch: String,
    pub updater_public_key_configured: bool,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct DownloadUpdateRequest {
    pub download_url: String,
    pub expected_sha256: String,
    pub installer_type: String,
    pub version_name: String,
    pub updater_signature: Option<String>,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct UpdateDownloadProgress {
    pub downloaded_bytes: u64,
    pub total_bytes: u64,
    pub percent: u8,
    pub phase: String,
}

#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct VerifiedUpdatePackage {
    pub file_path: String,
    pub sha256: String,
    pub file_size_bytes: u64,
    pub installer_type: String,
    pub signature_verified: bool,
}

pub fn get_runtime_info() -> DesktopRuntimeInfo {
    DesktopRuntimeInfo {
        version: env!("CARGO_PKG_VERSION").to_string(),
        version_code: APP_VERSION_CODE,
        os_type: "WINDOWS".to_string(),
        arch: "x64".to_string(),
        updater_public_key_configured: EMBEDDED_UPDATER_PUBKEY
            .map(|k| !k.trim().is_empty())
            .unwrap_or(false),
    }
}

fn updates_dir() -> Result<PathBuf, String> {
    let base = std::env::var_os("LOCALAPPDATA")
        .map(PathBuf::from)
        .or_else(|| config::config_dir().ok())
        .ok_or_else(|| "无法定位本地更新缓存目录".to_string())?;
    let dir = base.join("CloudFlow Pro").join("updates");
    fs::create_dir_all(&dir).map_err(|err| format!("创建更新目录失败: {err}"))?;
    Ok(dir)
}

pub fn normalize_sha256(raw: &str) -> Result<String, String> {
    let clean = raw.trim().to_ascii_lowercase();
    if clean.len() != 64 || !clean.chars().all(|c| c.is_ascii_hexdigit()) {
        return Err("服务端未提供合法的 64 位 SHA-256 校验摘要，拒绝下载".to_string());
    }
    Ok(clean)
}

pub fn sanitize_version_for_filename(version: &str) -> String {
    let cleaned: String = version
        .chars()
        .filter(|c| c.is_ascii_alphanumeric() || *c == '.' || *c == '-' || *c == '_')
        .take(32)
        .collect();
    if cleaned.is_empty() {
        "latest".to_string()
    } else {
        cleaned
    }
}

pub fn compute_file_sha256(path: &Path) -> Result<String, String> {
    let mut file = File::open(path).map_err(|err| format!("打开安装包失败: {err}"))?;
    let mut hasher = Sha256::new();
    let mut buf = [0u8; 64 * 1024];
    loop {
        let n = file
            .read(&mut buf)
            .map_err(|err| format!("读取安装包失败: {err}"))?;
        if n == 0 {
            break;
        }
        hasher.update(&buf[..n]);
    }
    Ok(hex::encode(hasher.finalize()))
}

fn verify_minisign_if_configured(
    file_path: &Path,
    signature_opt: Option<&str>,
) -> Result<bool, String> {
    let pubkey_str = EMBEDDED_UPDATER_PUBKEY
        .map(str::trim)
        .filter(|s| !s.is_empty());
    let sig_str = signature_opt.map(str::trim).filter(|s| !s.is_empty());

    match (pubkey_str, sig_str) {
        (Some(pk_b64), Some(sig_text)) => {
            let public_key = minisign_verify::PublicKey::from_base64(pk_b64)
                .map_err(|err| format!("内置 Minisign 公钥无效: {err}"))?;
            let signature = minisign_verify::Signature::decode(sig_text)
                .map_err(|err| format!("安装包 Minisign 签名格式非法: {err}"))?;
            let mut verifier = public_key
                .verify_stream(&signature)
                .map_err(|err| format!("初始化签名校验器失败: {err}"))?;
            let mut file = File::open(file_path)
                .map_err(|err| format!("读取待验签安装包失败: {err}"))?;
            let mut buf = [0u8; 64 * 1024];
            loop {
                let n = file
                    .read(&mut buf)
                    .map_err(|err| format!("读取安装包流失败: {err}"))?;
                if n == 0 {
                    break;
                }
                verifier.update(&buf[..n]);
            }
            verifier
                .finalize()
                .map_err(|err| format!("Minisign 数字签名校验失败，安装包可能已被篡改: {err}"))?;
            Ok(true)
        }
        (Some(_), None) => Err("客户端已启用强制 Minisign 验签，但服务端未提供签名".to_string()),
        (None, _) => Ok(false),
    }
}

pub fn validate_installer_magic(path: &Path, installer_type: &str) -> Result<(), String> {
    let mut file = File::open(path).map_err(|err| format!("读取安装包文件头失败: {err}"))?;
    let mut header = [0u8; 8];
    let read = file
        .read(&mut header)
        .map_err(|err| format!("读取安装包魔数失败: {err}"))?;
    if read < 4 {
        return Err("下载文件过小，不是合法的 Windows 安装包".to_string());
    }
    match installer_type {
        "MSI" => {
            // OLE2 Compound Binary File: D0 CF 11 E0 A1 B1 1A E1
            if header[0..4] != [0xD0, 0xCF, 0x11, 0xE0] {
                return Err("下载内容不是合法的 MSI 安装包（文件头校验失败）".to_string());
            }
        }
        "NSIS" => {
            // PE executable: 4D 5A ('MZ')
            if header[0..2] != [0x4D, 0x5A] {
                return Err("下载内容不是合法的 Windows EXE 安装包（文件头校验失败）".to_string());
            }
        }
        other => return Err(format!("不支持的安装包类型: {other}")),
    }
    Ok(())
}

pub async fn download_and_verify_update(
    app: &AppHandle,
    req: DownloadUpdateRequest,
) -> Result<VerifiedUpdatePackage, String> {
    let download_url = req.download_url.trim();
    if !config::is_allowed_http_url(download_url) {
        return Err("更新下载地址仅允许 http:// 或 https:// 协议".to_string());
    }
    let expected_sha256 = normalize_sha256(&req.expected_sha256)?;
    let installer_type = req.installer_type.trim().to_ascii_uppercase();
    let ext = match installer_type.as_str() {
        "MSI" => "msi",
        "NSIS" => "exe",
        _ => return Err("仅支持 MSI 或 NSIS 类型的 Windows 安装包".to_string()),
    };

    let dir = updates_dir()?;
    let safe_ver = sanitize_version_for_filename(&req.version_name);
    let target_path = dir.join(format!("CloudFlowPro-{safe_ver}-{}.{ext}", &expected_sha256[..8]));
    let temp_path = dir.join(format!("CloudFlowPro-{safe_ver}-{}.{ext}.part", &expected_sha256[..8]));

    // 若本地已缓存同 SHA-256 的完整包且通过全部校验，直接复用
    if target_path.exists() {
        if let Ok(existing_sha) = compute_file_sha256(&target_path) {
            if existing_sha == expected_sha256
                && validate_installer_magic(&target_path, &installer_type).is_ok()
            {
                let sig_ok =
                    verify_minisign_if_configured(&target_path, req.updater_signature.as_deref())?;
                let meta_len = fs::metadata(&target_path).map(|m| m.len()).unwrap_or(0);
                let _ = app.emit(
                    "cloudflow://update-download-progress",
                    UpdateDownloadProgress {
                        downloaded_bytes: meta_len,
                        total_bytes: meta_len,
                        percent: 100,
                        phase: "verified".to_string(),
                    },
                );
                return Ok(VerifiedUpdatePackage {
                    file_path: target_path.to_string_lossy().to_string(),
                    sha256: existing_sha,
                    file_size_bytes: meta_len,
                    installer_type,
                    signature_verified: sig_ok,
                });
            }
        }
        let _ = fs::remove_file(&target_path);
    }

    let client = reqwest::Client::builder()
        .connect_timeout(std::time::Duration::from_secs(15))
        .build()
        .map_err(|err| format!("初始化 HTTP 下载器失败: {err}"))?;

    let response = client
        .get(download_url)
        .send()
        .await
        .map_err(|err| format!("连接更新服务器失败: {err}"))?;

    if !response.status().is_success() {
        return Err(format!(
            "下载安装包失败，服务器返回 HTTP {}",
            response.status().as_u16()
        ));
    }

    let total_bytes = response.content_length().unwrap_or(0);
    if total_bytes > MAX_INSTALLER_BYTES {
        return Err("安装包大小超过 200 MiB 安全上限，已中止下载".to_string());
    }

    let mut file = File::create(&temp_path).map_err(|err| format!("创建临时更新文件失败: {err}"))?;
    let mut hasher = Sha256::new();
    let mut downloaded: u64 = 0;
    let mut last_percent: u8 = 255;

    let mut stream = response.bytes_stream();
    while let Some(chunk_res) = stream.next().await {
        let chunk = match chunk_res {
            Ok(bytes) => bytes,
            Err(err) => {
                let _ = fs::remove_file(&temp_path);
                return Err(format!("下载流中断: {err}"));
            }
        };
        downloaded = downloaded.saturating_add(chunk.len() as u64);
        if downloaded > MAX_INSTALLER_BYTES {
            let _ = fs::remove_file(&temp_path);
            return Err("下载数据超过 200 MiB 安全上限，已删除临时文件".to_string());
        }
        if let Err(err) = file.write_all(&chunk) {
            let _ = fs::remove_file(&temp_path);
            return Err(format!("写入临时安装包失败: {err}"));
        }
        hasher.update(&chunk);

        let percent = if total_bytes > 0 {
            ((downloaded.saturating_mul(100)) / total_bytes).min(99) as u8
        } else {
            0
        };
        if percent != last_percent {
            last_percent = percent;
            let _ = app.emit(
                "cloudflow://update-download-progress",
                UpdateDownloadProgress {
                    downloaded_bytes: downloaded,
                    total_bytes,
                    percent,
                    phase: "downloading".to_string(),
                },
            );
        }
    }

    if let Err(err) = file.flush() {
        let _ = fs::remove_file(&temp_path);
        return Err(format!("刷新安装包磁盘缓存失败: {err}"));
    }
    drop(file);

    let _ = app.emit(
        "cloudflow://update-download-progress",
        UpdateDownloadProgress {
            downloaded_bytes: downloaded,
            total_bytes: total_bytes.max(downloaded),
            percent: 99,
            phase: "verifying".to_string(),
        },
    );

    let actual_sha256 = hex::encode(hasher.finalize());
    if actual_sha256 != expected_sha256 {
        let _ = fs::remove_file(&temp_path);
        return Err(format!(
            "安装包 SHA-256 校验不匹配（预期 {}...，实际 {}...），已自动删除损坏文件",
            &expected_sha256[..12],
            &actual_sha256[..12]
        ));
    }

    if let Err(err) = validate_installer_magic(&temp_path, &installer_type) {
        let _ = fs::remove_file(&temp_path);
        return Err(err);
    }

    let sig_verified = match verify_minisign_if_configured(&temp_path, req.updater_signature.as_deref()) {
        Ok(flag) => flag,
        Err(err) => {
            let _ = fs::remove_file(&temp_path);
            return Err(err);
        }
    };

    fs::rename(&temp_path, &target_path).map_err(|err| {
        let _ = fs::remove_file(&temp_path);
        format!("重命名已校验安装包失败: {err}")
    })?;

    let _ = app.emit(
        "cloudflow://update-download-progress",
        UpdateDownloadProgress {
            downloaded_bytes: downloaded,
            total_bytes: downloaded,
            percent: 100,
            phase: "verified".to_string(),
        },
    );

    Ok(VerifiedUpdatePackage {
        file_path: target_path.to_string_lossy().to_string(),
        sha256: actual_sha256,
        file_size_bytes: downloaded,
        installer_type,
        signature_verified: sig_verified,
    })
}

pub fn launch_verified_installer(
    file_path: &str,
    expected_sha256: &str,
    installer_type: &str,
) -> Result<(), String> {
    let expected = normalize_sha256(expected_sha256)?;
    let updates_root = updates_dir()?
        .canonicalize()
        .map_err(|err| format!("规范化更新目录失败: {err}"))?;
    let target = PathBuf::from(file_path)
        .canonicalize()
        .map_err(|err| format!("安装包文件不存在或不可访问: {err}"))?;

    if !target.starts_with(&updates_root) {
        return Err("安全拦截：禁止执行非本客户端更新目录内的可执行文件".to_string());
    }

    // 执行前二次复核 SHA-256 与魔数（防止 TOCTOU 替换）
    let current_sha = compute_file_sha256(&target)?;
    if current_sha != expected {
        let _ = fs::remove_file(&target);
        return Err("安装前二次校验失败，文件已被改动并已自动删除".to_string());
    }
    let normalized_type = installer_type.trim().to_ascii_uppercase();
    validate_installer_magic(&target, &normalized_type)?;

    match normalized_type.as_str() {
        "MSI" => {
            Command::new("msiexec")
                .arg("/i")
                .arg(&target)
                .arg("/passive")
                .spawn()
                .map_err(|err| format!("启动 Windows MSI 安装程序失败: {err}"))?;
        }
        "NSIS" => {
            Command::new(&target)
                .spawn()
                .map_err(|err| format!("启动 Windows 安装程序失败: {err}"))?;
        }
        other => return Err(format!("不支持的安装包类型: {other}")),
    }

    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_normalize_sha256_validation() {
        assert!(normalize_sha256("abc").is_err());
        let valid = "A".repeat(64);
        assert_eq!(normalize_sha256(&valid).unwrap(), "a".repeat(64));
    }

    #[test]
    fn test_magic_validation_rejects_fake_msi() {
        let tmp = std::env::temp_dir().join("cf_test_fake_msi.msi");
        fs::write(&tmp, b"NOT_AN_MSI_FILE").unwrap();
        assert!(validate_installer_magic(&tmp, "MSI").is_err());
        let _ = fs::remove_file(&tmp);

        let tmp_ok = std::env::temp_dir().join("cf_test_valid_msi.msi");
        fs::write(&tmp_ok, [0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1]).unwrap();
        assert!(validate_installer_magic(&tmp_ok, "MSI").is_ok());
        let _ = fs::remove_file(&tmp_ok);
    }
}
