import * as React from 'react';
import QRCode from 'qrcode';
import {
  IconCheck,
  IconPlugConnected,
  IconQrcode,
  IconServer,
  IconTrash,
  IconWifi,
} from '@tabler/icons-react';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import {
  buildServerQrPayload,
  deleteSavedServerProfile,
  getSavedServerProfiles,
  loadDesktopRuntimeConfig,
  parseServerQrPayload,
  probeServerHealth,
  saveActiveServerProfile,
  type SavedServerProfile,
  type ServerProbeResult,
} from '@/services/desktopConfig';

export interface MobileServerConfigDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  onSaved?: (profile: SavedServerProfile) => void;
}

export function MobileServerConfigDialog({
  open,
  onOpenChange,
  onSaved,
}: MobileServerConfigDialogProps) {
  const [name, setName] = React.useState('');
  const [apiBaseUrl, setApiBaseUrl] = React.useState('');
  const [defaultTenantCode, setDefaultTenantCode] = React.useState('');
  const [qrInput, setQrInput] = React.useState('');
  const [profiles, setProfiles] = React.useState<SavedServerProfile[]>([]);
  const [probing, setProbing] = React.useState(false);
  const [probeResult, setProbeResult] = React.useState<ServerProbeResult | null>(null);
  const [saving, setSaving] = React.useState(false);
  const [qrDataUrl, setQrDataUrl] = React.useState<string>('');

  React.useEffect(() => {
    if (!open) return;
    setProfiles(getSavedServerProfiles());
    setProbeResult(null);
    setQrInput('');
    void loadDesktopRuntimeConfig().then((cfg) => {
      if (cfg.apiBaseUrl && /^https?:\/\//i.test(cfg.apiBaseUrl)) {
        setApiBaseUrl(cfg.apiBaseUrl);
      } else if (typeof window !== 'undefined' && /^https?:$/i.test(window.location.protocol)) {
        setApiBaseUrl(window.location.origin);
      }
      if (cfg.tenantCode) {
        setDefaultTenantCode(cfg.tenantCode);
      }
    });
  }, [open]);

  React.useEffect(() => {
    if (!open || !apiBaseUrl.trim() || !/^https?:\/\//i.test(apiBaseUrl.trim())) {
      setQrDataUrl('');
      return;
    }
    const payload = buildServerQrPayload({
      apiBaseUrl: apiBaseUrl.trim(),
      defaultTenantCode: defaultTenantCode.trim() || undefined,
      name: name.trim() || undefined,
    });
    void QRCode.toDataURL(payload, { width: 148, margin: 1 })
      .then((url) => setQrDataUrl(url))
      .catch(() => setQrDataUrl(''));
  }, [apiBaseUrl, defaultTenantCode, name, open]);

  const handleParseQrText = () => {
    const parsed = parseServerQrPayload(qrInput);
    if (!parsed) {
      toast.warning('未能识别配置串，请粘贴 cloudflow://connect?api=... 或合法服务器地址');
      return;
    }
    setApiBaseUrl(parsed.apiBaseUrl);
    if (parsed.name) setName(parsed.name);
    if (parsed.defaultTenantCode) setDefaultTenantCode(parsed.defaultTenantCode);
    setQrInput('');
    toast.success('已解析企业服务器配置');
  };

  const handleProbe = async () => {
    setProbing(true);
    try {
      const result = await probeServerHealth(apiBaseUrl);
      setProbeResult(result);
    } finally {
      setProbing(false);
    }
  };

  const handleSave = async () => {
    setSaving(true);
    try {
      const saved = await saveActiveServerProfile({
        name,
        apiBaseUrl,
        defaultTenantCode,
      });
      setProfiles(getSavedServerProfiles());
      toast.success(`已切换企业服务器：${saved.name}`);
      onSaved?.(saved);
      onOpenChange(false);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '保存服务器配置失败');
    } finally {
      setSaving(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:w-[560px]">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            <IconServer className="size-4 text-primary" stroke={1.75} />
            私有化企业服务器连接配置
          </DialogTitle>
          <DialogDescription>
            支持连接客户内网或公网独立部署的 CloudFlow Pro 网关，切换服务器时自动清理旧会话与离线缓存。
          </DialogDescription>
        </DialogHeader>

        <div className="min-h-0 flex-1 space-y-4 overflow-y-auto px-5 py-4 text-xs">
          {/* 扫码配置串解析 */}
          <div className="space-y-1.5 rounded-[10px] border border-border bg-muted/25 p-3">
            <div className="flex items-center gap-1.5 font-medium text-foreground">
              <IconQrcode className="size-3.5 text-primary" />
              粘贴管理员下发的扫码配置串
            </div>
            <div className="flex gap-2">
              <Input
                value={qrInput}
                onChange={(e) => setQrInput(e.target.value)}
                placeholder="cloudflow://connect?api=https://oa.company.com&tenant=xinyuan"
                className="h-9 text-xs"
              />
              <Button type="button" variant="outline" size="sm" onClick={handleParseQrText}>
                解析填入
              </Button>
            </div>
          </div>

          {/* 手动录入与连通性探测 */}
          <div className="space-y-3">
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div className="space-y-1">
                <label className="text-muted-foreground">服务器备注名称</label>
                <Input
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="如：集团生产环境"
                  className="h-9 text-xs"
                />
              </div>
              <div className="space-y-1">
                <label className="text-muted-foreground">默认企业编码（可选）</label>
                <Input
                  value={defaultTenantCode}
                  onChange={(e) => setDefaultTenantCode(e.target.value)}
                  placeholder="如：xinyuan"
                  className="h-9 text-xs"
                />
              </div>
            </div>

            <div className="space-y-1">
              <label className="text-muted-foreground">网关服务地址（http:// 或 https://）*</label>
              <div className="flex gap-2">
                <Input
                  value={apiBaseUrl}
                  onChange={(e) => {
                    setApiBaseUrl(e.target.value);
                    setProbeResult(null);
                  }}
                  placeholder="https://oa.example.com 或 http://192.168.1.10:9000"
                  className="h-9 font-mono text-xs"
                />
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  disabled={probing || !apiBaseUrl.trim()}
                  onClick={() => void handleProbe()}
                >
                  <IconWifi className="mr-1 size-3.5" />
                  {probing ? '探测中…' : '测连通'}
                </Button>
              </div>
            </div>

            {probeResult ? (
              <div className="flex items-center justify-between rounded-[8px] border border-border bg-muted/20 px-3 py-2">
                <span className="text-foreground">{probeResult.message}</span>
                <Badge tone={probeResult.reachable ? 'success' : 'danger'}>
                  {probeResult.reachable ? '可达' : '不可达'}
                </Badge>
              </div>
            ) : null}
          </div>

          {/* 历史服务器切换 */}
          {profiles.length > 0 ? (
            <div className="space-y-1.5">
              <div className="font-medium text-muted-foreground">已保存的企业服务器</div>
              <div className="space-y-1.5">
                {profiles.map((item) => (
                  <div
                    key={item.id}
                    className="flex items-center justify-between gap-2 rounded-[8px] border border-border bg-card px-3 py-2"
                  >
                    <button
                      type="button"
                      onClick={() => {
                        setName(item.name);
                        setApiBaseUrl(item.apiBaseUrl);
                        setDefaultTenantCode(item.defaultTenantCode ?? '');
                      }}
                      className="min-w-0 flex-1 cursor-pointer text-left"
                    >
                      <div className="truncate font-medium text-foreground">{item.name}</div>
                      <div className="truncate font-mono text-[11px] text-muted-foreground">
                        {item.apiBaseUrl}
                        {item.defaultTenantCode ? ` · ${item.defaultTenantCode}` : ''}
                      </div>
                    </button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label="删除服务器记录"
                      onClick={() => setProfiles(deleteSavedServerProfile(item.id))}
                    >
                      <IconTrash className="size-3.5 text-muted-foreground" />
                    </Button>
                  </div>
                ))}
              </div>
            </div>
          ) : null}

          {/* 生成二维码供员工手机扫码配置 */}
          {qrDataUrl ? (
            <div className="flex items-center gap-3 rounded-[10px] border border-border bg-muted/20 p-3">
              <img
                src={qrDataUrl}
                alt="企业服务器配置二维码"
                className="size-24 shrink-0 rounded-[8px] border border-border bg-white p-1"
              />
              <div className="space-y-1">
                <div className="font-medium text-foreground">独立 App 扫码接入二维码</div>
                <p className="text-[11px] leading-relaxed text-muted-foreground">
                  管理员可将此二维码发给员工，在独立 App 首次打开时扫码自动填入企业服务器与默认租户编码。
                </p>
              </div>
            </div>
          ) : null}
        </div>

        <DialogFooter>
          <Button type="button" variant="outline" size="sm" onClick={() => onOpenChange(false)}>
            取消
          </Button>
          <Button
            type="button"
            size="sm"
            disabled={saving || !apiBaseUrl.trim()}
            onClick={() => void handleSave()}
          >
            {saving ? <IconPlugConnected className="mr-1.5 size-3.5 animate-pulse" /> : <IconCheck className="mr-1.5 size-3.5" />}
            保存并切换服务器
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
