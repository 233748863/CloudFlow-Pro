import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  IconArrowLeft,
  IconBook,
  IconCheck,
  IconDownload,
  IconLifebuoy,
  IconPlus,
  IconRefresh,
  IconSend,
} from '@tabler/icons-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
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
import { toast } from '@/components/ui/toast';
import {
  portal,
  PortalError,
  type PortalFile,
  type PortalTicket,
  type PortalTicketPage as TicketPage,
} from '@/services/portal';
import { PortalTicketComposer } from './PortalTicketComposer';
import { CRM_SEVERITY_LABELS, labelOf } from '@/lib/enum-labels';

const statuses: Record<string, { label: string; tone: BadgeTone }> = {
  PENDING_ASSIGNMENT: { label: '待分派', tone: 'warning' },
  OPEN: { label: '待处理', tone: 'info' },
  IN_PROGRESS: { label: '处理中', tone: 'info' },
  WAITING_CUSTOMER: { label: '等待客户', tone: 'purple' },
  RESOLVED: { label: '已解决', tone: 'success' },
  CLOSED: { label: '已关闭', tone: 'neutral' },
};

export default function PortalTicketPage() {
  const { tenantCode = '' } = useParams();
  const navigate = useNavigate();
  const [keyword, setKeyword] = useState('');
  const [query, setQuery] = useState('');
  const [status, setStatus] = useState('ALL');
  const [pageNum, setPageNum] = useState(1);
  const [page, setPage] = useState<TicketPage>();
  const [revision, setRevision] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [compose, setCompose] = useState(false);
  const [ticketId, setTicketId] = useState<number>();
  const [detail, setDetail] = useState<PortalTicket>();
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');
  const [downloading, setDownloading] = useState<number>();
  const [replyContent, setReplyContent] = useState('');
  const [actionBusy, setActionBusy] = useState(false);

  const activeDetail = useRef<AbortController | undefined>(undefined);
  const activeDownload = useRef<AbortController | undefined>(undefined);

  const fail = useCallback(
    (failure: unknown) => {
      if (failure instanceof PortalError && failure.code === 401) {
        void navigate(`/portal/${encodeURIComponent(tenantCode)}/login`, {
          replace: true,
          state: { message: '门户登录状态已失效，请重新登录。' },
        });
      }
      return failure instanceof Error ? failure.message : '客户工单暂不可用';
    },
    [navigate, tenantCode],
  );

  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    setError('');
    if (!/^[A-Za-z0-9][A-Za-z0-9_-]{0,49}$/.test(tenantCode)) {
      setError('企业代码无效');
      setLoading(false);
      return;
    }
    void portal
      .ticketList(tenantCode, query, status === 'ALL' ? '' : status, pageNum, controller.signal)
      .then((result) => {
        if (!controller.signal.aborted) setPage(result);
      })
      .catch((failure) => {
        if (!controller.signal.aborted) setError(fail(failure));
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [tenantCode, query, status, pageNum, revision, fail]);

  const refreshDetail = useCallback(async () => {
    if (ticketId === undefined) return;
    activeDetail.current?.abort();
    activeDownload.current?.abort();
    activeDownload.current = undefined;
    setDownloading(undefined);
    const controller = new AbortController();
    activeDetail.current = controller;
    setDetailError('');
    setDetailLoading(true);
    try {
      const result = await portal.ticketDetail(tenantCode, ticketId, controller.signal);
      if (!controller.signal.aborted) setDetail(result);
    } catch (failure) {
      if (!controller.signal.aborted) setDetailError(fail(failure));
    } finally {
      if (!controller.signal.aborted) setDetailLoading(false);
    }
  }, [tenantCode, ticketId, fail]);

  // 零 30s 盲轮询：仅在打开详情或手动刷新时拉取最新状态
  useEffect(() => {
    if (ticketId === undefined) return;
    void refreshDetail();
    return () => {
      activeDetail.current?.abort();
      activeDownload.current?.abort();
      activeDownload.current = undefined;
    };
  }, [ticketId, refreshDetail]);

  const closeDetail = () => {
    activeDetail.current?.abort();
    activeDownload.current?.abort();
    setTicketId(undefined);
    setDetail(undefined);
    setDetailError('');
    setReplyContent('');
  };

  const download = async (file: PortalFile) => {
    if (!detail || activeDownload.current) return;
    const controller = new AbortController();
    activeDownload.current = controller;
    setDownloading(file.fileId);
    setDetailError('');
    try {
      const data = await portal.ticketDownload(tenantCode, detail.ticketId, file.fileId, controller.signal);
      if (controller.signal.aborted) return;
      const url = URL.createObjectURL(data);
      const anchor = document.createElement('a');
      anchor.href = url;
      anchor.download = file.fileName;
      document.body.appendChild(anchor);
      anchor.click();
      anchor.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (failure) {
      if (!controller.signal.aborted) setDetailError(fail(failure));
    } finally {
      if (activeDownload.current === controller) {
        activeDownload.current = undefined;
        setDownloading(undefined);
      }
    }
  };

  const submitReply = async () => {
    if (!detail || !replyContent.trim() || actionBusy) return;
    setActionBusy(true);
    setDetailError('');
    try {
      const updated = await portal.ticketReply(tenantCode, detail.ticketId, replyContent.trim());
      setDetail(updated);
      setReplyContent('');
      setRevision((v) => v + 1);
      toast({ message: '回复已发送至客服', state: 'success' });
    } catch (failure) {
      setDetailError(fail(failure));
    } finally {
      setActionBusy(false);
    }
  };

  const confirmClose = async () => {
    if (!detail || actionBusy) return;
    setActionBusy(true);
    setDetailError('');
    try {
      const updated = await portal.ticketConfirmClose(tenantCode, detail.ticketId);
      setDetail(updated);
      setRevision((v) => v + 1);
      toast({ message: '工单已确认关闭', state: 'success' });
    } catch (failure) {
      setDetailError(fail(failure));
    } finally {
      setActionBusy(false);
    }
  };

  return (
    <main className="min-h-screen bg-muted/30 px-4 py-8">
      <div className="mx-auto max-w-4xl space-y-4">
        <Card>
          <CardHeader className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex items-center gap-3">
              <div className="flex h-10 w-10 items-center justify-center rounded-[10px] bg-primary/10 text-primary">
                <IconLifebuoy className="h-5 w-5" />
              </div>
              <div>
                <p className="text-xs text-muted-foreground">CloudFlow Pro · 客户服务</p>
                <CardTitle className="text-lg">客户工单</CardTitle>
                <CardDescription>查看本公司工单进度、补充回复或确认关闭已解决工单。</CardDescription>
              </div>
            </div>
            <div className="flex flex-wrap gap-2">
              <Button variant="outline" size="sm" onClick={() => void navigate(`/portal/${encodeURIComponent(tenantCode)}`)}>
                <IconArrowLeft className="mr-1.5 h-4 w-4" />
                返回门户
              </Button>
              <Button
                variant="outline"
                size="sm"
                onClick={() => void navigate(`/portal/${encodeURIComponent(tenantCode)}/knowledge`)}
              >
                <IconBook className="mr-1.5 h-4 w-4" />
                知识库
              </Button>
              <Button size="sm" onClick={() => setCompose(true)}>
                <IconPlus className="mr-1.5 h-4 w-4" />
                提交新工单
              </Button>
            </div>
          </CardHeader>

          <CardContent className="space-y-4">
            <form
              className="flex flex-wrap items-center gap-2.5"
              onSubmit={(event) => {
                event.preventDefault();
                setQuery(keyword.trim());
                setPageNum(1);
                setRevision((v) => v + 1);
              }}
            >
              <Input
                className="min-w-[200px] flex-1"
                placeholder="搜索工单标题或编号…"
                maxLength={100}
                value={keyword}
                onChange={(event) => setKeyword(event.target.value)}
              />
              <Select
                value={status}
                onValueChange={(value) => {
                  setStatus(value);
                  setPageNum(1);
                }}
              >
                <SelectTrigger className="w-[150px]">
                  <SelectValue placeholder="全部状态" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部状态</SelectItem>
                  {Object.entries(statuses).map(([code, meta]) => (
                    <SelectItem key={code} value={code}>
                      {meta.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
              <Button type="submit" variant="outline" disabled={loading}>
                查询
              </Button>
              <Button type="button" variant="ghost" size="icon" disabled={loading} onClick={() => setRevision((v) => v + 1)}>
                <IconRefresh className="h-4 w-4" />
              </Button>
            </form>

            {loading && <p className="text-sm text-muted-foreground">正在读取工单…</p>}
            {error && (
              <Alert variant="error">
                <AlertDescription>{error}</AlertDescription>
              </Alert>
            )}

            {page && (
              <div className="space-y-3">
                <p className="text-xs text-muted-foreground">
                  共 {page.total} 张 · 第 {page.pageNum} 页
                </p>
                {page.rows.map((row) => {
                  const statusMeta = statuses[row.status] || { label: row.status, tone: 'neutral' as BadgeTone };
                  return (
                    <article
                      key={row.ticketId}
                      className="rounded-[10px] border border-border bg-card p-4 transition-colors hover:border-primary/30"
                    >
                      <div className="flex flex-wrap items-start justify-between gap-2">
                        <div className="space-y-1">
                          <div className="flex flex-wrap items-center gap-2">
                            <h2 className="font-medium text-foreground">{row.title}</h2>
                            {row.severity && (
                              <Badge tone={row.severity === 'P1' ? 'danger' : row.severity === 'P2' ? 'warning' : 'neutral'}>
                                {labelOf(row.severity, CRM_SEVERITY_LABELS)}
                              </Badge>
                            )}
                          </div>
                          <p className="font-mono text-xs text-muted-foreground">{row.ticketNo}</p>
                        </div>
                        <Badge tone={statusMeta.tone}>{statusMeta.label}</Badge>
                      </div>

                      <div className="mt-3 grid grid-cols-1 gap-2 text-xs text-muted-foreground sm:grid-cols-3">
                        <span>提交：{row.openedTime || '—'}</span>
                        <span>响应截止：{row.firstResponseDue || '—'}</span>
                        <span>解决截止：{row.resolutionDue || '—'}</span>
                      </div>

                      <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-border/60 pt-3">
                        <span className="text-xs text-muted-foreground">
                          {row.responseBreached || row.resolutionBreached
                            ? '服务时限已超时'
                            : row.firstResponseTime
                              ? '已记录首次响应'
                              : '等待首次响应'}
                        </span>
                        <Button size="sm" variant="outline" onClick={() => setTicketId(row.ticketId)}>
                          查看详情与互动
                        </Button>
                      </div>
                    </article>
                  );
                })}
                {!page.rows.length && (
                  <p className="rounded-[8px] border border-dashed border-border p-8 text-center text-sm text-muted-foreground">
                    暂无符合条件的工单。
                  </p>
                )}

                <div className="flex items-center justify-between pt-2">
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={page.pageNum <= 1 || loading}
                    onClick={() => setPageNum((v) => v - 1)}
                  >
                    上一页
                  </Button>
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={loading || page.pageNum * page.pageSize >= page.total}
                    onClick={() => setPageNum((v) => v + 1)}
                  >
                    下一页
                  </Button>
                </div>
              </div>
            )}
          </CardContent>
        </Card>
      </div>

      <PortalTicketComposer
        key={tenantCode}
        tenantCode={tenantCode}
        open={compose}
        onClose={() => setCompose(false)}
        onCreated={(ticket) => {
          setCompose(false);
          setTicketId(ticket.ticketId);
          setPageNum(1);
          setRevision((v) => v + 1);
        }}
      />

      <Dialog open={ticketId !== undefined} onOpenChange={(next) => !next && closeDetail()}>
        <DialogContent className="max-w-2xl max-h-[85vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle>{detail?.title || '客户工单进度'}</DialogTitle>
            <DialogDescription>{detail?.ticketNo || '核对工单实时状态与解决方案'}</DialogDescription>
          </DialogHeader>

          <div className="space-y-4">
            {detailLoading && <p className="text-sm text-muted-foreground">正在加载工单进度…</p>}
            {detailError && (
              <Alert variant="error">
                <AlertDescription>{detailError}</AlertDescription>
              </Alert>
            )}

            {detail && (
              <>
                <div className="flex flex-wrap items-center gap-2">
                  <Badge tone={(statuses[detail.status] || { tone: 'neutral' }).tone}>
                    {(statuses[detail.status] || { label: detail.status }).label}
                  </Badge>
                  {detail.severity && <Badge tone="info">紧急度 {detail.severity}</Badge>}
                  {detail.issueType && <Badge tone="neutral">分类 {detail.issueType}</Badge>}
                </div>

                <dl className="grid grid-cols-2 gap-3 rounded-[8px] border border-border bg-muted/30 p-3 text-xs sm:grid-cols-3">
                  <div>
                    <dt className="text-muted-foreground">提交时间</dt>
                    <dd className="mt-1 font-medium text-foreground">{detail.openedTime || '—'}</dd>
                  </div>
                  <div>
                    <dt className="text-muted-foreground">首次响应</dt>
                    <dd className="mt-1 font-medium text-foreground">{detail.firstResponseTime || '—'}</dd>
                  </div>
                  <div>
                    <dt className="text-muted-foreground">解决截止</dt>
                    <dd className="mt-1 font-medium text-foreground">{detail.resolutionDue || '—'}</dd>
                  </div>
                </dl>

                {detail.description && (
                  <section className="space-y-1.5">
                    <h3 className="text-xs font-semibold text-muted-foreground">初始问题描述</h3>
                    <div className="whitespace-pre-wrap rounded-[8px] border border-border bg-card p-3 text-sm leading-relaxed text-foreground">
                      {detail.description}
                    </div>
                  </section>
                )}

                {detail.messages && detail.messages.length > 0 && (
                  <section className="space-y-2">
                    <h3 className="text-xs font-semibold text-muted-foreground">
                      沟通与追问记录（{detail.messages.length}）
                    </h3>
                    <ul className="space-y-2">
                      {detail.messages.map((msg) => {
                        const isCustomer = msg.senderType === 'CUSTOMER';
                        return (
                          <li
                            key={msg.messageId}
                            className={`rounded-[8px] border p-3 text-sm ${
                              isCustomer
                                ? 'border-primary/25 bg-primary/5'
                                : 'border-border bg-muted/40'
                            }`}
                          >
                            <div className="mb-1 flex items-center justify-between gap-2 text-xs text-muted-foreground">
                              <span className="font-medium text-foreground">
                                {isCustomer ? '我方补充' : msg.senderName || '客服回复'}
                              </span>
                              <span>{msg.createTime || '—'}</span>
                            </div>
                            <p className="whitespace-pre-wrap leading-relaxed text-foreground">{msg.content}</p>
                          </li>
                        );
                      })}
                    </ul>
                  </section>
                )}

                <section className="space-y-1.5">
                  <h3 className="text-xs font-semibold text-muted-foreground">已发布解决方案</h3>
                  {detail.solution && detail.solutionPublishedTime ? (
                    <div className="space-y-1 rounded-[8px] border border-emerald-500/30 bg-emerald-500/5 p-3">
                      <p className="text-xs text-muted-foreground">发布时间：{detail.solutionPublishedTime}</p>
                      <p className="whitespace-pre-wrap text-sm text-foreground">{detail.solution}</p>
                    </div>
                  ) : (
                    <p className="text-sm text-muted-foreground">处理人尚未发布解决方案。</p>
                  )}
                </section>

                {detail.attachments.length > 0 && (
                  <section className="space-y-2">
                    <h3 className="text-xs font-semibold text-muted-foreground">本工单附件</h3>
                    <ul className="space-y-2">
                      {detail.attachments.map((file) => (
                        <li
                          key={file.fileId}
                          className="flex items-center justify-between gap-2 rounded-[8px] border border-border p-2.5 text-sm"
                        >
                          <div className="min-w-0">
                            <p className="truncate font-medium">{file.fileName}</p>
                            <p className="text-xs text-muted-foreground">{file.fileSize.toLocaleString()} 字节</p>
                          </div>
                          <Button
                            size="sm"
                            variant="outline"
                            disabled={downloading !== undefined}
                            onClick={() => void download(file)}
                          >
                            <IconDownload className="mr-1 h-3.5 w-3.5" />
                            {downloading === file.fileId ? '下载中…' : '下载'}
                          </Button>
                        </li>
                      ))}
                    </ul>
                  </section>
                )}

                {detail.status !== 'CLOSED' && (
                  <section className="space-y-2 border-t border-border pt-3">
                    <label className="text-xs font-semibold text-muted-foreground">补充回复客服</label>
                    <Textarea
                      rows={3}
                      maxLength={1000}
                      placeholder="补充现象、截图说明或确认意见…"
                      value={replyContent}
                      onChange={(e) => setReplyContent(e.target.value)}
                    />
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <Button
                        size="sm"
                        disabled={!replyContent.trim() || actionBusy}
                        onClick={() => void submitReply()}
                      >
                        <IconSend className="mr-1.5 h-3.5 w-3.5" />
                        发送回复
                      </Button>
                      {detail.status === 'RESOLVED' && (
                        <Button size="sm" variant="outline" disabled={actionBusy} onClick={() => void confirmClose()}>
                          <IconCheck className="mr-1.5 h-3.5 w-3.5" />
                          确认问题已解决并关单
                        </Button>
                      )}
                    </div>
                  </section>
                )}
              </>
            )}
          </div>

          <DialogFooter>
            <Button variant="outline" onClick={closeDetail}>
              关闭
            </Button>
            <Button variant="outline" disabled={detailLoading || downloading !== undefined} onClick={() => void refreshDetail()}>
              <IconRefresh className="mr-1.5 h-3.5 w-3.5" />
              刷新进度
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </main>
  );
}
