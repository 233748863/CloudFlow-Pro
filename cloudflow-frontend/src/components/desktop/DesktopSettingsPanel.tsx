import * as React from 'react';
import {
  IconBell,
  IconBellOff,
  IconCloudDownload,
  IconExternalLink,
  IconKeyboard,
  IconPower,
  IconRefresh,
  IconSend,
  IconServer,
} from '@tabler/icons-react';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { Input } from '@/components/ui/input';
import { Switch } from '@/components/ui/switch';
import { toast } from '@/components/ui/toast';
import {
  DEFAULT_DESKTOP_PREFERENCES,
  DEFAULT_GLOBAL_SHORTCUT,
  dispatchDesktopNotification,
  getAutostartEnabled,
  getDesktopPreferences,
  getDesktopRuntimeInfo,
  getSystemNotificationStatus,
  isDndCurrentlyActive,
  openWindowsNotificationSettings,
  saveDesktopPreferences,
  setAutostartEnabled,
  setDesktopDndMode,
  updateGlobalShortcut,
  type DesktopPreferences,
  type DesktopRuntimeInfo,
  type DndMode,
  type SystemNotificationStatus,
} from '@/services/desktop/desktopBridge';
import { loadDesktopRuntimeConfig } from '@/services/desktopConfig';
import { getErrorMessage } from '@/utils/errorMessage';

const SHORTCUT_PRESETS = [
  { label: 'Alt+Shift+C（默认）', value: 'Alt+Shift+C' },
  { label: 'Ctrl+Alt+C', value: 'Ctrl+Alt+C' },
  { label: 'Alt+Shift+W', value: 'Alt+Shift+W' },
];

const DND_OPTIONS: Array<{ mode: DndMode; label: string }> = [
  { mode: 'OFF', label: '关闭免打扰' },
  { mode: 'ONE_HOUR', label: '静音 1 小时' },
  { mode: 'TODAY', label: '今日静音' },
  { mode: 'MANUAL', label: '长期静音' },
];

function formatKeyEventToShortcut(event: React.KeyboardEvent<HTMLInputElement>): string | null {
  const parts: string[] = [];
  if (event.ctrlKey) parts.push('Ctrl');
  if (event.altKey) parts.push('Alt');
  if (event.shiftKey) parts.push('Shift');

  const key = event.key;
  if (['Control', 'Alt', 'Shift', 'Meta'].includes(key)) {
    return null;
  }
  if (parts.length === 0) {
    return null;
  }
  if (/^[a-zA-Z0-9]$/.test(key)) {
    parts.push(key.toUpperCase());
    return parts.join('+');
  }
  if (/^F([1-9]|1[0-2])$/.test(key)) {
    parts.push(key);
    return parts.join('+');
  }
  return null;
}

export const DesktopSettingsPanel: React.FC = () => {
  const [loading, setLoading] = React.useState(true);
  const [prefs, setPrefs] = React.useState<DesktopPreferences>(DEFAULT_DESKTOP_PREFERENCES);
  const [autostart, setAutostart] = React.useState(false);
  const [shortcutDraft, setShortcutDraft] = React.useState(DEFAULT_GLOBAL_SHORTCUT);
  const [savingShortcut, setSavingShortcut] = React.useState(false);
  const [runtimeInfo, setRuntimeInfo] = React.useState<DesktopRuntimeInfo | null>(null);
  const [serverUrl, setServerUrl] = React.useState('');
  const [osNotifyStatus, setOsNotifyStatus] = React.useState<SystemNotificationStatus | null>(null);

  const refreshOsNotifyStatus = React.useCallback(async () => {
    const status = await getSystemNotificationStatus();
    setOsNotifyStatus(status);
  }, []);

  React.useEffect(() => {
    let active = true;
    void Promise.all([
      getDesktopPreferences(),
      getAutostartEnabled(),
      getDesktopRuntimeInfo(),
      loadDesktopRuntimeConfig(),
      getSystemNotificationStatus(),
    ]).then(([loadedPrefs, autoEnabled, info, cfg, sysNotify]) => {
      if (!active) return;
      setPrefs(loadedPrefs);
      setShortcutDraft(loadedPrefs.globalShortcut);
      setAutostart(autoEnabled);
      setRuntimeInfo(info);
      setServerUrl(cfg.apiBaseUrl);
      setOsNotifyStatus(sysNotify);
      setLoading(false);
    });

    const handlePrefsEvent = (event: Event) => {
      const custom = event as CustomEvent<DesktopPreferences>;
      if (custom.detail) {
        setPrefs(custom.detail);
        setShortcutDraft(custom.detail.globalShortcut);
      }
    };
    window.addEventListener('cloudflow:desktop-prefs-updated', handlePrefsEvent);
    return () => {
      active = false;
      window.removeEventListener('cloudflow:desktop-prefs-updated', handlePrefsEvent);
    };
  }, []);

  const persistPrefs = async (patch: Partial<DesktopPreferences>, successMsg?: string) => {
    const next: DesktopPreferences = { ...prefs, ...patch };
    setPrefs(next);
    try {
      const saved = await saveDesktopPreferences(next);
      setPrefs(saved);
      if (successMsg) toast.success(successMsg);
    } catch (err) {
      toast.error(getErrorMessage(err, '保存桌面端设置失败'));
    }
  };

  const handleToggleAutostart = async (checked: boolean) => {
    try {
      const actual = await setAutostartEnabled(checked);
      setAutostart(actual);
      toast.success(actual ? '已开启 Windows 当前用户开机自启' : '已关闭开机自启');
    } catch (err) {
      toast.error(getErrorMessage(err, '修改开机自启设置失败'));
    }
  };

  const handleApplyShortcut = async (nextShortcut: string) => {
    setSavingShortcut(true);
    try {
      const saved = await updateGlobalShortcut(nextShortcut);
      setPrefs(saved);
      setShortcutDraft(saved.globalShortcut);
      toast.success(saved.globalShortcut ? `全局热键已更新为 ${saved.globalShortcut}` : '已关闭全局唤起热键');
    } catch (err) {
      toast.error(getErrorMessage(err, '注册全局快捷键失败'));
    } finally {
      setSavingShortcut(false);
    }
  };

  const handleSetDnd = async (mode: DndMode) => {
    try {
      const saved = await setDesktopDndMode(mode);
      setPrefs(saved);
      toast.success(mode === 'OFF' ? '已恢复桌面原生提醒' : '已切换免打扰状态（系统托盘已同步）');
    } catch (err) {
      toast.error(getErrorMessage(err, '切换免打扰模式失败'));
    }
  };

  const handleSendTestNotification = async () => {
    try {
      const result = await dispatchDesktopNotification({
        title: 'CloudFlow Pro 桌面提醒测试',
        body: '您有一条新的审批待办，点击通知卡片可直达工作台。',
        route: '/workflow/tasks',
        category: 'APPROVAL',
        urgent: true,
        force: true,
      });
      await refreshOsNotifyStatus();
      if (!result.dispatched) {
        if (result.reason === 'os_notifications_disabled') {
          toast.warning('当前 Windows 系统已关闭「应用通知」总开关，请先点击上方按钮开启系统通知');
        } else if (result.reason === 'os_app_notifications_disabled') {
          toast.warning('当前 Windows 已禁用 CloudFlow Pro 通知权限，请在系统通知设置中允许');
        } else {
          toast.info(`通知未发送（状态：${result.reason}）`);
        }
        return;
      }
      toast.success('已向 Windows 通知中心发送测试提醒');
    } catch (err) {
      toast.error(getErrorMessage(err, '发送测试通知失败'));
    }
  };

  const handleOpenOsNotificationSettings = async () => {
    try {
      await openWindowsNotificationSettings();
    } catch (err) {
      toast.error(getErrorMessage(err, '无法打开 Windows 系统通知设置'));
    }
  };

  const dndActive = isDndCurrentlyActive(prefs);
  const osBlocked = osNotifyStatus !== null && (!osNotifyStatus.osToastEnabled || !osNotifyStatus.appToastEnabled);

  return (
    <div className="grid w-full grid-cols-1 items-stretch gap-4 lg:grid-cols-2">
      <Card className="h-full">
        <CardHeader className="flex-col items-start gap-1">
          <CardTitle className="flex items-center gap-2 text-sm">
            <IconBell className="size-4 text-primary" stroke={1.8} />
            <span>Windows 原生强提醒与免打扰</span>
          </CardTitle>
          <CardDescription>
            窗口最小化、隐藏至托盘或后台办公时弹出系统通知，前台聚焦时自动防重影
          </CardDescription>
        </CardHeader>
        <CardContent className="flex flex-1 flex-col justify-between space-y-3 text-xs">
          <div className="space-y-3">
          {osBlocked ? (
            <Alert variant="warning">
              <AlertTitle>Windows 系统通知未开启</AlertTitle>
              <AlertDescription className="space-y-2">
                <div>
                  {!osNotifyStatus?.osToastEnabled
                    ? '检测到当前电脑的 Windows 系统已关闭「获取来自应用和其他发送者的通知」，右下角无法弹出任何桌面通知。'
                    : '检测到 Windows 通知设置中已单独关闭 CloudFlow Pro 的通知权限，请重新打开。'}
                </div>
                <div className="flex flex-wrap items-center gap-1.5">
                  <Button type="button" size="xs" onClick={() => void handleOpenOsNotificationSettings()}>
                    <IconExternalLink className="size-3.5" stroke={1.75} />
                    打开 Windows 通知设置
                  </Button>
                  <Button type="button" size="xs" variant="outline" onClick={() => void refreshOsNotifyStatus()}>
                    <IconRefresh className="size-3.5" stroke={1.75} />
                    重新检测
                  </Button>
                </div>
              </AlertDescription>
            </Alert>
          ) : null}
          <div className="flex items-center justify-between gap-3 rounded-[6px] border border-border px-3 py-2.5">
            <div>
              <div className="font-medium text-foreground">开启 Windows 系统原生通知</div>
              <div className="text-[11px] text-muted-foreground">隐私保护已启用，弹窗不显示薪资/底价/手机号明文</div>
            </div>
            <Switch
              disabled={loading}
              checked={prefs.notificationsEnabled}
              onCheckedChange={(checked) => void persistPrefs({ notificationsEnabled: checked })}
            />
          </div>

          <div className="space-y-2 rounded-[6px] border border-border p-3">
            <div className="text-[11px] font-medium text-muted-foreground">提醒分类</div>
            <div className="flex items-center justify-between">
              <span className="text-foreground">审批待办、催办与驳回</span>
              <Switch
                disabled={loading || !prefs.notificationsEnabled}
                checked={prefs.notifyApproval}
                onCheckedChange={(checked) => void persistPrefs({ notifyApproval: checked })}
              />
            </div>
            <div className="flex items-center justify-between">
              <span className="text-foreground">CRM 工单指派、SLA 与风险告警</span>
              <Switch
                disabled={loading || !prefs.notificationsEnabled}
                checked={prefs.notifyTicketRisk}
                onCheckedChange={(checked) => void persistPrefs({ notifyTicketRisk: checked })}
              />
            </div>
            <div className="flex items-center justify-between">
              <span className="text-foreground">系统公告与普通站内消息</span>
              <Switch
                disabled={loading || !prefs.notificationsEnabled}
                checked={prefs.notifyAnnouncement}
                onCheckedChange={(checked) => void persistPrefs({ notifyAnnouncement: checked })}
              />
            </div>
            <div className="flex items-center justify-between border-t border-border pt-2">
              <span className="text-foreground">紧急提醒时温和闪烁任务栏图标</span>
              <Switch
                disabled={loading || !prefs.notificationsEnabled}
                checked={prefs.flashTaskbarOnUrgent}
                onCheckedChange={(checked) => void persistPrefs({ flashTaskbarOnUrgent: checked })}
              />
            </div>
          </div>

          <div className="space-y-2 rounded-[6px] border border-border p-3">
            <div className="flex items-center justify-between">
              <span className="flex items-center gap-1.5 font-medium text-foreground">
                <IconBellOff className="size-3.5 text-muted-foreground" stroke={1.8} />
                <span>免打扰模式（与系统托盘同步）</span>
              </span>
              <Badge tone={dndActive ? 'warning' : 'success'} dot>
                {dndActive ? '免打扰生效中' : '正常提醒'}
              </Badge>
            </div>
            <div className="grid grid-cols-2 gap-1.5">
              {DND_OPTIONS.map((opt) => (
                <Button
                  key={opt.mode}
                  type="button"
                  size="xs"
                  variant={prefs.dndMode === opt.mode ? 'default' : 'outline'}
                  disabled={loading}
                  onClick={() => void handleSetDnd(opt.mode)}
                >
                  {opt.label}
                </Button>
              ))}
            </div>
          </div>

          </div>

          <div className="pt-1">
            <Button type="button" variant="outline" size="xs" onClick={() => void handleSendTestNotification()}>
              <IconSend className="size-3.5" stroke={1.75} />
              发送测试系统通知
            </Button>
          </div>
        </CardContent>
      </Card>

      <div className="flex h-full flex-col gap-4">
        <Card className="flex-1">
          <CardHeader className="flex-col items-start gap-1">
            <CardTitle className="flex items-center gap-2 text-sm">
              <IconPower className="size-4 text-primary" stroke={1.8} />
              <span>启动项与全局热键</span>
            </CardTitle>
            <CardDescription>仅写入当前用户级启动项（无需管理员 UAC 弹窗），窗口多屏位置自动容错记忆</CardDescription>
          </CardHeader>
          <CardContent className="space-y-3 text-xs">
            <div className="flex items-center justify-between gap-3 rounded-[6px] border border-border px-3 py-2.5">
              <div>
                <div className="font-medium text-foreground">开机自动启动</div>
                <div className="text-[11px] text-muted-foreground">默认关闭，开启后登录 Windows 自动启动桌面工作台</div>
              </div>
              <Switch
                disabled={loading}
                checked={autostart}
                onCheckedChange={(checked) => void handleToggleAutostart(checked)}
              />
            </div>

            <div className="flex items-center justify-between gap-3 rounded-[6px] border border-border px-3 py-2.5">
              <div>
                <div className="font-medium text-foreground">开机自启时静默缩入系统托盘</div>
                <div className="text-[11px] text-muted-foreground">后台常驻接收审批与工单提醒，不弹窗打断开机</div>
              </div>
              <Switch
                disabled={loading || !autostart}
                checked={prefs.startMinimized}
                onCheckedChange={(checked) =>
                  void persistPrefs({ startMinimized: checked }, '已更新开机静默启动偏好')
                }
              />
            </div>

            <div className="space-y-2 rounded-[6px] border border-border p-3">
              <div className="flex items-center justify-between">
                <span className="flex items-center gap-1.5 font-medium text-foreground">
                  <IconKeyboard className="size-3.5 text-muted-foreground" stroke={1.8} />
                  <span>全局唤起 / 隐藏快捷键</span>
                </span>
                <Badge tone={prefs.globalShortcut ? 'info' : 'neutral'}>
                  {prefs.globalShortcut || '已关闭'}
                </Badge>
              </div>
              <div className="flex items-center gap-2">
                <Input
                  value={shortcutDraft}
                  readOnly
                  placeholder="点击此处后直接按下组合键（如 Alt+Shift+C）"
                  className="h-8 font-mono text-xs"
                  onKeyDown={(event) => {
                    event.preventDefault();
                    const combo = formatKeyEventToShortcut(event);
                    if (combo) setShortcutDraft(combo);
                  }}
                />
                <Button
                  type="button"
                  size="xs"
                  disabled={savingShortcut || shortcutDraft === prefs.globalShortcut}
                  onClick={() => void handleApplyShortcut(shortcutDraft)}
                >
                  应用
                </Button>
                <Button
                  type="button"
                  size="xs"
                  variant="outline"
                  disabled={savingShortcut || !prefs.globalShortcut}
                  onClick={() => void handleApplyShortcut('')}
                >
                  禁用
                </Button>
              </div>
              <div className="flex flex-wrap gap-1.5">
                {SHORTCUT_PRESETS.map((preset) => (
                  <Button
                    key={preset.value}
                    type="button"
                    size="xs"
                    variant="ghost"
                    disabled={savingShortcut}
                    onClick={() => void handleApplyShortcut(preset.value)}
                  >
                    {preset.label}
                  </Button>
                ))}
              </div>
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader className="flex-col items-start gap-1">
            <CardTitle className="flex items-center gap-2 text-sm">
              <IconCloudDownload className="size-4 text-primary" stroke={1.8} />
              <span>客户端版本与私有化更新</span>
            </CardTitle>
            <CardDescription>更新包 100% 由贵司私有服务器托管，启动后 5 秒及每 6 小时自动检测</CardDescription>
          </CardHeader>
          <CardContent className="space-y-3 text-xs">
            <div className="space-y-1.5 rounded-[6px] border border-border bg-muted/40 p-3">
              <div className="flex items-center justify-between">
                <span className="text-muted-foreground">当前版本</span>
                <span className="font-mono font-semibold text-foreground">
                  v{runtimeInfo?.version || '2.0.0'}（Build {runtimeInfo?.versionCode ?? 200} · {runtimeInfo?.arch || 'x64'}）
                </span>
              </div>
              <div className="flex items-center justify-between gap-2">
                <span className="text-muted-foreground">连接私有服务器</span>
                <span className="truncate font-mono text-foreground">{serverUrl || '-'}</span>
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <Button
                type="button"
                size="xs"
                onClick={() => window.dispatchEvent(new CustomEvent('cloudflow:trigger-update-check'))}
              >
                <IconCloudDownload className="size-3.5" stroke={1.8} />
                立即检查更新
              </Button>
              <Button
                type="button"
                size="xs"
                variant="outline"
                onClick={() => window.dispatchEvent(new CustomEvent('cloudflow:open-server-config-ui'))}
              >
                <IconServer className="size-3.5" stroke={1.75} />
                切换企业服务器
              </Button>
            </div>
          </CardContent>
        </Card>
      </div>
    </div>
  );
};
