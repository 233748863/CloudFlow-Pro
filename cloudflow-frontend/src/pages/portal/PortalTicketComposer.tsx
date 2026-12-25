import { useEffect, useRef, useState } from 'react';
import { useBlocker } from 'react-router-dom';
import { IconDownload, IconPaperclip, IconTrash } from '@tabler/icons-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Alert, AlertDescription } from '@/components/ui/alert';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { portal, PortalError, type PortalFile, type PortalTicket, type PortalTicketRequest } from '@/services/portal';

interface UploadDraft {
  requestKey: string;
  source: File;
  saved?: PortalFile;
  state: 'ready' | 'uncertain' | 'absent' | 'remove-uncertain';
  message?: string;
}

export function PortalTicketComposer({
  tenantCode,
  open,
  onClose,
  onCreated,
}: {
  tenantCode: string;
  open: boolean;
  onClose: () => void;
  onCreated: (ticket: PortalTicket) => void;
}) {
  const [requestKey, setRequestKey] = useState(() => crypto.randomUUID());
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [severity, setSeverity] = useState('P3');
  const [issueType, setIssueType] = useState('GENERAL');
  const [uploads, setUploads] = useState<UploadDraft[]>([]);
  const [attempt, setAttempt] = useState<PortalTicketRequest>();
  const [retryAllowed, setRetryAllowed] = useState(false);
  const [busy, setBusy] = useState('');
  const [error, setError] = useState('');
  const lock = useRef(false);
  const fileInputRef = useRef<HTMLInputElement>(null);

  const dirty = Boolean(title || description || uploads.length || attempt);
  const blocker = useBlocker(
    ({ currentLocation, nextLocation }) =>
      (dirty || Boolean(busy)) &&
      (currentLocation.pathname !== nextLocation.pathname || currentLocation.search !== nextLocation.search),
  );

  useEffect(() => {
    const protect = (event: BeforeUnloadEvent) => {
      if (dirty || busy) {
        event.preventDefault();
        event.returnValue = '';
      }
    };
    window.addEventListener('beforeunload', protect);
    return () => window.removeEventListener('beforeunload', protect);
  }, [dirty, busy]);

  useEffect(() => {
    if (busy && blocker.state === 'blocked') blocker.reset();
  }, [busy, blocker]);

  const run = async (label: string, operation: () => Promise<void>) => {
    if (lock.current) return;
    lock.current = true;
    setBusy(label);
    setError('');
    try {
      await operation();
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : '处理结果未确认，输入仍保留');
    } finally {
      lock.current = false;
      setBusy('');
    }
  };

  const replaceUpload = (key: string, patch: Partial<UploadDraft>) =>
    setUploads((current) => current.map((entry) => (entry.requestKey === key ? { ...entry, ...patch } : entry)));

  const upload = async (entry: UploadDraft) => {
    try {
      replaceUpload(entry.requestKey, {
        saved: await portal.ticketUpload(tenantCode, entry.requestKey, entry.source),
        state: 'ready',
        message: '',
      });
    } catch (failure) {
      replaceUpload(entry.requestKey, {
        state: 'uncertain',
        message: failure instanceof Error ? failure.message : '上传结果未确认',
      });
    }
  };

  const selectFiles = (files: File[]) =>
    void run('正在上传附件…', async () => {
      if (attempt || uploads.length + files.length > 10) {
        throw new Error('最多选择10个附件；提交结果未确认时不能更换附件');
      }
      for (const source of files) {
        const entry: UploadDraft = { requestKey: crypto.randomUUID(), source, state: 'uncertain' };
        setUploads((current) => [...current, entry]);
        await upload(entry);
      }
    });

  const reconcileUpload = (entry: UploadDraft) =>
    void run('正在核对上传结果…', async () => {
      try {
        const saved = await portal.ticketUploaded(tenantCode, entry.requestKey);
        replaceUpload(entry.requestKey, {
          saved,
          state: 'ready',
          message: entry.state === 'remove-uncertain' ? '附件仍存在，可明确重试移除' : '已核对上传结果',
        });
      } catch (failure) {
        if (!(failure instanceof PortalError) || failure.code !== 404) throw failure;
        if (entry.state === 'remove-uncertain') {
          setUploads((current) => current.filter((candidate) => candidate.requestKey !== entry.requestKey));
        } else {
          replaceUpload(entry.requestKey, {
            saved: undefined,
            state: 'absent',
            message: '未查到本次上传，可使用同一文件和标识重试',
          });
        }
      }
    });

  const removeUpload = (entry: UploadDraft) =>
    void run('正在移除暂存附件…', async () => {
      if (attempt) throw new Error('请先核对工单提交结果，再处理附件');
      if (!entry.saved) {
        setUploads((current) => current.filter((candidate) => candidate.requestKey !== entry.requestKey));
        return;
      }
      try {
        await portal.ticketRemoveUpload(tenantCode, entry.saved.fileId);
        setUploads((current) => current.filter((candidate) => candidate.requestKey !== entry.requestKey));
      } catch (failure) {
        replaceUpload(entry.requestKey, { state: 'remove-uncertain', message: '移除结果未确认，请先核对' });
        throw failure;
      }
    });

  const accepted = (ticket: PortalTicket) => {
    setTitle('');
    setDescription('');
    setSeverity('P3');
    setIssueType('GENERAL');
    setUploads([]);
    setAttempt(undefined);
    setRetryAllowed(false);
    setRequestKey(crypto.randomUUID());
    setError('');
    onCreated(ticket);
  };

  const send = (input: PortalTicketRequest) =>
    void run('正在提交工单…', async () => {
      setAttempt(input);
      setRetryAllowed(false);
      try {
        accepted(await portal.ticketCreate(tenantCode, input));
      } catch (failure) {
        if (failure instanceof PortalError && failure.code === 400) setAttempt(undefined);
        throw failure;
      }
    });

  const submit = () => {
    if (attempt || !title.trim() || !description.trim() || uploads.some((entry) => entry.state !== 'ready' || !entry.saved)) {
      return;
    }
    send({
      requestKey,
      title: title.trim(),
      description: description.trim(),
      severity,
      issueType,
      fileIds: uploads.map((entry) => entry.saved!.fileId),
    });
  };

  const reconcile = () =>
    void run('正在核对原提交结果…', async () => {
      if (!attempt) return;
      setRetryAllowed(false);
      try {
        const result = await portal.ticketSubmission(tenantCode, attempt.requestKey);
        const sameFiles =
          result.attachments.map((file) => String(file.fileId)).sort().join(',') ===
          attempt.fileIds.map(String).sort().join(',');
        if (result.title !== attempt.title || result.description !== attempt.description || !sameFiles) {
          throw new Error('原提交内容与本页不一致，请在工单列表核对，勿再次新建');
        }
        accepted(result);
      } catch (failure) {
        if (failure instanceof PortalError && failure.code === 404) {
          setRetryAllowed(true);
          return;
        }
        throw failure;
      }
    });

  const download = (file: PortalFile) =>
    void run('正在下载暂存附件…', async () => {
      const data = await portal.ticketDownload(tenantCode, undefined, file.fileId);
      const url = URL.createObjectURL(data);
      const anchor = document.createElement('a');
      anchor.href = url;
      anchor.download = file.fileName;
      document.body.appendChild(anchor);
      anchor.click();
      anchor.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    });

  return (
    <>
      <Dialog
        open={open}
        onOpenChange={(next) => {
          if (!next && !lock.current) onClose();
        }}
      >
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>提交客户工单</DialogTitle>
            <DialogDescription>
              提交后由客服分派处理；附件仅对本公司门户账号和有权处理此工单的内部人员可见。
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-4">
            {busy && (
              <Alert variant="info">
                <AlertDescription>{busy}</AlertDescription>
              </Alert>
            )}
            {error && (
              <Alert variant="error">
                <AlertDescription>{error}；输入和请求标识仍保留。</AlertDescription>
              </Alert>
            )}
            {attempt && (
              <Alert variant="warning">
                <AlertDescription className="space-y-2">
                  <p>尚未确认工单是否已保存。请先只读核对，不重复新建。</p>
                  <div className="flex flex-wrap gap-2">
                    <Button size="sm" variant="outline" disabled={Boolean(busy)} onClick={reconcile}>
                      核对原提交结果
                    </Button>
                    {retryAllowed && (
                      <Button size="sm" disabled={Boolean(busy)} onClick={() => send(attempt)}>
                        使用原标识重试提交
                      </Button>
                    )}
                  </div>
                </AlertDescription>
              </Alert>
            )}

            <fieldset disabled={Boolean(busy) || Boolean(attempt)} className="space-y-4">
              <div className="space-y-1.5">
                <label className="text-xs font-medium text-muted-foreground">工单标题（最多120字符）</label>
                <Input
                  value={title}
                  onChange={(event) => setTitle(event.target.value)}
                  maxLength={120}
                  placeholder="简要描述问题主题"
                  required
                />
              </div>

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div className="space-y-1.5">
                  <label className="text-xs font-medium text-muted-foreground">紧急程度（SLA 级别）</label>
                  <Select value={severity} onValueChange={setSeverity}>
                    <SelectTrigger>
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="P1">P1 · 严重阻断</SelectItem>
                      <SelectItem value="P2">P2 · 高优先级</SelectItem>
                      <SelectItem value="P3">P3 · 常规支持</SelectItem>
                      <SelectItem value="P4">P4 · 低优先级/咨询</SelectItem>
                    </SelectContent>
                  </Select>
                </div>

                <div className="space-y-1.5">
                  <label className="text-xs font-medium text-muted-foreground">问题分类</label>
                  <Select value={issueType} onValueChange={setIssueType}>
                    <SelectTrigger>
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="GENERAL">常规支持</SelectItem>
                      <SelectItem value="INCIDENT">系统故障</SelectItem>
                      <SelectItem value="BILLING">账单与发票</SelectItem>
                      <SelectItem value="FEATURE">需求与变更</SelectItem>
                      <SelectItem value="ACCOUNT">账号与权限</SelectItem>
                    </SelectContent>
                  </Select>
                </div>
              </div>

              <div className="space-y-1.5">
                <label className="text-xs font-medium text-muted-foreground">问题描述（最多1000字符）</label>
                <Textarea
                  value={description}
                  onChange={(event) => setDescription(event.target.value)}
                  maxLength={1000}
                  rows={5}
                  placeholder="请补充复现步骤、影响范围或期望时间"
                  required
                />
              </div>

              <div className="space-y-2">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-medium text-muted-foreground">私有附件（{uploads.length}/10）</span>
                  <Button
                    type="button"
                    size="sm"
                    variant="outline"
                    disabled={uploads.length >= 10}
                    onClick={() => fileInputRef.current?.click()}
                  >
                    <IconPaperclip className="mr-1.5 h-3.5 w-3.5" />
                    选择文件
                  </Button>
                  <input
                    ref={fileInputRef}
                    type="file"
                    multiple
                    className="hidden"
                    onChange={(event) => {
                      const files = Array.from(event.target.files || []) as File[];
                      event.target.value = '';
                      if (files.length) selectFiles(files);
                    }}
                  />
                </div>
                {uploads.length > 0 && (
                  <ul className="space-y-2">
                    {uploads.map((entry) => (
                      <li
                        key={entry.requestKey}
                        className="flex flex-wrap items-center justify-between gap-2 rounded-[8px] border border-border bg-muted/20 p-2.5 text-sm"
                      >
                        <div className="min-w-0">
                          <p className="truncate font-medium text-foreground">{entry.source.name}</p>
                          <p className="text-xs text-muted-foreground">
                            {entry.source.size.toLocaleString()} 字节 ·{' '}
                            {entry.state === 'ready' ? '已上传' : entry.state === 'absent' ? '待重试' : '结果待核对'}
                          </p>
                          {entry.message && <p className="text-xs text-muted-foreground">{entry.message}</p>}
                        </div>
                        <div className="flex items-center gap-1.5">
                          {entry.state === 'ready' && entry.saved && (
                            <Button size="sm" variant="ghost" onClick={() => download(entry.saved!)}>
                              <IconDownload className="h-3.5 w-3.5" />
                            </Button>
                          )}
                          {['uncertain', 'remove-uncertain'].includes(entry.state) && (
                            <Button size="sm" variant="outline" onClick={() => reconcileUpload(entry)}>
                              核对
                            </Button>
                          )}
                          {entry.state === 'absent' && (
                            <Button size="sm" variant="outline" onClick={() => void run('正在重试原附件…', () => upload(entry))}>
                              重试
                            </Button>
                          )}
                          {['ready', 'absent'].includes(entry.state) && (
                            <Button size="sm" variant="ghost" onClick={() => removeUpload(entry)}>
                              <IconTrash className="h-3.5 w-3.5" />
                            </Button>
                          )}
                        </div>
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            </fieldset>
          </div>

          <DialogFooter>
            <Button variant="outline" disabled={Boolean(busy)} onClick={onClose}>
              返回列表（保留草稿）
            </Button>
            <Button
              disabled={
                Boolean(busy) ||
                Boolean(attempt) ||
                !title.trim() ||
                !description.trim() ||
                uploads.some((entry) => entry.state !== 'ready' || !entry.saved)
              }
              onClick={submit}
            >
              提交工单
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog
        open={blocker.state === 'blocked' && !busy}
        onOpenChange={(next) => {
          if (!next && blocker.state === 'blocked') blocker.reset();
        }}
      >
        <DialogContent>
          <DialogHeader>
            <DialogTitle>离开客户工单页面？</DialogTitle>
            <DialogDescription>
              本页未提交输入与附件清单将丢失；已上传附件仍为私有。
            </DialogDescription>
          </DialogHeader>
          <DialogFooter>
            <Button variant="outline" onClick={() => blocker.state === 'blocked' && blocker.reset()}>
              保留草稿
            </Button>
            <Button onClick={() => blocker.state === 'blocked' && blocker.proceed()}>确认离开</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </>
  );
}
