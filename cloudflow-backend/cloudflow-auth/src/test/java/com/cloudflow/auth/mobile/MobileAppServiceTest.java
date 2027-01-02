package com.cloudflow.auth.mobile;

import com.cloudflow.auth.mobile.dto.MobileAppReleaseSaveDTO;
import com.cloudflow.auth.mobile.dto.MobileDeviceRegisterDTO;
import com.cloudflow.auth.mobile.entity.SysMobileAppRelease;
import com.cloudflow.auth.mobile.entity.SysMobileDevice;
import com.cloudflow.auth.mobile.mapper.SysMobileAppReleaseMapper;
import com.cloudflow.auth.mobile.mapper.SysMobileDeviceMapper;
import com.cloudflow.auth.mobile.service.MobileAppService;
import com.cloudflow.auth.mobile.vo.MobileAppReleaseVO;
import com.cloudflow.auth.mobile.vo.MobileDeviceVO;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.message.security.MessageSecretCipher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 移动 App 设备推送绑定与私有化版本治理基本功能测试（V2-MOB-06，纯内存 Stub 零外部依赖）。
 */
class MobileAppServiceTest {

    private InMemoryDeviceMapper deviceMapper;
    private InMemoryReleaseMapper releaseMapper;
    private MobileAppService service;

    @BeforeEach
    void setUp() {
        deviceMapper = new InMemoryDeviceMapper();
        releaseMapper = new InMemoryReleaseMapper();
        MessageSecretCipher secretCipher = new MessageSecretCipher("cloudflow-mobile-test-key-32bytes-0001");
        service = new MobileAppService(deviceMapper, releaseMapper, secretCipher);
        UserContext.setTenantId(100000L);
        UserContext.setUserId(101L);
        UserContext.setUserName("tester");
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void registerDeviceEncryptsPushTokenUpdatesAndUnregistersCleanly() {
        MobileDeviceRegisterDTO dto = new MobileDeviceRegisterDTO();
        dto.setDeviceId("dev-android-001");
        dto.setPlatform("android");
        dto.setDeviceModel("Pixel 9");
        dto.setAppVersion("2.0.0");
        dto.setPushProvider("fcm");
        dto.setPushToken("plain-secret-push-token-999");

        MobileDeviceVO created = service.registerDevice(dto);
        assertEquals("ANDROID", created.getPlatform());
        assertEquals("FCM", created.getPushProvider());
        assertTrue(created.isPushTokenBound());
        assertEquals(1, service.listMyDevices().size());

        SysMobileDevice stored = deviceMapper.selectByTenantUserDevice(100000L, 101L, "dev-android-001");
        assertNotNull(stored);
        assertTrue(stored.getPushTokenCipher().startsWith("mob1:"));
        assertNotEquals("plain-secret-push-token-999", stored.getPushTokenCipher());
        assertFalse(stored.getPushTokenCipher().contains("plain-secret-push-token-999"));

        // 重复注册同设备应更新版本号而非插入重复记录
        dto.setAppVersion("2.0.1");
        MobileDeviceVO updated = service.registerDevice(dto);
        assertEquals("2.0.1", updated.getAppVersion());
        assertEquals(1, service.listMyDevices().size());

        // 退登解绑后设备失效且密文清空
        service.unregisterDevice("dev-android-001");
        assertEquals(0, service.listMyDevices().size());
        SysMobileDevice afterUnregister = deviceMapper.selectByTenantUserDevice(100000L, 101L, "dev-android-001");
        assertEquals("INACTIVE", afterUnregister.getStatus());
        assertEquals("", afterUnregister.getPushTokenCipher());
    }

    @Test
    void publishAndQueryLatestReleaseSupportsTenantPriorityAndValidation() {
        MobileAppReleaseSaveDTO dto = new MobileAppReleaseSaveDTO();
        dto.setPlatform("ios");
        dto.setVersionCode(200);
        dto.setVersionName("2.0.0");
        dto.setForceUpdateFlag(1);
        dto.setDownloadUrl("https://oa.company.com/downloads/cloudflow.ipa");
        dto.setReleaseNotes("支持私有化扫码连服与定位打卡");

        MobileAppReleaseVO published = service.publishRelease(dto);
        assertEquals("IOS", published.getPlatform());
        assertTrue(published.isForceUpdate());
        assertEquals("PUBLISHED", published.getStatus());

        MobileAppReleaseVO latest = service.getLatestRelease("ios", 100000L);
        assertNotNull(latest);
        assertEquals(200, latest.getVersionCode());
        assertEquals(1, service.listReleases("IOS").size());

        assertThrows(ServiceException.class, () -> service.getLatestRelease("UNKNOWN_OS", 100000L));
    }

    private static final class InMemoryDeviceMapper implements SysMobileDeviceMapper {
        private final List<SysMobileDevice> rows = new ArrayList<>();
        private long seq = 500L;

        @Override
        public SysMobileDevice selectByTenantUserDevice(Long tenantId, Long userId, String deviceId) {
            for (SysMobileDevice row : rows) {
                if (Objects.equals(row.getTenantId(), tenantId)
                        && Objects.equals(row.getUserId(), userId)
                        && Objects.equals(row.getDeviceId(), deviceId)) {
                    return row;
                }
            }
            return null;
        }

        @Override
        public List<SysMobileDevice> selectActiveByUser(Long tenantId, Long userId) {
            List<SysMobileDevice> result = new ArrayList<>();
            for (SysMobileDevice row : rows) {
                if (Objects.equals(row.getTenantId(), tenantId)
                        && Objects.equals(row.getUserId(), userId)
                        && "ACTIVE".equals(row.getStatus())) {
                    result.add(row);
                }
            }
            return result;
        }

        @Override
        public int insertDevice(SysMobileDevice device) {
            device.setDeviceRecordId(++seq);
            rows.add(device);
            return 1;
        }

        @Override
        public int updateDevice(SysMobileDevice device) {
            return 1;
        }

        @Override
        public int deactivateDevice(Long tenantId, Long userId, String deviceId, String updateBy, LocalDateTime updateTime) {
            SysMobileDevice found = selectByTenantUserDevice(tenantId, userId, deviceId);
            if (found != null) {
                found.setStatus("INACTIVE");
                found.setPushTokenCipher("");
                found.setUpdateBy(updateBy);
                found.setUpdateTime(updateTime);
                return 1;
            }
            return 0;
        }
    }

    private static final class InMemoryReleaseMapper implements SysMobileAppReleaseMapper {
        private final List<SysMobileAppRelease> rows = new ArrayList<>();
        private long seq = 300L;

        @Override
        public SysMobileAppRelease selectLatestPublished(Long tenantId, String platform) {
            return rows.stream()
                    .filter(r -> "PUBLISHED".equals(r.getStatus())
                            && Objects.equals(r.getPlatform(), platform)
                            && (Objects.equals(r.getTenantId(), tenantId) || Long.valueOf(0L).equals(r.getTenantId())))
                    .sorted(Comparator
                            .comparingInt((SysMobileAppRelease r) -> Objects.equals(r.getTenantId(), tenantId) ? 0 : 1)
                            .thenComparing(SysMobileAppRelease::getVersionCode, Comparator.reverseOrder()))
                    .findFirst()
                    .orElse(null);
        }

        @Override
        public List<SysMobileAppRelease> selectReleases(Long tenantId, String platform) {
            List<SysMobileAppRelease> result = new ArrayList<>();
            for (SysMobileAppRelease row : rows) {
                if ((Objects.equals(row.getTenantId(), tenantId) || Long.valueOf(0L).equals(row.getTenantId()))
                        && (platform == null || Objects.equals(row.getPlatform(), platform))) {
                    result.add(row);
                }
            }
            return result;
        }

        @Override
        public int insertRelease(SysMobileAppRelease release) {
            release.setReleaseId(++seq);
            rows.add(release);
            return 1;
        }
    }
}
