import React, { useEffect, useRef, useState } from 'react';
import { useLocation, useNavigate, useParams } from 'react-router-dom';
import {
  IconBook,
  IconFileText,
  IconLifebuoy,
  IconLogout,
  IconReceipt,
  IconShieldCheck,
} from '@tabler/icons-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Alert, AlertDescription } from '@/components/ui/alert';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { portal, type PortalSession } from '@/services/portal';

export default function PortalPage({ mode }: { mode: 'login' | 'activate' | 'session' }) {
  const { tenantCode = '' } = useParams();
  const navigate = useNavigate();
  const location = useLocation();
  const validTenant = /^[A-Za-z0-9][A-Za-z0-9_-]{0,49}$/.test(tenantCode);
  const [activationToken] = useState(() => new URLSearchParams(window.location.hash.slice(1)).get('token') || '');
  const [account, setAccount] = useState('');
  const [password, setPassword] = useState('');
  const [confirmation, setConfirmation] = useState('');
  const [profile, setProfile] = useState<PortalSession>();
  const [available, setAvailable] = useState(false);
  const [availabilityError, setAvailabilityError] = useState('');
  const [checking, setChecking] = useState(true);
  const [revision, setRevision] = useState(0);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [activated, setActivated] = useState(false);
  const [discard, setDiscard] = useState(false);
  const lock = useRef(false);

  const title = mode === 'activate' ? '激活客户账号' : mode === 'session' ? '客户服务门户' : '登录客户门户';
  const loginPath = `/portal/${encodeURIComponent(tenantCode)}/login`;

  useEffect(() => {
    if (window.location.hash) {
      window.history.replaceState(window.history.state, '', `${window.location.pathname}${window.location.search}`);
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    setChecking(true);
    setAvailable(false);
    setAvailabilityError('');
    setProfile(undefined);
    setError('');
    if (!validTenant) {
      setAvailabilityError('企业代码无效，请使用邀请邮件中的地址');
      setChecking(false);
      return;
    }
    const load = async () => {
      try {
        const boot = await portal.bootstrap(tenantCode, controller.signal);
        if (controller.signal.aborted) return;
        if (mode === 'session') {
          if (!boot.authenticated || !boot.session) {
            void navigate(loginPath, { replace: true, state: { message: '门户登录状态已失效，请重新登录。' } });
            return;
          }
          setProfile(boot.session);
        }
        setAvailable(true);
      } catch (failure) {
        if (controller.signal.aborted) return;
        setAvailabilityError(failure instanceof Error ? failure.message : '客户门户暂不可用');
      } finally {
        if (!controller.signal.aborted) setChecking(false);
      }
    };
    void load();
    return () => controller.abort();
  }, [tenantCode, mode, revision, validTenant, loginPath, navigate]);

  useEffect(() => {
    if (!password || activated) return;
    const protect = (event: BeforeUnloadEvent) => {
      event.preventDefault();
      event.returnValue = '';
    };
    window.addEventListener('beforeunload', protect);
    return () => window.removeEventListener('beforeunload', protect);
  }, [password, activated]);

  const submit = async (event: React.FormEvent) => {
    event.preventDefault();
    if (lock.current || !available) return;
    setError('');
    if (
      mode === 'activate' &&
      (password !== confirmation || [...password].length < 12 || [...password].length > 64 || new TextEncoder().encode(password).length > 72)
    ) {
      setError(password !== confirmation ? '两次输入的密码不一致' : '密码须为12—64字符，UTF-8编码不超过72字节');
      return;
    }
    lock.current = true;
    setBusy(true);
    try {
      if (mode === 'activate') {
        await portal.activate(tenantCode, activationToken, password);
        setActivated(true);
      } else {
        await portal.login(tenantCode, account.trim(), password);
        void navigate(`/portal/${encodeURIComponent(tenantCode)}`, { replace: true });
      }
      setPassword('');
      setConfirmation('');
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : '请求未成功，输入已保留');
    } finally {
      lock.current = false;
      setBusy(false);
    }
  };

  const logout = async () => {
    if (lock.current) return;
    lock.current = true;
    setBusy(true);
    let message = '已退出客户门户。';
    try {
      await portal.logout(tenantCode);
    } catch {
      message = '本页已退出；服务器会话注销未确认，原会话将按有效期失效。';
    } finally {
      lock.current = false;
      setBusy(false);
      void navigate(loginPath, { replace: true, state: { message } });
    }
  };

  const stateMessage = typeof location.state?.message === 'string' ? location.state.message : '';
  const liveInvitation = /^[A-Za-z0-9_-]{43}$/.test(activationToken);

  return (
    <main className="min-h-screen bg-muted/30 px-4 py-10 flex items-center justify-center">
      <Card className="w-full max-w-md border-border shadow-sm">
        <CardHeader className="space-y-2">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-[10px] bg-primary/10 text-primary">
              <IconShieldCheck className="h-5 w-5" />
            </div>
            <div>
              <p className="text-xs text-muted-foreground">CloudFlow Pro · 客户服务</p>
              <CardTitle className="text-lg">{title}</CardTitle>
            </div>
          </div>
          <CardDescription>客户账号仅通过联系人邀请开通，与内部员工账号完全隔离。</CardDescription>
        </CardHeader>

        <CardContent className="space-y-4">
          {checking && <p role="status" className="text-sm text-muted-foreground">正在确认门户状态…</p>}

          {availabilityError && (
            <Alert variant="error">
              <AlertDescription className="space-y-2">
                <p>{availabilityError}</p>
                <Button size="sm" variant="outline" disabled={checking || busy} onClick={() => setRevision((v) => v + 1)}>
                  重新检查
                </Button>
              </AlertDescription>
            </Alert>
          )}

          {stateMessage && (
            <Alert variant="info">
              <AlertDescription>{stateMessage}</AlertDescription>
            </Alert>
          )}

          {mode === 'session' ? (
            profile && (
              <div className="space-y-5">
                <dl className="grid grid-cols-1 gap-2.5 rounded-[8px] border border-border bg-muted/30 p-3.5 text-sm">
                  <div className="flex justify-between gap-2">
                    <dt className="text-muted-foreground">所属客户</dt>
                    <dd className="font-medium text-foreground text-right">{profile.customerName}</dd>
                  </div>
                  <div className="flex justify-between gap-2">
                    <dt className="text-muted-foreground">联系人</dt>
                    <dd className="text-foreground text-right">{profile.contactName}</dd>
                  </div>
                  <div className="flex justify-between gap-2">
                    <dt className="text-muted-foreground">登录账号</dt>
                    <dd className="font-mono text-xs text-foreground text-right">{profile.loginAccount}</dd>
                  </div>
                </dl>

                <div className="grid grid-cols-2 gap-2.5">
                  <Button
                    className="h-auto flex-col gap-1.5 py-3"
                    onClick={() => void navigate(`/portal/${encodeURIComponent(tenantCode)}/tickets`)}
                  >
                    <IconLifebuoy className="h-5 w-5" />
                    <span>客户工单</span>
                  </Button>
                  <Button
                    variant="outline"
                    className="h-auto flex-col gap-1.5 py-3"
                    onClick={() => void navigate(`/portal/${encodeURIComponent(tenantCode)}/knowledge`)}
                  >
                    <IconBook className="h-5 w-5" />
                    <span>客户知识库</span>
                  </Button>
                  <Button
                    variant="outline"
                    className="h-auto flex-col gap-1.5 py-3"
                    onClick={() => void navigate(`/portal/${encodeURIComponent(tenantCode)}/contracts`)}
                  >
                    <IconFileText className="h-5 w-5" />
                    <span>本公司合同</span>
                  </Button>
                  <Button
                    variant="outline"
                    className="h-auto flex-col gap-1.5 py-3"
                    onClick={() => void navigate(`/portal/${encodeURIComponent(tenantCode)}/finance`)}
                  >
                    <IconReceipt className="h-5 w-5" />
                    <span>财务与票据</span>
                  </Button>
                </div>

                <Button className="w-full" variant="outline" disabled={busy} onClick={() => void logout()}>
                  <IconLogout className="mr-1.5 h-4 w-4" />
                  {busy ? '正在退出…' : '退出客户门户'}
                </Button>
              </div>
            )
          ) : activated ? (
            <div className="space-y-4">
              <Alert variant="success">
                <AlertDescription>账号已激活，请使用邀请中的登录账号和刚设置的密码登录。</AlertDescription>
              </Alert>
              <Button className="w-full" onClick={() => void navigate(loginPath, { replace: true })}>
                前往登录
              </Button>
            </div>
          ) : (
            <form className="space-y-4" onSubmit={(event) => void submit(event)}>
              <div className="space-y-1.5">
                <label className="text-xs font-medium text-muted-foreground">企业代码</label>
                <Input value={tenantCode} readOnly className="bg-muted/40" />
              </div>
              {mode === 'login' && (
                <div className="space-y-1.5">
                  <label className="text-xs font-medium text-muted-foreground">登录账号</label>
                  <Input
                    autoComplete="username"
                    maxLength={100}
                    value={account}
                    disabled={busy}
                    onChange={(event) => setAccount(event.target.value)}
                    required
                  />
                </div>
              )}
              {mode === 'activate' && (
                <p className="text-xs leading-5 text-muted-foreground">
                  密码须包含大写字母、小写字母、数字和符号，12—64字符且UTF-8编码不超过72字节。
                </p>
              )}
              <div className="space-y-1.5">
                <label className="text-xs font-medium text-muted-foreground">
                  {mode === 'activate' ? '设置密码' : '密码'}
                </label>
                <Input
                  type="password"
                  autoComplete={mode === 'activate' ? 'new-password' : 'current-password'}
                  maxLength={128}
                  value={password}
                  disabled={busy}
                  onChange={(event) => setPassword(event.target.value)}
                  required
                />
              </div>
              {mode === 'activate' && (
                <div className="space-y-1.5">
                  <label className="text-xs font-medium text-muted-foreground">确认密码</label>
                  <Input
                    type="password"
                    autoComplete="new-password"
                    maxLength={128}
                    value={confirmation}
                    disabled={busy}
                    onChange={(event) => setConfirmation(event.target.value)}
                    required
                  />
                </div>
              )}
              {mode === 'activate' && !liveInvitation && (
                <Alert variant="warning">
                  <AlertDescription>未取得有效邀请，请重新打开邀请邮件中的链接。</AlertDescription>
                </Alert>
              )}
              {error && (
                <Alert variant="error">
                  <AlertDescription>{error}</AlertDescription>
                </Alert>
              )}
              <Button className="w-full" type="submit" disabled={busy || !available || (mode === 'activate' && !liveInvitation)}>
                {busy ? '正在处理…' : mode === 'activate' ? '设置密码并激活' : '登录'}
              </Button>
              {mode === 'activate' && (
                <Button
                  className="w-full"
                  type="button"
                  variant="outline"
                  disabled={busy}
                  onClick={() => {
                    if (password) setDiscard(true);
                    else void navigate(loginPath);
                  }}
                >
                  前往登录核对
                </Button>
              )}
            </form>
          )}

          <p className="border-t border-border pt-3 text-xs leading-5 text-muted-foreground">
            登录最长有效8小时，连续30分钟无操作后需重新登录。连续5次密码错误锁定15分钟。
          </p>
        </CardContent>
      </Card>

      <Dialog open={discard} onOpenChange={setDiscard}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>离开密码设置页面？</DialogTitle>
            <DialogDescription>当前密码输入将清空；已提交的激活结果可通过登录核对。</DialogDescription>
          </DialogHeader>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDiscard(false)}>继续设置</Button>
            <Button
              onClick={() => {
                setPassword('');
                setConfirmation('');
                setDiscard(false);
                void navigate(loginPath);
              }}
            >
              前往登录
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </main>
  );
}
