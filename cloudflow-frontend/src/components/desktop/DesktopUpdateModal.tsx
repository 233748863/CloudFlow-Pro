import * as React from 'react';
import { listen } from '@tauri-apps/api/event';
import {
  IconAlertTriangle,
  IconCheck,
  IconCloudDownload,
  IconRefresh,
  IconServer,
  IconShieldCheck,
  IconX,
} from '@tabler/icons-react';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Progress } from '@/components/ui/progress';
import { toast } from '@/components/ui/toast';
import {
  downloadAndVerifyDesktopUpdate,
  installVerifiedDesktopUpdate,
  type UpdateDownloadProgress,
  type VerifiedUpdatePackage,
} from '@/services/desktop/desktopBridge';
import {
  formatBytes,
  resolveFullReleaseDownloadUrl,
  type DesktopReleaseCheckVO,
} from '@/services/system/desktopRelease';
import { loadDesktopRuntimeConfig } from '@/services/desktopConfig';
import { getErrorMessage } from '@/utils/errorMessage';

export interface DesktopUpdateModalProps {
  open: boolean;
  updateCheck: DesktopReleaseCheckVO | null;
  currentVersion: string;
  onDismiss: () => void;
  onSkipVersion: (versionCode: number) => void;
  onOpenServerConfig: () => void;
}

export const DesktopUpdateModal: React.FC<DesktopUpdateModalProps> = ({
  open,
  updateCheck,
  currentVersion,
  onDismiss,
  onSkipVersion,
  onOpenServerConfig,
}) => {
  const latest = updateCheck?.latest ?? null;
  const forceUpdate = Boolean(updateCheck?.forceUpdate);

  const [downloading, setDownloading] = React.useState(false);
  const [installing, setInstalling] = React.useState(false);
  const [progress, setProgress] = React.useState<UpdateDownloadProgress | null>(null);
  const [verifiedPkg, setVerifiedPkg] = React.useState<VerifiedUpdatePackage | null>(null);
  const [errorMsg, setErrorMsg] = React.useState<string | null>(null);

  React.useEffect(() => {
    setDownloading(false);
    setInstalling(false);
    setProgress(null);
    setVerifiedPkg(null);
    setErrorMsg(null);
  }, [latest?.releaseId]);

  React.useEffect(() => {
    if (!open) return;
    const unlistenPromise = listen<UpdateDownloadProgress>(
      'cloudflow://update-download-progress',
      (event) => {
        if (event.payload) {
          setProgress(event.payload);
        }
      },
    );
    return () => {
      void unlistenPromise.then((fn) => fn());
    };
  }, [open]);

  if (!latest || !open) return null;

  const handleDownload = async () => {
    setErrorMsg(null);
    setDownloading(true);
    setVerifiedPkg(null);
    setProgress({
      downloadedBytes: 0,
      totalBytes: latest.fileSizeBytes || 0,
      percent: 0,
      phase: 'downloading',
    });

    try {
      const cfg = await loadDesktopRuntimeConfig();
      const downloadUrl = resolveFullReleaseDownloadUrl(cfg.apiBaseUrl, latest);
      if (!downloadUrl) {
        throw new Error('该版本未配置有效安装包下载地址，请联系企业管理员');
      }
      const pkg = await downloadAndVerifyDesktopUpdate({
        downloadUrl,
        expectedSha256: latest.packageSha256,
        installerType: latest.installerType || 'MSI',
        versionName: latest.versionName,
        updaterSignature: latest.updaterSignature,
      });
      setVerifiedPkg(pkg);
      toast.success(`v${latest.versionName} 下载并校验通过，请点击重启安装`);
    } catch (err) {
      const msg = getErrorMessage(err, '安装包下载或安全校验失败');
      setErrorMsg(msg);
      toast.error(msg);
    } finally {
      setDownloading(false);
    }
  };

  const handleInstall = async () => {
    if (!verifiedPkg) return;
    setErrorMsg(null);
    setInstalling(true);
    try {
      await installVerifiedDesktopUpdate({
        filePath: verifiedPkg.filePath,
        expectedSha256: verifiedPkg.sha256,
        installerType: verifiedPkg.installerType,
      });
      toast.info('正在启动安装程序并退出当前客户端…');
    } catch (err) {
      const msg = getErrorMessage(err, '启动安装程序失败');
      setErrorMsg(msg);
      toast.error(msg);
      setInstalling(false);
    }
  };

  // 非强制更新且尚未进入强制模态：右下角浮动卡片（不阻塞办公）
  if (!forceUpdate) {
    return (
      <div
        role="dialog"
        aria-label="桌面客户端版本更新提醒"
        className="fixed bottom-4 right-4 z-[60] w-[380px] max-w-[calc(100vw-24px)] rounded-[10px] border border-border bg-card p-4 shadow-xl"
      >
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-2">
            <IconCloudDownload className="size-4 shrink-0 text-primary" stroke={1.8} />
            <div>
              <div className="flex items-center gap-1.5 text-[13px] font-semibold text-foreground">
                <span>发现新版本 v{latest.versionName}</span>
                <Badge tone="info" className="text-[10px]">
                  {latest.installerType || 'MSI'}
                </Badge>
              </div>
              <div className="text-[11px] text-muted-foreground">
                当前版本 v{currentVersion} · 安装包 {formatBytes(latest.fileSizeBytes)}
              </div>
            </div>
          </div>
          <button
            type="button"
            disabled={downloading || installing}
            onClick={onDismiss}
            className="rounded p-1 text-muted-foreground transition-colors hover:bg-muted hover:text-foreground disabled:opacity-40"
            aria-label="关闭更新卡片"
          >
            <IconX className="size-3.5" stroke={2} />
          </button>
        </div>

        {latest.releaseNotes ? (
          <div className="mt-2.5 max-h-28 overflow-y-auto whitespace-pre-wrap rounded-[6px] border border-border bg-muted/40 px-2.5 py-2 text-[12px] leading-relaxed text-foreground">
            {latest.releaseNotes}
          </div>
        ) : null}

        {progress && (downloading || verifiedPkg) ? (
          <div className="mt-3 space-y-1">
            <Progress
              value={progress.percent}
              tone={verifiedPkg ? 'success' : 'info'}
              size="sm"
              showLabel
              label={
                verifiedPkg
                  ? 'SHA-256 指纹校验已通过'
                  : progress.phase === 'verifying'
                    ? '正在核验安装包 SHA-256 安全指纹…'
                    : `正在下载（${formatBytes(progress.downloadedBytes)} / ${formatBytes(progress.totalBytes || latest.fileSizeBytes)}）`
              }
            />
          </div>
        ) : null}

        {errorMsg ? (
          <Alert variant="error" className="mt-2.5 py-2 text-[11.5px]">
            <AlertDescription>{errorMsg}</AlertDescription>
          </Alert>
        ) : null}

        <div className="mt-3 flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-1.5">
            <Button
              type="button"
              variant="ghost"
              size="xs"
              disabled={downloading || installing}
              onClick={() => onSkipVersion(latest.versionCode)}
            >
              跳过此版本
            </Button>
            <Button
              type="button"
              variant="ghost"
              size="xs"
              disabled={downloading || installing}
              onClick={onDismiss}
            >
              本次忽略
            </Button>
          </div>
          {verifiedPkg ? (
            <Button type="button" size="xs" disabled={installing} onClick={() => void handleInstall()}>
              <IconCheck className="size-3.5" stroke={2} />
              {installing ? '正在启动安装…' : '重启并安装更新'}
            </Button>
          ) : (
            <Button type="button" size="xs" disabled={downloading} onClick={() => void handleDownload()}>
              <IconCloudDownload className="size-3.5" stroke={1.8} />
              {downloading ? '后台下载中…' : '立即下载更新'}
            </Button>
          )}
        </div>
      </div>
    );
  }

  // 强制更新模态对话框：不可关闭，屏蔽业务操作，仅保留「切换企业服务器」防连错服锁死
  return (
    <Dialog open disablePointerDismissal onOpenChange={() => undefined}>
      <DialogContent className="max-w-lg" showCloseButton={false}>
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2 text-foreground">
            <IconAlertTriangle className="size-5 text-amber-500" stroke={1.9} />
            <span>企业要求升级至客户端 v{latest.versionName}</span>
          </DialogTitle>
          <DialogDescription>
            当前客户端版本 v{currentVersion}（Build {updateCheck?.currentVersionCode}）低于服务器最低要求，请升级后继续办公。
          </DialogDescription>
        </DialogHeader>

        <div className="space-y-3 py-1 text-xs">
          <Alert variant="warning">
            <AlertTitle>安全与完整性保护已开启</AlertTitle>
            <AlertDescription>
              安装包将直接从贵司私有化服务器下载，并在本机强制核验 SHA-256 指纹，校验通过后自动启动安装程序。
            </AlertDescription>
          </Alert>

          <div className="rounded-[6px] border border-border bg-muted/40 p-3">
            <div className="flex items-center justify-between text-[11px] text-muted-foreground">
              <span>新版本：v{latest.versionName}（Build {latest.versionCode}）</span>
              <span>大小：{formatBytes(latest.fileSizeBytes)}</span>
            </div>
            <div className="mt-2 max-h-36 overflow-y-auto whitespace-pre-wrap text-[12.5px] leading-relaxed text-foreground">
              {latest.releaseNotes || '包含重要安全修复与私有化接口兼容升级，请立即更新。'}
            </div>
          </div>

          {progress && (downloading || verifiedPkg) ? (
            <Progress
              value={progress.percent}
              tone={verifiedPkg ? 'success' : 'info'}
              size="md"
              showLabel
              label={
                verifiedPkg
                  ? '安装包完整性校验通过，准备替换旧版'
                  : progress.phase === 'verifying'
                    ? '正在执行 SHA-256 与数字签名校验…'
                    : `下载中 ${formatBytes(progress.downloadedBytes)} / ${formatBytes(progress.totalBytes || latest.fileSizeBytes)}`
              }
            />
          ) : null}

          {verifiedPkg ? (
            <div className="flex items-center gap-1.5 rounded-[6px] border border-emerald-500/30 bg-emerald-500/10 px-2.5 py-2 text-[11.5px] text-emerald-700 dark:text-emerald-300">
              <IconShieldCheck className="size-4 shrink-0" stroke={1.8} />
              <span className="truncate font-mono">
                SHA-256: {verifiedPkg.sha256.slice(0, 24)}…{verifiedPkg.signatureVerified ? ' · Minisign 已验签' : ''}
              </span>
            </div>
          ) : null}

          {errorMsg ? (
            <Alert variant="error">
              <AlertDescription>{errorMsg}</AlertDescription>
            </Alert>
          ) : null}
        </div>

        <DialogFooter className="flex-wrap items-center justify-between gap-2 sm:justify-between">
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={downloading || installing}
            onClick={onOpenServerConfig}
          >
            <IconServer className="size-3.5" stroke={1.75} />
            切换企业服务器
          </Button>
          {verifiedPkg ? (
            <Button type="button" size="sm" disabled={installing} onClick={() => void handleInstall()}>
              <IconRefresh className="size-3.5" stroke={1.8} />
              {installing ? '正在启动安装程序…' : '立即重启并安装'}
            </Button>
          ) : (
            <Button type="button" size="sm" disabled={downloading} onClick={() => void handleDownload()}>
              <IconCloudDownload className="size-3.5" stroke={1.8} />
              {downloading ? '正在下载并校验…' : '立即升级'}
            </Button>
          )}
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};
