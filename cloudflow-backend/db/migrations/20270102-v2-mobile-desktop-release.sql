-- ============================================================================
-- 2027-01-02 V2 移动端与 Windows 桌面客户端私有化发布表及菜单幂等迁移脚本
-- ============================================================================

USE cloud_flow_db;

-- 1. 独立移动App设备推送令牌登记表 (V2-MOB-06)
CREATE TABLE IF NOT EXISTS sys_mobile_device (
  device_record_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '记录主键ID',
  tenant_id BIGINT NOT NULL COMMENT '租户ID',
  user_id BIGINT NOT NULL COMMENT '所属用户ID',
  device_id VARCHAR(128) NOT NULL COMMENT '客户端设备唯一标识',
  platform VARCHAR(16) NOT NULL COMMENT '平台(ANDROID/IOS)',
  device_model VARCHAR(128) DEFAULT '' COMMENT '设备型号',
  app_version VARCHAR(32) DEFAULT '' COMMENT '客户端版本号',
  push_provider VARCHAR(32) DEFAULT 'NONE' COMMENT '推送通道(APNS/FCM/VENDOR/NONE)',
  push_token_cipher VARCHAR(512) DEFAULT '' COMMENT '推送令牌密文(AES-GCM)',
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态(ACTIVE/INACTIVE)',
  last_active_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最近活跃时间',
  deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (device_record_id),
  UNIQUE KEY uk_mobile_device_tenant_user (tenant_id, user_id, device_id, deleted),
  KEY idx_mobile_device_user (tenant_id, user_id, status, deleted)
) ENGINE=InnoDB AUTO_INCREMENT=100 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='独立移动App设备与推送令牌表';

-- 2. 私有化移动App版本发布表 (V2-MOB-06)
CREATE TABLE IF NOT EXISTS sys_mobile_app_release (
  release_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '发布记录ID',
  tenant_id BIGINT NOT NULL DEFAULT 0 COMMENT '租户ID(0为平台全局发布)',
  platform VARCHAR(16) NOT NULL COMMENT '平台(ANDROID/IOS)',
  version_code INT NOT NULL COMMENT '递增整数版本号',
  version_name VARCHAR(32) NOT NULL COMMENT '展示版本号(如2.0.0)',
  force_update_flag TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否强制升级(1=强制,0=提示)',
  download_file_id BIGINT DEFAULT NULL COMMENT '关联sys_file安装包文件ID',
  download_url VARCHAR(500) DEFAULT '' COMMENT '外部或商店下载地址',
  release_notes VARCHAR(1000) DEFAULT '' COMMENT '版本更新日志',
  status VARCHAR(16) NOT NULL DEFAULT 'PUBLISHED' COMMENT '状态(PUBLISHED/DISABLED)',
  deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (release_id),
  KEY idx_mobile_release_platform (tenant_id, platform, status, version_code, deleted)
) ENGINE=InnoDB AUTO_INCREMENT=100 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='私有化移动App版本发布记录';

-- 3. 私有化Windows桌面客户端版本发布表 (V2-DESK-03 / V2-DESK-04)
CREATE TABLE IF NOT EXISTS sys_desktop_release (
  release_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '发布记录ID',
  tenant_id BIGINT NOT NULL DEFAULT 0 COMMENT '租户ID(0为平台全局版本，租户专属优先)',
  os_type VARCHAR(16) NOT NULL DEFAULT 'WINDOWS' COMMENT '操作系统(本期固定WINDOWS)',
  arch VARCHAR(16) NOT NULL DEFAULT 'x64' COMMENT 'CPU架构(x64)',
  installer_type VARCHAR(16) NOT NULL DEFAULT 'MSI' COMMENT '安装包形态(MSI/NSIS)',
  version_code INT NOT NULL COMMENT '严格递增整数版本号(如200)',
  version_name VARCHAR(32) NOT NULL COMMENT '语义化展示版本号(如2.0.0)',
  force_update_flag TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否强制更新(1=强制,0=提示)',
  min_supported_version_code INT NOT NULL DEFAULT 1 COMMENT '最低允许继续运行的客户端整数版本号',
  download_file_id BIGINT DEFAULT NULL COMMENT '关联sys_file托管安装包文件ID',
  download_url VARCHAR(500) DEFAULT '' COMMENT '可选内网静态镜像下载地址',
  file_size_bytes BIGINT NOT NULL DEFAULT 0 COMMENT '安装包精确字节大小',
  package_sha256 VARCHAR(64) NOT NULL DEFAULT '' COMMENT '安装包SHA-256十六进制校验摘要',
  updater_signature TEXT DEFAULT NULL COMMENT '可选Minisign数字签名文本',
  release_notes VARCHAR(2000) DEFAULT '' COMMENT '版本更新说明',
  status VARCHAR(16) NOT NULL DEFAULT 'PUBLISHED' COMMENT '状态(DRAFT/PUBLISHED/DISABLED)',
  deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (release_id),
  KEY idx_desktop_release_lookup (tenant_id, os_type, arch, status, version_code, deleted)
) ENGINE=InnoDB AUTO_INCREMENT=100 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='私有化Windows桌面客户端版本发布记录';

-- 4. 补齐移动端与客户端发布治理菜单（2420 / 2421 / 2422）
INSERT IGNORE INTO sys_menu
  (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
VALUES
  (2420, '移动定位打卡', 7, 10, '/hr/mobile-checkin', 'pages/hr/HrMobileCheckinPage', NULL, 1, 0, 'C', '0', '0', 'hr:ess:view', 'MapPin', 'seed', NOW(), '', NULL, 'V2-MOB-02 移动定位打卡专用入口'),
  (2421, '客户端发布治理', 6, 34, '/system/client-releases', 'system/release/ClientReleaseManagePage', NULL, 0, 0, 'C', '0', '0', 'system:desktop-release:list', 'CloudDownload', 'admin', NOW(), '', NULL, 'V2-DESK-04 Windows桌面端与移动App私有化版本发布治理'),
  (2422, '客户端版本发布与撤回', 2421, 1, '', NULL, NULL, 0, 0, 'F', '1', '0', 'system:desktop-release:manage', '#', 'admin', NOW(), '', NULL, 'V2-DESK-04 安装包上传、发布、强制升级与停用撤回权限');

INSERT IGNORE INTO sys_role_menu (role_id, menu_id, tenant_id)
SELECT r.role_id, 2420, r.tenant_id
FROM sys_role r
WHERE r.deleted = 0;

INSERT IGNORE INTO sys_role_menu (role_id, menu_id, tenant_id)
SELECT r.role_id, m.menu_id, r.tenant_id
FROM sys_role r
JOIN (SELECT 2421 AS menu_id UNION ALL SELECT 2422) m
WHERE r.deleted = 0
  AND r.role_key IN ('admin', 'platform_admin');
