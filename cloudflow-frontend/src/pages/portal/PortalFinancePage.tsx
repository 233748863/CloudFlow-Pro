import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { IconArrowLeft, IconDownload, IconEye, IconReceipt, IconRefresh } from '@tabler/icons-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Tabs, TabsList, TabsTrigger } from '@/components/ui/tabs';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import PortalFinanceContent from '@/components/finance/PortalFinanceContent';
import { portal, PortalError } from '@/services/portal';
import type { FinanceFile, FinanceKind, PortalFinancePage as FinancePage, PortalFinanceRecord } from '@/services/portalFinanceTypes';

export default function PortalFinancePage() {
  const { tenantCode = '' } = useParams();
  const navigate = useNavigate();
  const [kind, setKind] = useState<FinanceKind>('RECEIVABLE');
  const [keyword, setKeyword] = useState('');
  const [query, setQuery] = useState('');
  const [pageNum, setPageNum] = useState(1);
  const [revision, setRevision] = useState(0);
  const [page, setPage] = useState<FinancePage>();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [recordId, setRecordId] = useState<string>();
  const [detail, setDetail] = useState<PortalFinanceRecord>();
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');
  const [fileBusy, setFileBusy] = useState(false);
  const [preview, setPreview] = useState<{ url: string; type: string; name: string }>();

  const listRequest = useRef<AbortController | undefined>(undefined);
  const detailRequest = useRef<AbortController | undefined>(undefined);
  const fileRequest = useRef<AbortController | undefined>(undefined);

  const fail = useCallback(
    (failure: unknown) => {
      if (failure instanceof PortalError && failure.code === 401) {
        setPage(undefined);
        setDetail(undefined);
        setPreview(undefined);
        void navigate(`/portal/${encodeURIComponent(tenantCode)}/login`, {
          replace: true,
          state: { message: '门户登录状态已失效，请重新登录。' },
        });
      }
      return failure instanceof Error ? failure.message : '财务记录暂不可用，请重新加载';
    },
    [navigate, tenantCode],
  );

  useEffect(() => {
    return () => {
      if (preview) URL.revokeObjectURL(preview.url);
    };
  }, [preview]);

  useEffect(() => {
    setError('');
    if (!/^[A-Za-z0-9][A-Za-z0-9_-]{0,49}$/.test(tenantCode)) {
      setError('企业代码无效，请使用邀请中的门户地址');
      setLoading(false);
      return;
    }
    const controller = new AbortController();
    listRequest.current = controller;
    setLoading(true);
    void portal
      .financeList(tenantCode, kind, query, pageNum, controller.signal)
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
  }, [tenantCode, kind, query, pageNum, revision, fail]);

  useEffect(() => {
    setDetail(undefined);
    setDetailError('');
    setPreview(undefined);
    fileRequest.current?.abort();
    if (!recordId) {
      setDetailLoading(false);
      return;
    }
    const controller = new AbortController();
    detailRequest.current = controller;
    setDetailLoading(true);
    void portal
      .financeDetail(tenantCode, kind, recordId, controller.signal)
      .then((result) => {
        if (!controller.signal.aborted) setDetail(result);
      })
      .catch((failure) => {
        if (!controller.signal.aborted) {
          setDetailError(fail(failure));
          if (failure instanceof PortalError && failure.code === 404) setPage(undefined);
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setDetailLoading(false);
      });
    return () => controller.abort();
  }, [tenantCode, kind, recordId, revision, fail]);

  const openFile = async (file: FinanceFile, inline: boolean) => {
    if (fileRequest.current || !detail) return;
    const controller = new AbortController();
    fileRequest.current = controller;
    setFileBusy(true);
    setDetailError('');
    setPreview(undefined);
    try {
      const blob = await portal.financeFile(tenantCode, kind, detail.recordId, file.fileId, inline, controller.signal);
      if (controller.signal.aborted) return;
      const url = URL.createObjectURL(blob);
      if (inline) {
        setPreview({ url, type: blob.type, name: file.fileName });
      } else {
        const link = document.createElement('a');
        link.href = url;
        link.download = file.fileName;
        link.click();
        window.setTimeout(() => URL.revokeObjectURL(url), 1000);
      }
    } catch (failure) {
      if (!controller.signal.aborted) {
        setDetailError(fail(failure));
        if (failure instanceof PortalError && [401, 404].includes(failure.code)) {
          setDetail(undefined);
          setPage(undefined);
        }
      }
    } finally {
      if (fileRequest.current === controller) {
        fileRequest.current = undefined;
        setFileBusy(false);
      }
    }
  };

  const close = () => {
    detailRequest.current?.abort();
    fileRequest.current?.abort();
    setRecordId(undefined);
    setDetail(undefined);
    setPreview(undefined);
  };

  const switchKind = (next: string) => {
    const typed = next as FinanceKind;
    close();
    setKind(typed);
    setPage(undefined);
    setKeyword('');
    setQuery('');
    setPageNum(1);
  };

  return (
    <main className="min-h-screen bg-muted/30 px-4 py-8">
      <div className="mx-auto max-w-4xl">
        <Card>
          <CardHeader className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex items-center gap-3">
              <div className="flex h-10 w-10 items-center justify-center rounded-[10px] bg-primary/10 text-primary">
                <IconReceipt className="h-5 w-5" />
              </div>
              <div>
                <p className="text-xs text-muted-foreground">CloudFlow Pro · 客户服务</p>
                <CardTitle className="text-lg">本公司财务记录</CardTitle>
                <CardDescription>仅展示财务已确认公开的本公司回款记录、开票记录与电子票据。</CardDescription>
              </div>
            </div>
            <div className="flex gap-2">
              <Button size="sm" variant="outline" onClick={() => void navigate(`/portal/${encodeURIComponent(tenantCode)}`)}>
                <IconArrowLeft className="mr-1.5 h-4 w-4" />
                返回门户
              </Button>
              <Button size="sm" variant="outline" disabled={loading} onClick={() => setRevision((v) => v + 1)}>
                <IconRefresh className="mr-1.5 h-4 w-4" />
                刷新
              </Button>
            </div>
          </CardHeader>

          <CardContent className="space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <Tabs value={kind} onValueChange={switchKind}>
                <TabsList variant="tray">
                  <TabsTrigger value="RECEIVABLE">回款记录</TabsTrigger>
                  <TabsTrigger value="INVOICE">开票记录</TabsTrigger>
                </TabsList>
              </Tabs>

              <form
                className="flex flex-1 min-w-[220px] max-w-sm items-center gap-2"
                onSubmit={(event) => {
                  event.preventDefault();
                  setQuery(keyword.trim());
                  setPageNum(1);
                  setRevision((v) => v + 1);
                }}
              >
                <Input
                  placeholder={kind === 'RECEIVABLE' ? '输入回款编号…' : '输入发票号码…'}
                  value={keyword}
                  maxLength={100}
                  onChange={(event) => setKeyword(event.target.value)}
                />
                <Button type="submit" variant="outline" disabled={loading}>
                  搜索
                </Button>
              </form>
            </div>

            {loading && <p className="text-sm text-muted-foreground">正在读取财务记录…</p>}
            {error && (
              <Alert variant="error">
                <AlertDescription>{error}</AlertDescription>
              </Alert>
            )}

            {page && (
              <div className="space-y-3">
                <p className="text-xs text-muted-foreground">
                  共 {page.total} 条 · 第 {page.pageNum} 页
                </p>
                {page.rows.map((row) => (
                  <article key={row.recordId} className="space-y-3 rounded-[10px] border border-border bg-card p-4">
                    <PortalFinanceContent record={row} />
                    <Button
                      size="sm"
                      variant="outline"
                      onClick={() => {
                        setDetail(undefined);
                        setRecordId(row.recordId);
                      }}
                    >
                      查看详情与票据
                    </Button>
                  </article>
                ))}
                {!page.rows.length && (
                  <p className="rounded-[8px] border border-dashed border-border p-8 text-center text-sm text-muted-foreground">
                    暂无符合条件的已公开记录。
                  </p>
                )}
                <div className="flex items-center justify-between pt-2">
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={loading || page.pageNum <= 1}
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

      <Dialog open={Boolean(recordId)} onOpenChange={(next) => !next && close()}>
        <DialogContent className="max-w-3xl max-h-[85vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle>财务记录详情</DialogTitle>
            <DialogDescription>票据附件按单次临时授权下载或在线预览。</DialogDescription>
          </DialogHeader>

          {detailLoading && <p className="text-sm text-muted-foreground">正在核对公开状态…</p>}
          {detailError && (
            <Alert variant="error">
              <AlertDescription>{detailError}</AlertDescription>
            </Alert>
          )}

          {detail && (
            <div className="space-y-4">
              <PortalFinanceContent record={detail} />
              <section className="space-y-2">
                <h3 className="text-xs font-semibold text-muted-foreground">已公开票据</h3>
                {detail.attachments.length ? (
                  <ul className="space-y-2">
                    {detail.attachments.map((file) => (
                      <li
                        key={file.fileId}
                        className="flex flex-wrap items-center justify-between gap-2 rounded-[8px] border border-border p-2.5 text-sm"
                      >
                        <span className="truncate font-medium">{file.fileName}</span>
                        <div className="flex gap-2">
                          {['png', 'jpg', 'jpeg', 'pdf'].includes(file.extension) && (
                            <Button size="sm" variant="outline" disabled={fileBusy} onClick={() => void openFile(file, true)}>
                              <IconEye className="mr-1 h-3.5 w-3.5" />
                              预览
                            </Button>
                          )}
                          <Button size="sm" variant="outline" disabled={fileBusy} onClick={() => void openFile(file, false)}>
                            <IconDownload className="mr-1 h-3.5 w-3.5" />
                            下载
                          </Button>
                        </div>
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="text-sm text-muted-foreground">未公开票据附件。</p>
                )}
              </section>
            </div>
          )}

          {preview && (
            <section className="space-y-2 border-t border-border pt-4">
              <div className="flex items-center justify-between gap-2">
                <h3 className="truncate text-sm font-medium">{preview.name}</h3>
                <Button size="sm" variant="outline" onClick={() => setPreview(undefined)}>
                  关闭预览
                </Button>
              </div>
              {preview.type === 'application/pdf' ? (
                <iframe
                  title={preview.name}
                  src={preview.url}
                  sandbox=""
                  referrerPolicy="no-referrer"
                  className="h-[420px] w-full rounded-[8px] border border-border"
                />
              ) : (
                <img
                  src={preview.url}
                  alt={preview.name}
                  className="max-h-[420px] w-full rounded-[8px] border border-border object-contain"
                />
              )}
            </section>
          )}

          <DialogFooter>
            <Button variant="outline" onClick={close}>
              关闭
            </Button>
            <Button variant="outline" disabled={detailLoading || fileBusy} onClick={() => setRevision((v) => v + 1)}>
              <IconRefresh className="mr-1.5 h-3.5 w-3.5" />
              核对最新状态
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </main>
  );
}
