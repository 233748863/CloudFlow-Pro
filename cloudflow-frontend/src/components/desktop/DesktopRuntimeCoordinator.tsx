import * as React from 'react';
import { listen } from '@tauri-apps/api/event';
import { IconServer, IconShieldLock } from '@tabler/icons-react';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { Button } from '@/components/ui/button';
import { toast } from '@/components/ui/toast';
import { useAuth } from '@/context/AuthContext';
import {
  consumePendingNativeDeepLinks,
  getDesktopPreferences,
  getDesktopRuntimeInfo,
  isAllowedDeepLinkPath,
  isWindowsDesktopRuntime,
  parseAndValidateDeepLink,
  saveDesktopPreferences,
  savePendingDeepLinkPath,
  type DesktopPreferences,
} from '@/services/desktop/desktopBridge';
import {
  desktopReleaseApi,
  type DesktopReleaseCheckVO,
} from '@/services/system/desktopRelease';
import {
  loadDesktopRuntimeConfig,
  saveActiveServerProfile,
  type ParsedServerQrConfig,
} from '@/services/desktopConfig';
import { navigateTo } from '@/utils/navigation';
import { getErrorMessage } from '@/utils/errorMessage';
import { DesktopUpdateModal } from './DesktopUpdateModal';

const STARTUP_UPDATE_DELAY_MS = 5_000;
const UPDATE_POLL_INTERVAL_MS = 6 * 60 * 60 * 1000; // 6 小时

/**
 * Windows 桌面客户端 V2 顶层运行时协调器：
 * 1. 处理 cloudflow:// 深链（站内单据直达 / 切服弹窗强确认）
 * 2. 处理通知点击唤醒后的单据路由跳转
 * 3. 管理启动 5 秒 + 每 6 小时自动检测更新 + 手动检测更新
 * 4. 挂载提示/强制双模式自动更新弹窗并广播可用更新给自定义标题栏
 */
export const DesktopRuntimeCoordinator: React.FC = () => {
  const { user } = useAuth();
  const userRef = React.useRef(user);
  userRef.current = user;

  const [pendingConnect, setPendingConnect] = React.useState<ParsedServerQrConfig | null>(null);
  const [switchingServer, setSwitchingServer] = React.useState(false);

  const [currentVersion, setCurrentVersion] = React.useState('2.0.0');
  const [updateCheck, setUpdateCheck] = React.useState<DesktopReleaseCheckVO | null>(null);
  const [updateModalOpen, setUpdateModalOpen] = React.useState(false);
  const checkingRef = React.useRef(false);

  const handleDeepLinkUrl = React.useCallback((rawUrl: string) => {
    const parsed = parseAndValidateDeepLink(rawUrl);
    if (parsed.kind === 'invalid') {
      toast.warning(parsed.reason);
      return;
    }

    if (parsed.kind === 'connect') {
      // 安全红线：严禁静默覆盖服务器地址，必须弹出可见确认框由员工手动确认
      setPendingConnect(parsed.server);
      return;
    }

    if (parsed.kind === 'open') {
      if (userRef.current) {
        navigateTo(parsed.path);
      } else {
        savePendingDeepLinkPath(parsed.path);
        toast.info('已记录目标单据链接，登录成功后将自动跳转');
        if (!window.location.pathname.endsWith('/login')) {
          navigateTo('/login');
        }
      }
    }
  }, []);

  const checkForUpdates = React.useCallback(async (manual: boolean) => {
    if (!isWindowsDesktopRuntime() || checkingRef.current) return;
    checkingRef.current = true;
    try {
      const [runtimeInfo, prefs, cfg] = await Promise.all([
        getDesktopRuntimeInfo(),
        getDesktopPreferences(),
        loadDesktopRuntimeConfig(),
      ]);
      if (!runtimeInfo) return;
      setCurrentVersion(runtimeInfo.version);

      const result = await desktopReleaseApi.checkLatest({
        arch: runtimeInfo.arch,
        currentVersionCode: runtimeInfo.versionCode,
        currentVersion: runtimeInfo.version,
        tenantCode: cfg.tenantCode,
      });

      window.dispatchEvent(
        new CustomEvent<DesktopReleaseCheckVO>('cloudflow:desktop-update-status', {
          detail: result,
        }),
      );

      if (!result.hasUpdate || !result.latest) {
        setUpdateCheck(null);
        setUpdateModalOpen(false);
        if (manual) {
          toast.success(`当前已是最新版本（v${runtimeInfo.version}）`);
        }
        return;
      }

      const skipped =
        !manual &&
        !result.forceUpdate &&
        prefs.skippedVersionCode === result.latest.versionCode;

      setUpdateCheck(result);
      if (!skipped) {
        setUpdateModalOpen(true);
      }
    } catch (err) {
      if (manual) {
        toast.error(getErrorMessage(err, '检查更新失败，请确认当前私有服务器连通性'));
      }
    } finally {
      checkingRef.current = false;
    }
  }, []);

  // 1. 监听深链、冷启动待处理深链、通知路由回跳与托盘事件
  React.useEffect(() => {
    if (!isWindowsDesktopRuntime()) return;

    void consumePendingNativeDeepLinks().then((links) => {
      for (const link of links) {
        handleDeepLinkUrl(link);
      }
    });

    const unlistenDeepLink = listen<string>('cloudflow://deep-link', (event) => {
      if (typeof event.payload === 'string') {
        handleDeepLinkUrl(event.payload);
      }
    });

    const unlistenNavRoute = listen<string>('cloudflow://navigate-route', (event) => {
      const target = typeof event.payload === 'string' ? event.payload : '';
      if (target && isAllowedDeepLinkPath(target)) {
        if (userRef.current) {
          navigateTo(target);
        } else {
          savePendingDeepLinkPath(target);
        }
      }
    });

    const unlistenManualUpdate = listen('cloudflow://check-update-manual', () => {
      void checkForUpdates(true);
    });

    const unlistenPrefsUpdated = listen<DesktopPreferences>('cloudflow://prefs-updated', (event) => {
      if (event.payload) {
        window.dispatchEvent(
          new CustomEvent<DesktopPreferences>('cloudflow:desktop-prefs-updated', {
            detail: event.payload,
          }),
        );
      }
    });

    const handleCustomCheck = () => {
      void checkForUpdates(true);
    };
    const handleOpenUpdateModal = () => {
      if (updateCheck?.hasUpdate && updateCheck.latest) {
        setUpdateModalOpen(true);
      } else {
        void checkForUpdates(true);
      }
    };

    window.addEventListener('cloudflow:trigger-update-check', handleCustomCheck);
    window.addEventListener('cloudflow:open-update-modal', handleOpenUpdateModal);

    return () => {
      void unlistenDeepLink.then((fn) => fn());
      void unlistenNavRoute.then((fn) => fn());
      void unlistenManualUpdate.then((fn) => fn());
      void unlistenPrefsUpdated.then((fn) => fn());
      window.removeEventListener('cloudflow:trigger-update-check', handleCustomCheck);
      window.removeEventListener('cloudflow:open-update-modal', handleOpenUpdateModal);
    };
  }, [checkForUpdates, handleDeepLinkUrl, updateCheck]);

  // 2. 启动延迟 5 秒首次自动检查 + 每 6 小时轮询一次
  React.useEffect(() => {
    if (!isWindowsDesktopRuntime()) return;
    const startupTimer = window.setTimeout(() => {
      void checkForUpdates(false);
    }, STARTUP_UPDATE_DELAY_MS);
    const pollTimer = window.setInterval(() => {
      void checkForUpdates(false);
    }, UPDATE_POLL_INTERVAL_MS);

    return () => {
      window.clearTimeout(startupTimer);
      window.clearInterval(pollTimer);
    };
  }, [checkForUpdates]);

  const handleConfirmSwitchServer = async () => {
    if (!pendingConnect) return;
    setSwitchingServer(true);
    try {
      await saveActiveServerProfile({
        name: pendingConnect.name,
        apiBaseUrl: pendingConnect.apiBaseUrl,
        wsBaseUrl: pendingConnect.wsBaseUrl,
        defaultTenantCode: pendingConnect.defaultTenantCode,
      });
      setPendingConnect(null);
      toast.success('已切换至新的私有化企业服务器，请重新登录');
      window.location.href = '/login';
    } catch (err) {
      toast.error(getErrorMessage(err, '切换企业服务器失败'));
    } finally {
      setSwitchingServer(false);
    }
  };

  const handleSkipVersion = async (versionCode: number) => {
    try {
      const prefs = await getDesktopPreferences();
      await saveDesktopPreferences({ ...prefs, skippedVersionCode: versionCode });
      setUpdateModalOpen(false);
      toast.info('已跳过该版本提示，可随时在桌面设置中手动检查更新');
    } catch {
      setUpdateModalOpen(false);
    }
  };

  if (!isWindowsDesktopRuntime()) {
    return null;
  }

  return (
    <>
      <DesktopUpdateModal
        open={updateModalOpen}
        updateCheck={updateCheck}
        currentVersion={currentVersion}
        onDismiss={() => setUpdateModalOpen(false)}
        onSkipVersion={(code) => void handleSkipVersion(code)}
        onOpenServerConfig={() => {
          window.dispatchEvent(new CustomEvent('cloudflow:open-server-config-ui'));
        }}
      />

      <Dialog
        open={Boolean(pendingConnect)}
        onOpenChange={(open) => {
          if (!open && !switchingServer) setPendingConnect(null);
        }}
      >
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle className="flex items-center gap-2">
              <IconServer className="size-4 text-primary" stroke={1.8} />
              <span>确认切换企业私有服务器</span>
            </DialogTitle>
            <DialogDescription>
              检测到外部链接请求修改 CloudFlow Pro 连接地址，请核对目标域名是否确属贵司内网或可信服务。
            </DialogDescription>
          </DialogHeader>

          {pendingConnect ? (
            <div className="space-y-3 py-1 text-xs">
              <Alert variant="warning">
                <AlertTitle className="flex items-center gap-1.5">
                  <IconShieldLock className="size-3.5" stroke={1.8} />
                  <span>安全防钓鱼校验</span>
                </AlertTitle>
                <AlertDescription>
                  切服将清除当前登录会话并重新连接以下地址，若非贵司 IT 管理员下发，请点击取消。
                </AlertDescription>
              </Alert>

              <div className="space-y-1.5 rounded-[6px] border border-border bg-muted/40 p-3">
                <div className="flex items-center justify-between gap-2">
                  <span className="text-muted-foreground">服务器名称</span>
                  <span className="font-medium text-foreground">{pendingConnect.name || '企业私有服务器'}</span>
                </div>
                <div className="flex items-center justify-between gap-2">
                  <span className="text-muted-foreground">API 地址</span>
                  <span className="truncate font-mono font-medium text-foreground">{pendingConnect.apiBaseUrl}</span>
                </div>
                {pendingConnect.defaultTenantCode ? (
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-muted-foreground">默认企业编码</span>
                    <span className="font-mono text-foreground">{pendingConnect.defaultTenantCode}</span>
                  </div>
                ) : null}
              </div>
            </div>
          ) : null}

          <DialogFooter>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={switchingServer}
              onClick={() => setPendingConnect(null)}
            >
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={switchingServer}
              onClick={() => void handleConfirmSwitchServer()}
            >
              {switchingServer ? '正在切换…' : '确认切换服务器'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </>
  );
};
