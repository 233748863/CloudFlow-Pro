import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import QRCode from 'qrcode';
import {
  IconAlertTriangle,
  IconBan,
  IconCheck,
  IconCloudDownload,
  IconCopy,
  IconDeviceDesktop,
  IconDeviceMobile,
  IconPlus,
  IconQrcode,
  IconRefresh,
  IconShieldCheck,
  IconUpload,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Switch } from '@/components/ui/switch';
import { Progress } from '@/components/ui/progress';
import { toast } from '@/components/ui/toast';
import { useAuth } from '@/context/AuthContext';
import { useRouteTab } from '@/hooks/useRouteTab';
import {
  desktopReleaseApi,
  formatBytes,
  type DesktopInstallerType,
  type DesktopInstallerUploadVO,
  type DesktopReleaseStatus,
  type DesktopReleaseVO,
} from '@/services/system/desktopRelease';
import { mobileAppApi, type MobileAppReleaseVO } from '@/services/system/mobileApp';
import { buildServerQrPayload, loadDesktopRuntimeConfig } from '@/services/desktopConfig';
import { copyToClipboard } from '@/utils/clipboard';
import { getErrorMessage } from '@/utils/errorMessage';

const MAX_DESKTOP_INSTALLER_BYTES = 200 * 1024 * 1024;

function statusBadge(status: string) {
  switch (status) {
    case 'PUBLISHED':
      return <Badge tone="success" dot>已发布</Badge>;
    case 'DRAFT':
      return <Badge tone="info" dot>草稿</Badge>;
    case 'DISABLED':
      return <Badge tone="danger" dot>已停用/撤回</Badge>;
    default:
      return <Badge tone="neutral">{status}</Badge>;
  }
}

export default function ClientReleaseManagePage({ defaultTab = 'desktop' }: { defaultTab?: string } = {}) {
  const { user, hasPermission } = useAuth();
  const queryClient = useQueryClient();
  const canManageDesktop = hasPermission('system:desktop-release:manage');
  const canManageMobile = hasPermission('system:config:edit');
  const [activeTab, setActiveTab] = useRouteTab(defaultTab, ['desktop', 'mobile', 'onboarding']);

  const [statusFilter, setStatusFilter] = React.useState<string>('');
  const desktopReleasesQuery = useQuery({
    queryKey: ['system', 'desktop-releases', statusFilter],
    queryFn: () => desktopReleaseApi.listReleases({ status: statusFilter || undefined }),
  });

  const mobileReleasesQuery = useQuery({
    queryKey: ['system', 'mobile-releases'],
    queryFn: () => mobileAppApi.listReleases(),
    enabled: activeTab === 'mobile',
  });

  // 发布新桌面版本弹窗状态
  const [createOpen, setCreateOpen] = React.useState(false);
  const [uploading, setUploading] = React.useState(false);
  const [uploadPercent, setUploadPercent] = React.useState(0);
  const [uploadedInfo, setUploadedInfo] = React.useState<DesktopInstallerUploadVO | null>(null);

  const [installerType, setInstallerType] = React.useState<DesktopInstallerType>('MSI');
  const [versionName, setVersionName] = React.useState('2.0.1');
  const [versionCode, setVersionCode] = React.useState('201');
  const [forceUpdate, setForceUpdate] = React.useState(false);
  const [minSupportedCode, setMinSupportedCode] = React.useState('100');
  const [downloadUrl, setDownloadUrl] = React.useState('');
  const [manualSha256, setManualSha256] = React.useState('');
  const [updaterSignature, setUpdaterSignature] = React.useState('');
  const [releaseNotes, setReleaseNotes] = React.useState('');
  const [publishStatus, setPublishStatus] = React.useState<DesktopReleaseStatus>('PUBLISHED');
  const [platformGlobal, setPlatformGlobal] = React.useState(true);

  // 状态变更/紧急撤回二次确认
  const [statusActionTarget, setStatusActionTarget] = React.useState<{
    release: DesktopReleaseVO;
    nextStatus: DesktopReleaseStatus;
  } | null>(null);

  // 移动 App 发布弹窗
  const [mobileCreateOpen, setMobileCreateOpen] = React.useState(false);
  const [mobilePlatform, setMobilePlatform] = React.useState<'ANDROID' | 'IOS'>('ANDROID');
  const [mobileVersionCode, setMobileVersionCode] = React.useState('200');
  const [mobileVersionName, setMobileVersionName] = React.useState('2.0.0');
  const [mobileForce, setMobileForce] = React.useState(false);
  const [mobileDownloadUrl, setMobileDownloadUrl] = React.useState('');
  const [mobileNotes, setMobileNotes] = React.useState('');

  // 一键入网链接与二维码配置
  const [connectApiUrl, setConnectApiUrl] = React.useState('');
  const [connectTenantCode, setConnectTenantCode] = React.useState('');
  const [connectServerName, setConnectServerName] = React.useState('企业生产环境');
  const [qrDataUrl, setQrDataUrl] = React.useState('');

  React.useEffect(() => {
    void loadDesktopRuntimeConfig().then((cfg) => {
      const origin = cfg.apiBaseUrl.startsWith('http')
        ? cfg.apiBaseUrl
        : `${window.location.origin}${cfg.apiBaseUrl}`;
      setConnectApiUrl(origin);
    });
  }, []);

  const connectDeepLink = React.useMemo(() => {
    if (!connectApiUrl.trim()) return '';
    return buildServerQrPayload({
      apiBaseUrl: connectApiUrl.trim(),
      defaultTenantCode: connectTenantCode.trim() || undefined,
      name: connectServerName.trim() || undefined,
    });
  }, [connectApiUrl, connectTenantCode, connectServerName]);

  React.useEffect(() => {
    if (!connectDeepLink) {
      setQrDataUrl('');
      return;
    }
    void QRCode.toDataURL(connectDeepLink, { width: 180, margin: 1 })
      .then((url) => setQrDataUrl(url))
      .catch(() => setQrDataUrl(''));
  }, [connectDeepLink]);

  const resetDesktopForm = () => {
    const rows = desktopReleasesQuery.data ?? [];
    const maxCode = rows.reduce((max, item) => Math.max(max, item.versionCode || 0), 200);
    setUploadedInfo(null);
    setUploadPercent(0);
    setInstallerType('MSI');
    setVersionCode(String(maxCode + 1));
    setVersionName(`2.0.${Math.max(1, maxCode - 199)}`);
    setForceUpdate(false);
    setMinSupportedCode('100');
    setDownloadUrl('');
    setManualSha256('');
    setUpdaterSignature('');
    setReleaseNotes('');
    setPublishStatus('PUBLISHED');
    setPlatformGlobal(true);
  };

  const handleFileChange = async (event: React.ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    event.target.value = '';
    if (!file) return;

    const lowerName = file.name.toLowerCase();
    if (!lowerName.endsWith('.msi') && !lowerName.endsWith('.exe')) {
      toast.warning('仅支持上传 .msi 或 .exe 格式的 Windows 客户端安装包');
      return;
    }
    if (file.size > MAX_DESKTOP_INSTALLER_BYTES) {
      toast.warning('单个安装包不能超过 200 MiB');
      return;
    }

    setUploading(true);
    setUploadPercent(0);
    try {
      const result = await desktopReleaseApi.uploadInstaller(file, setUploadPercent);
      setUploadedInfo(result);
      setInstallerType(result.installerType);
      setManualSha256(result.packageSha256);
      toast.success(`安装包上传成功，已自动计算 SHA-256 指纹（${formatBytes(result.fileSizeBytes)}）`);
    } catch (err) {
      toast.error(getErrorMessage(err, '安装包上传失败'));
    } finally {
      setUploading(false);
    }
  };

  const createDesktopMutation = useMutation({
    mutationFn: () => {
      const parsedCode = Number.parseInt(versionCode, 10);
      const parsedMin = Number.parseInt(minSupportedCode, 10);
      if (!Number.isFinite(parsedCode) || parsedCode < 1) {
        throw new Error('请输入大于 0 的递增整数版本号');
      }
      if (!versionName.trim()) {
        throw new Error('请输入展示版本号（如 2.0.1）');
      }
      if (!uploadedInfo && !downloadUrl.trim()) {
        throw new Error('请上传 .msi/.exe 安装包，或填写内网镜像下载地址');
      }
      return desktopReleaseApi.createRelease({
        arch: 'x64',
        installerType,
        versionCode: parsedCode,
        versionName: versionName.trim(),
        forceUpdateFlag: forceUpdate ? 1 : 0,
        minSupportedVersionCode: Number.isFinite(parsedMin) && parsedMin >= 1 ? parsedMin : 1,
        downloadFileId: uploadedInfo?.fileId ?? null,
        downloadUrl: uploadedInfo ? undefined : downloadUrl.trim(),
        fileSizeBytes: uploadedInfo?.fileSizeBytes,
        packageSha256: uploadedInfo?.packageSha256 || manualSha256.trim(),
        updaterSignature: updaterSignature.trim() || undefined,
        releaseNotes: releaseNotes.trim(),
        status: publishStatus,
        platformGlobalFlag: platformGlobal,
      });
    },
    onSuccess: async (created) => {
      toast.success(`Windows 客户端 v${created.versionName} 已保存（${created.status}）`);
      setCreateOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['system', 'desktop-releases'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '发布桌面客户端版本失败')),
  });

  const updateStatusMutation = useMutation({
    mutationFn: (payload: { releaseId: number; status: DesktopReleaseStatus; version: number; reason: string }) =>
      desktopReleaseApi.updateReleaseStatus(payload.releaseId, {
        status: payload.status,
        version: payload.version,
        reason: payload.reason,
      }),
    onSuccess: async (updated) => {
      toast.success(`版本 v${updated.versionName} 状态已变更为 ${updated.status}`);
      setStatusActionTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['system', 'desktop-releases'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '变更版本状态失败')),
  });

  const createMobileMutation = useMutation({
    mutationFn: () =>
      mobileAppApi.publishRelease({
        platform: mobilePlatform,
        versionCode: Number.parseInt(mobileVersionCode, 10),
        versionName: mobileVersionName.trim(),
        forceUpdateFlag: mobileForce ? 1 : 0,
        downloadUrl: mobileDownloadUrl.trim(),
        releaseNotes: mobileNotes.trim(),
        status: 'PUBLISHED',
      }),
    onSuccess: async () => {
      toast.success('移动 App 版本已发布');
      setMobileCreateOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['system', 'mobile-releases'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '发布移动 App 版本失败')),
  });

  const desktopRows = desktopReleasesQuery.data ?? [];
  const latestPublishedDesktop = React.useMemo(
    () => desktopRows.find((row) => row.status === 'PUBLISHED') ?? null,
    [desktopRows],
  );

  const desktopColumns: DataTableColumn<DesktopReleaseVO>[] = [
    {
      key: 'versionName',
      title: '版本号 / 架构',
      render: (row) => (
        <div className="space-y-0.5">
          <div className="flex items-center gap-1.5 font-semibold text-foreground">
            <span>v{row.versionName}</span>
            <Badge tone="neutral" className="font-mono text-[10px]">
              Build {row.versionCode}
            </Badge>
            <Badge tone="info" className="text-[10px]">
              {row.installerType}
            </Badge>
          </div>
          <div className="text-[11px] text-muted-foreground">
            Windows {row.arch} · {row.tenantId === 0 ? '平台全局' : `租户 ${row.tenantId}`}
          </div>
        </div>
      ),
    },
    {
      key: 'policy',
      title: '升级策略',
      render: (row) => (
        <div className="space-y-0.5">
          <Badge tone={row.forceUpdate ? 'warning' : 'info'}>
            {row.forceUpdate ? '强制更新' : '提示更新'}
          </Badge>
          <div className="text-[11px] text-muted-foreground">
            最低兼容 Build {row.minSupportedVersionCode}
          </div>
        </div>
      ),
    },
    {
      key: 'package',
      title: '安装包与 SHA-256 指纹',
      render: (row) => (
        <div className="space-y-0.5">
          <div className="text-xs text-foreground">
            {formatBytes(row.fileSizeBytes)} · {row.downloadFileId ? '私有托管' : '内网镜像'}
          </div>
          <div className="max-w-[200px] truncate font-mono text-[11px] text-muted-foreground" title={row.packageSha256}>
            {row.packageSha256 || '-'}
          </div>
        </div>
      ),
    },
    {
      key: 'status',
      title: '发布状态',
      render: (row) => statusBadge(row.status),
    },
    {
      key: 'releaseNotes',
      title: '更新日志',
      render: (row) => (
        <div className="max-w-[240px] truncate text-xs text-muted-foreground" title={row.releaseNotes}>
          {row.releaseNotes || '-'}
        </div>
      ),
    },
    {
      key: 'createTime',
      title: '发布人 / 时间',
      render: (row) => (
        <div className="text-xs text-muted-foreground">
          <div>{row.createBy || '-'}</div>
          <div>{row.createTime || '-'}</div>
        </div>
      ),
    },
    {
      key: 'actions',
      title: '操作',
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1.5">
          {canManageDesktop && row.status === 'PUBLISHED' ? (
            <Button
              size="xs"
              variant="destructive"
              onClick={() => setStatusActionTarget({ release: row, nextStatus: 'DISABLED' })}
            >
              <IconBan className="size-3.5" stroke={1.8} />
              停用撤回
            </Button>
          ) : null}
          {canManageDesktop && row.status !== 'PUBLISHED' ? (
            <Button
              size="xs"
              variant="outline"
              onClick={() => setStatusActionTarget({ release: row, nextStatus: 'PUBLISHED' })}
            >
              <IconCheck className="size-3.5" stroke={1.8} />
              启用发布
            </Button>
          ) : null}
        </div>
      ),
    },
  ];

  const mobileColumns: DataTableColumn<MobileAppReleaseVO>[] = [
    {
      key: 'versionName',
      title: '平台 / 版本',
      render: (row) => (
        <div className="flex items-center gap-1.5 font-medium text-foreground">
          <Badge tone="info">{row.platform}</Badge>
          <span>v{row.versionName}</span>
          <span className="font-mono text-xs text-muted-foreground">(Build {row.versionCode})</span>
        </div>
      ),
    },
    {
      key: 'forceUpdate',
      title: '升级策略',
      render: (row) => (
        <Badge tone={row.forceUpdate ? 'warning' : 'neutral'}>
          {row.forceUpdate ? '强制更新' : '提示更新'}
        </Badge>
      ),
    },
    {
      key: 'downloadUrl',
      title: '下载地址',
      render: (row) => (
        <span className="block max-w-[260px] truncate font-mono text-xs text-muted-foreground">
          {row.downloadUrl || (row.downloadFileId ? `fileId=${row.downloadFileId}` : '-')}
        </span>
      ),
    },
    {
      key: 'status',
      title: '状态',
      render: (row) => statusBadge(row.status),
    },
    {
      key: 'createTime',
      title: '发布时间',
      render: (row) => <span className="text-xs text-muted-foreground">{row.createTime || '-'}</span>,
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="客户端发布治理"
        subtitle="私有化托管 Windows 桌面客户端与移动 App 安装包，支持版本校验、强制更新与全员一键连服下发"
        badge={<Badge tone="info">私有化零公网托管</Badge>}
        actions={
          <div className="flex items-center gap-2">
            <Button
              variant="outline"
              size="sm"
              onClick={() => {
                void desktopReleasesQuery.refetch();
                void mobileReleasesQuery.refetch();
              }}
            >
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            {canManageDesktop && activeTab === 'desktop' ? (
              <Button
                size="sm"
                onClick={() => {
                  resetDesktopForm();
                  setCreateOpen(true);
                }}
              >
                <IconPlus className="size-3.5" stroke={1.9} />
                发布 Windows 新版本
              </Button>
            ) : null}
            {canManageMobile && activeTab === 'mobile' ? (
              <Button size="sm" onClick={() => setMobileCreateOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.9} />
                发布移动 App 版本
              </Button>
            ) : null}
          </div>
        }
      />

      <div className="flex-1 space-y-4 overflow-y-auto p-4">
        <div className="grid grid-cols-1 gap-3 md:grid-cols-3">
          <Card>
            <CardContent className="flex items-center justify-between py-3">
              <div>
                <div className="text-xs text-muted-foreground">当前生效 Windows 桌面版</div>
                <div className="mt-0.5 text-base font-semibold text-foreground">
                  {latestPublishedDesktop
                    ? `v${latestPublishedDesktop.versionName}（Build ${latestPublishedDesktop.versionCode}）`
                    : '尚未发布'}
                </div>
              </div>
              <IconDeviceDesktop className="size-5 text-primary" stroke={1.75} />
            </CardContent>
          </Card>
          <Card>
            <CardContent className="flex items-center justify-between py-3">
              <div>
                <div className="text-xs text-muted-foreground">当前升级管控模式</div>
                <div className="mt-1">
                  {latestPublishedDesktop ? (
                    <Badge tone={latestPublishedDesktop.forceUpdate ? 'warning' : 'success'} dot>
                      {latestPublishedDesktop.forceUpdate
                        ? `强制更新（最低兼容 Build ${latestPublishedDesktop.minSupportedVersionCode}）`
                        : `提示更新（低于 Build ${latestPublishedDesktop.minSupportedVersionCode} 强制）`}
                    </Badge>
                  ) : (
                    <Badge tone="neutral">未配置</Badge>
                  )}
                </div>
              </div>
              <IconShieldCheck className="size-5 text-emerald-600" stroke={1.75} />
            </CardContent>
          </Card>
          <Card>
            <CardContent className="flex items-center justify-between py-3">
              <div>
                <div className="text-xs text-muted-foreground">历史发布总数</div>
                <div className="mt-0.5 text-base font-semibold tabular-nums text-foreground">
                  {desktopRows.length} 个 Windows 版本
                </div>
              </div>
              <IconCloudDownload className="size-5 text-sky-600" stroke={1.75} />
            </CardContent>
          </Card>
        </div>

        <Tabs value={activeTab} onValueChange={(val) => setActiveTab(String(val))}>
          <TabsList variant="tray">
            <TabsTrigger value="desktop">
              <IconDeviceDesktop className="mr-1.5 size-3.5" stroke={1.75} />
              Windows 桌面客户端
            </TabsTrigger>
            <TabsTrigger value="mobile">
              <IconDeviceMobile className="mr-1.5 size-3.5" stroke={1.75} />
              移动 App 版本
            </TabsTrigger>
            <TabsTrigger value="onboarding">
              <IconQrcode className="mr-1.5 size-3.5" stroke={1.75} />
              一键入网连服下发
            </TabsTrigger>
          </TabsList>

          <TabsContent value="desktop" className="space-y-3">
            <div className="flex flex-wrap items-center gap-2">
              {(['', 'PUBLISHED', 'DRAFT', 'DISABLED'] as const).map((st) => (
                <Button
                  key={st || 'ALL'}
                  size="xs"
                  variant={statusFilter === st ? 'default' : 'outline'}
                  onClick={() => setStatusFilter(st)}
                >
                  {st === '' ? '全部状态' : st === 'PUBLISHED' ? '已发布' : st === 'DRAFT' ? '草稿' : '已停用/撤回'}
                </Button>
              ))}
            </div>

            <DataTablePro
              columns={desktopColumns}
              data={desktopRows}
              rowKey={(row) => row.releaseId}
              loading={desktopReleasesQuery.isLoading}
              emptyTitle="尚未发布 Windows 客户端版本"
              emptyDescription="点击右上角「发布 Windows 新版本」上传 .msi 或 .exe 安装包，支持提示更新与强制更新双模式"
            />
          </TabsContent>

          <TabsContent value="mobile">
            <DataTablePro
              columns={mobileColumns}
              data={mobileReleasesQuery.data ?? []}
              rowKey={(row) => row.releaseId}
              loading={mobileReleasesQuery.isLoading}
              emptyTitle="暂无移动 App 发布记录"
              emptyDescription="在此统一维护 Android / iOS 独立私有化移动客户端版本"
            />
          </TabsContent>

          <TabsContent value="onboarding">
            <Card>
              <CardHeader>
                <CardTitle className="text-sm">员工客户端一键接入配置下发</CardTitle>
                <CardDescription>
                  生成 Windows 客户端一键连接深链（cloudflow://connect）及移动端扫码二维码，发至企业群即可完成全员入网（客户端点击时强制弹出确认框防钓鱼）
                </CardDescription>
              </CardHeader>
              <CardContent className="grid grid-cols-1 gap-5 lg:grid-cols-[minmax(0,1fr)_260px]">
                <div className="space-y-3 text-xs">
                  <div className="space-y-1">
                    <label className="font-medium text-muted-foreground">私有化网关 API 地址 *</label>
                    <Input
                      value={connectApiUrl}
                      onChange={(e) => setConnectApiUrl(e.target.value)}
                      placeholder="https://oa.company.com"
                    />
                  </div>
                  <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                    <div className="space-y-1">
                      <label className="font-medium text-muted-foreground">默认企业编码（可选）</label>
                      <Input
                        value={connectTenantCode}
                        onChange={(e) => setConnectTenantCode(e.target.value)}
                        placeholder={user?.tenantId ? `如 xinyuan` : '如 company'}
                      />
                    </div>
                    <div className="space-y-1">
                      <label className="font-medium text-muted-foreground">服务器显示名称</label>
                      <Input
                        value={connectServerName}
                        onChange={(e) => setConnectServerName(e.target.value)}
                        placeholder="企业生产环境"
                      />
                    </div>
                  </div>
                  <div className="space-y-1">
                    <label className="font-medium text-muted-foreground">Windows 一键连接深链</label>
                    <div className="flex items-center gap-2">
                      <Input value={connectDeepLink} readOnly className="font-mono text-[11.5px]" />
                      <Button
                        type="button"
                        size="xs"
                        disabled={!connectDeepLink}
                        onClick={() => {
                          void copyToClipboard(connectDeepLink).then((ok) => {
                            if (ok) toast.success('已复制 Windows 一键连服深链');
                          });
                        }}
                      >
                        <IconCopy className="size-3.5" stroke={1.75} />
                        复制链接
                      </Button>
                    </div>
                  </div>
                </div>

                <div className="flex flex-col items-center justify-center rounded-[8px] border border-border bg-muted/30 p-3">
                  {qrDataUrl ? (
                    <img src={qrDataUrl} alt="企业私有服务器入网二维码" className="size-[164px] rounded bg-white p-1" />
                  ) : (
                    <div className="text-center text-xs text-muted-foreground">填写地址后生成二维码</div>
                  )}
                  <span className="mt-2 text-[11px] text-muted-foreground">移动端扫码配置服务器</span>
                </div>
              </CardContent>
            </Card>
          </TabsContent>
        </Tabs>
      </div>

      {/* 发布 Windows 桌面端新版本弹窗 */}
      <Dialog open={createOpen} onOpenChange={(open) => !createDesktopMutation.isPending && setCreateOpen(open)}>
        <DialogContent className="max-w-xl">
          <DialogHeader>
            <DialogTitle>发布 Windows 桌面客户端新版本</DialogTitle>
            <DialogDescription>
              上传 .msi 或 .exe 安装包（最大 200 MiB），服务端自动校验文件头魔数并锁定 SHA-256 指纹。
            </DialogDescription>
          </DialogHeader>

          <div className="max-h-[68vh] space-y-3 overflow-y-auto py-1 text-xs">
            <div className="rounded-[8px] border border-dashed border-border bg-muted/30 p-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <div className="font-medium text-foreground">
                    {uploadedInfo ? `已上传：${uploadedInfo.fileName}` : '上传 Windows 安装包（.msi / .exe）'}
                  </div>
                  <div className="text-[11px] text-muted-foreground">
                    {uploadedInfo
                      ? `${uploadedInfo.installerType} · ${formatBytes(uploadedInfo.fileSizeBytes)} · SHA-256: ${uploadedInfo.packageSha256.slice(0, 20)}…`
                      : '将托管至客户自有服务器私有目录，支持零公网自动更新'}
                  </div>
                </div>
                <label className="inline-flex cursor-pointer items-center gap-1.5 rounded-[6px] border border-border bg-card px-2.5 py-1.5 text-xs font-medium text-foreground transition-colors hover:bg-muted">
                  <IconUpload className="size-3.5" stroke={1.8} />
                  <span>{uploading ? '上传校验中…' : uploadedInfo ? '重新选择文件' : '选择安装包'}</span>
                  <input
                    type="file"
                    accept=".msi,.exe"
                    className="hidden"
                    disabled={uploading}
                    onChange={(e) => void handleFileChange(e)}
                  />
                </label>
              </div>
              {uploading ? (
                <div className="mt-2.5">
                  <Progress value={uploadPercent} size="sm" showLabel label="正在流式上传并计算 SHA-256…" />
                </div>
              ) : null}
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">展示版本号 *</label>
                <Input value={versionName} onChange={(e) => setVersionName(e.target.value)} placeholder="如 2.0.1" />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">递增整数版本号 *</label>
                <Input
                  type="number"
                  min={1}
                  value={versionCode}
                  onChange={(e) => setVersionCode(e.target.value)}
                  placeholder="如 201"
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">安装包类型</label>
                <div className="flex gap-1.5">
                  {(['MSI', 'NSIS'] as const).map((t) => (
                    <Button
                      key={t}
                      type="button"
                      size="xs"
                      className="flex-1"
                      variant={installerType === t ? 'default' : 'outline'}
                      disabled={Boolean(uploadedInfo)}
                      onClick={() => setInstallerType(t)}
                    >
                      {t}
                    </Button>
                  ))}
                </div>
              </div>
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div className="flex items-center justify-between rounded-[6px] border border-border px-3 py-2">
                <div>
                  <div className="font-medium text-foreground">设为强制更新</div>
                  <div className="text-[11px] text-muted-foreground">开启后旧版客户端必须升级才能继续办公</div>
                </div>
                <Switch checked={forceUpdate} onCheckedChange={setForceUpdate} />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">最低兼容整数版本号</label>
                <Input
                  type="number"
                  min={1}
                  value={minSupportedCode}
                  onChange={(e) => setMinSupportedCode(e.target.value)}
                  placeholder="低于此版本自动强制更新"
                />
              </div>
            </div>

            {!uploadedInfo ? (
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div className="space-y-1">
                  <label className="font-medium text-muted-foreground">可选：内网静态镜像 URL</label>
                  <Input
                    value={downloadUrl}
                    onChange={(e) => setDownloadUrl(e.target.value)}
                    placeholder="https://files.company.local/cloudflow.msi"
                  />
                </div>
                <div className="space-y-1">
                  <label className="font-medium text-muted-foreground">安装包 SHA-256（外链必填）</label>
                  <Input
                    value={manualSha256}
                    onChange={(e) => setManualSha256(e.target.value)}
                    placeholder="64 位十六进制 SHA-256"
                    className="font-mono"
                  />
                </div>
              </div>
            ) : null}

            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">版本更新说明</label>
              <Textarea
                rows={3}
                value={releaseNotes}
                onChange={(e) => setReleaseNotes(e.target.value)}
                placeholder="填写本次新增能力与修复内容，将直接展示在员工客户端更新弹窗中…"
              />
            </div>

            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">可选：Minisign 数字签名文本</label>
              <Textarea
                rows={2}
                value={updaterSignature}
                onChange={(e) => setUpdaterSignature(e.target.value)}
                placeholder="若构建机已启用 Minisign 私钥签名，粘贴 .sig 内容"
                className="font-mono text-[11px]"
              />
            </div>

            <div className="flex flex-wrap items-center justify-between gap-3 rounded-[6px] border border-border px-3 py-2">
              <div className="flex items-center gap-2">
                <span className="font-medium text-foreground">初始状态：</span>
                {(['PUBLISHED', 'DRAFT'] as const).map((st) => (
                  <Button
                    key={st}
                    type="button"
                    size="xs"
                    variant={publishStatus === st ? 'default' : 'outline'}
                    onClick={() => setPublishStatus(st)}
                  >
                    {st === 'PUBLISHED' ? '立即发布推送' : '存为草稿'}
                  </Button>
                ))}
              </div>
              <div className="flex items-center gap-2">
                <span className="text-muted-foreground">平台全局生效</span>
                <Switch checked={platformGlobal} onCheckedChange={setPlatformGlobal} />
              </div>
            </div>

            {forceUpdate ? (
              <Alert variant="warning">
                <AlertDescription className="flex items-center gap-1.5">
                  <IconAlertTriangle className="size-4 shrink-0" stroke={1.8} />
                  <span>强制更新发布后，所有旧版客户端下次检查时将进入强制升级界面，请确认安装包已实测可用。</span>
                </AlertDescription>
              </Alert>
            ) : null}
          </div>

          <DialogFooter>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={createDesktopMutation.isPending}
              onClick={() => setCreateOpen(false)}
            >
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={uploading || createDesktopMutation.isPending}
              onClick={() => createDesktopMutation.mutate()}
            >
              {createDesktopMutation.isPending ? '正在发布…' : publishStatus === 'PUBLISHED' ? '确认发布版本' : '保存草稿'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 停用撤回 / 启用发布高危二次确认弹窗 */}
      <ConfirmAlertDialog
        open={Boolean(statusActionTarget)}
        onOpenChange={(open) => {
          if (!open) setStatusActionTarget(null);
        }}
        title={
          statusActionTarget?.nextStatus === 'DISABLED'
            ? `确认紧急停用撤回 v${statusActionTarget.release.versionName}`
            : `确认启用发布 v${statusActionTarget?.release.versionName ?? ''}`
        }
        description={
          statusActionTarget?.nextStatus === 'DISABLED'
            ? '停用后所有尚未升级的 Windows 客户端将立即停止推送此版本，强制门槛自动回退至上一可用发布记录。'
            : '启用后客户端将在下次检查更新时拉取并推送该版本，请确认安装包指纹与更新日志无误。'
        }
        destructive={statusActionTarget?.nextStatus === 'DISABLED'}
        requireReason={statusActionTarget?.nextStatus === 'DISABLED'}
        reasonLabel="撤回原因（写入高危审计日志）"
        confirmLabel={statusActionTarget?.nextStatus === 'DISABLED' ? '确认紧急停用' : '确认启用发布'}
        loading={updateStatusMutation.isPending}
        onConfirm={(reason) => {
          if (!statusActionTarget) return;
          updateStatusMutation.mutate({
            releaseId: statusActionTarget.release.releaseId,
            status: statusActionTarget.nextStatus,
            version: statusActionTarget.release.version,
            reason,
          });
        }}
      />

      {/* 移动 App 新版本发布弹窗 */}
      <Dialog open={mobileCreateOpen} onOpenChange={setMobileCreateOpen}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>发布移动 App 新版本</DialogTitle>
            <DialogDescription>面向私有化 Android / iOS 独立客户端下发版本更新记录。</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 py-1 text-xs">
            <div className="flex gap-2">
              {(['ANDROID', 'IOS'] as const).map((plat) => (
                <Button
                  key={plat}
                  type="button"
                  size="xs"
                  className="flex-1"
                  variant={mobilePlatform === plat ? 'default' : 'outline'}
                  onClick={() => setMobilePlatform(plat)}
                >
                  {plat}
                </Button>
              ))}
            </div>
            <div className="grid grid-cols-2 gap-2">
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">展示版本号 *</label>
                <Input value={mobileVersionName} onChange={(e) => setMobileVersionName(e.target.value)} />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">整数版本号 *</label>
                <Input type="number" value={mobileVersionCode} onChange={(e) => setMobileVersionCode(e.target.value)} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">下载地址 *</label>
              <Input value={mobileDownloadUrl} onChange={(e) => setMobileDownloadUrl(e.target.value)} placeholder="https://..." />
            </div>
            <div className="flex items-center justify-between rounded-[6px] border border-border px-3 py-2">
              <span className="font-medium text-foreground">强制升级</span>
              <Switch checked={mobileForce} onCheckedChange={setMobileForce} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">更新说明</label>
              <Textarea rows={2} value={mobileNotes} onChange={(e) => setMobileNotes(e.target.value)} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setMobileCreateOpen(false)}>取消</Button>
            <Button size="sm" disabled={createMobileMutation.isPending} onClick={() => createMobileMutation.mutate()}>
              确认发布
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
