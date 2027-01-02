package com.cloudflow.auth.mobile.service;

import com.cloudflow.auth.mobile.dto.MobileAppReleaseSaveDTO;
import com.cloudflow.auth.mobile.dto.MobileDeviceRegisterDTO;
import com.cloudflow.auth.mobile.entity.SysMobileAppRelease;
import com.cloudflow.auth.mobile.entity.SysMobileDevice;
import com.cloudflow.auth.mobile.mapper.SysMobileAppReleaseMapper;
import com.cloudflow.auth.mobile.mapper.SysMobileDeviceMapper;
import com.cloudflow.auth.mobile.vo.MobileAppReleaseVO;
import com.cloudflow.auth.mobile.vo.MobileDeviceVO;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.message.security.MessageSecretCipher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 独立移动 App 设备推送绑定与私有化版本治理服务（V2-MOB-06）。
 */
@Service
@RequiredArgsConstructor
public class MobileAppService {

    private static final List<String> VALID_PLATFORMS = List.of("ANDROID", "IOS");
    private static final List<String> VALID_PROVIDERS = List.of("APNS", "FCM", "VENDOR", "NONE");
    private static final String TOKEN_PREFIX = "mob1:";

    private final SysMobileDeviceMapper mobileDeviceMapper;
    private final SysMobileAppReleaseMapper mobileAppReleaseMapper;
    private final MessageSecretCipher messageSecretCipher;

    @Transactional(rollbackFor = Exception.class)
    public MobileDeviceVO registerDevice(MobileDeviceRegisterDTO dto) {
        Long tenantId = requireTenantId();
        Long userId = requireUserId();
        String operator = currentOperator();
        String platform = normalizePlatform(dto.getPlatform());
        String provider = normalizeProvider(dto.getPushProvider());
        String deviceId = dto.getDeviceId().trim();
        String tokenCipher = encryptPushToken(dto.getPushToken());
        LocalDateTime now = LocalDateTime.now();

        SysMobileDevice existing = mobileDeviceMapper.selectByTenantUserDevice(tenantId, userId, deviceId);
        if (existing == null) {
            SysMobileDevice created = new SysMobileDevice();
            created.setTenantId(tenantId);
            created.setUserId(userId);
            created.setDeviceId(deviceId);
            created.setPlatform(platform);
            created.setDeviceModel(safeTrim(dto.getDeviceModel()));
            created.setAppVersion(safeTrim(dto.getAppVersion()));
            created.setPushProvider(provider);
            created.setPushTokenCipher(tokenCipher);
            created.setStatus("ACTIVE");
            created.setLastActiveTime(now);
            created.setCreateBy(operator);
            created.setCreateTime(now);
            created.setUpdateBy(operator);
            created.setUpdateTime(now);
            mobileDeviceMapper.insertDevice(created);
            return toDeviceVO(created);
        }

        existing.setPlatform(platform);
        existing.setDeviceModel(safeTrim(dto.getDeviceModel()));
        existing.setAppVersion(safeTrim(dto.getAppVersion()));
        existing.setPushProvider(provider);
        if (StringUtils.hasText(tokenCipher)) {
            existing.setPushTokenCipher(tokenCipher);
        }
        existing.setStatus("ACTIVE");
        existing.setLastActiveTime(now);
        existing.setUpdateBy(operator);
        existing.setUpdateTime(now);
        mobileDeviceMapper.updateDevice(existing);
        return toDeviceVO(existing);
    }

    @Transactional(rollbackFor = Exception.class)
    public void unregisterDevice(String deviceId) {
        if (!StringUtils.hasText(deviceId)) {
            throw new ServiceException("设备标识不能为空");
        }
        Long tenantId = requireTenantId();
        Long userId = requireUserId();
        mobileDeviceMapper.deactivateDevice(tenantId, userId, deviceId.trim(), currentOperator(), LocalDateTime.now());
    }

    public List<MobileDeviceVO> listMyDevices() {
        Long tenantId = requireTenantId();
        Long userId = requireUserId();
        List<SysMobileDevice> rows = mobileDeviceMapper.selectActiveByUser(tenantId, userId);
        List<MobileDeviceVO> result = new ArrayList<>(rows.size());
        for (SysMobileDevice row : rows) {
            result.add(toDeviceVO(row));
        }
        return result;
    }

    public MobileAppReleaseVO getLatestRelease(String platform, Long tenantId) {
        String normalizedPlatform = normalizePlatform(platform);
        Long effectiveTenantId = tenantId == null ? 0L : tenantId;
        SysMobileAppRelease latest = mobileAppReleaseMapper.selectLatestPublished(effectiveTenantId, normalizedPlatform);
        return latest == null ? null : toReleaseVO(latest);
    }

    public List<MobileAppReleaseVO> listReleases(String platform) {
        Long tenantId = requireTenantId();
        String normalizedPlatform = StringUtils.hasText(platform) ? normalizePlatform(platform) : null;
        List<SysMobileAppRelease> rows = mobileAppReleaseMapper.selectReleases(tenantId, normalizedPlatform);
        List<MobileAppReleaseVO> result = new ArrayList<>(rows.size());
        for (SysMobileAppRelease row : rows) {
            result.add(toReleaseVO(row));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public MobileAppReleaseVO publishRelease(MobileAppReleaseSaveDTO dto) {
        Long tenantId = requireTenantId();
        String operator = currentOperator();
        String platform = normalizePlatform(dto.getPlatform());
        String status = StringUtils.hasText(dto.getStatus()) ? dto.getStatus().trim().toUpperCase(Locale.ROOT) : "PUBLISHED";
        if (!List.of("PUBLISHED", "DISABLED").contains(status)) {
            throw new ServiceException("版本状态仅支持 PUBLISHED 或 DISABLED");
        }
        LocalDateTime now = LocalDateTime.now();

        SysMobileAppRelease entity = new SysMobileAppRelease();
        entity.setTenantId(tenantId);
        entity.setPlatform(platform);
        entity.setVersionCode(dto.getVersionCode());
        entity.setVersionName(dto.getVersionName().trim());
        entity.setForceUpdateFlag(Integer.valueOf(1).equals(dto.getForceUpdateFlag()) ? 1 : 0);
        entity.setDownloadFileId(dto.getDownloadFileId());
        entity.setDownloadUrl(safeTrim(dto.getDownloadUrl()));
        entity.setReleaseNotes(safeTrim(dto.getReleaseNotes()));
        entity.setStatus(status);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        mobileAppReleaseMapper.insertRelease(entity);
        return toReleaseVO(entity);
    }

    private String encryptPushToken(String plainToken) {
        if (!StringUtils.hasText(plainToken)) {
            return "";
        }
        return TOKEN_PREFIX + messageSecretCipher.encrypt(plainToken.trim());
    }

    private String normalizePlatform(String platform) {
        if (!StringUtils.hasText(platform)) {
            throw new ServiceException("平台不能为空");
        }
        String upper = platform.trim().toUpperCase(Locale.ROOT);
        if (!VALID_PLATFORMS.contains(upper)) {
            throw new ServiceException("平台仅支持 ANDROID 或 IOS");
        }
        return upper;
    }

    private String normalizeProvider(String provider) {
        if (!StringUtils.hasText(provider)) {
            return "NONE";
        }
        String upper = provider.trim().toUpperCase(Locale.ROOT);
        if (!VALID_PROVIDERS.contains(upper)) {
            throw new ServiceException("推送通道仅支持 APNS / FCM / VENDOR / NONE");
        }
        return upper;
    }

    private Long requireTenantId() {
        Long tenantId = UserContext.getTenantId();
        if (tenantId == null) {
            throw new ServiceException("缺少租户上下文");
        }
        return tenantId;
    }

    private Long requireUserId() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new ServiceException("缺少登录用户上下文");
        }
        return userId;
    }

    private String currentOperator() {
        String userName = UserContext.getUserName();
        return StringUtils.hasText(userName) ? userName : "system";
    }

    private String safeTrim(String text) {
        return text == null ? "" : text.trim();
    }

    private MobileDeviceVO toDeviceVO(SysMobileDevice entity) {
        MobileDeviceVO vo = new MobileDeviceVO();
        vo.setDeviceRecordId(entity.getDeviceRecordId());
        vo.setDeviceId(entity.getDeviceId());
        vo.setPlatform(entity.getPlatform());
        vo.setDeviceModel(entity.getDeviceModel());
        vo.setAppVersion(entity.getAppVersion());
        vo.setPushProvider(entity.getPushProvider());
        vo.setPushTokenBound(StringUtils.hasText(entity.getPushTokenCipher()));
        vo.setStatus(entity.getStatus());
        vo.setLastActiveTime(entity.getLastActiveTime());
        return vo;
    }

    private MobileAppReleaseVO toReleaseVO(SysMobileAppRelease entity) {
        MobileAppReleaseVO vo = new MobileAppReleaseVO();
        vo.setReleaseId(entity.getReleaseId());
        vo.setPlatform(entity.getPlatform());
        vo.setVersionCode(entity.getVersionCode());
        vo.setVersionName(entity.getVersionName());
        vo.setForceUpdate(Integer.valueOf(1).equals(entity.getForceUpdateFlag()));
        vo.setDownloadFileId(entity.getDownloadFileId());
        vo.setDownloadUrl(entity.getDownloadUrl());
        vo.setReleaseNotes(entity.getReleaseNotes());
        vo.setStatus(entity.getStatus());
        vo.setCreateTime(entity.getCreateTime());
        return vo;
    }
}
