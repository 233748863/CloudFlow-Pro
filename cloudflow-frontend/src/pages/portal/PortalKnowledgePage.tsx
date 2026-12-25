import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { IconArrowLeft, IconBook, IconDownload, IconRefresh } from '@tabler/icons-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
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
import KnowledgeExternalContent from '@/components/knowledge/KnowledgeExternalContent';
import {
  portal,
  PortalError,
  type PortalKnowledge,
  type PortalKnowledgePage as KnowledgePage,
} from '@/services/portal';

export default function PortalKnowledgePage() {
  const { tenantCode = '' } = useParams();
  const navigate = useNavigate();
  const [keyword, setKeyword] = useState('');
  const [query, setQuery] = useState('');
  const [pageNum, setPageNum] = useState(1);
  const [revision, setRevision] = useState(0);
  const [page, setPage] = useState<KnowledgePage>();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [documentId, setDocumentId] = useState<number>();
  const [detail, setDetail] = useState<PortalKnowledge>();
  const [detailError, setDetailError] = useState('');
  const [detailLoading, setDetailLoading] = useState(false);
  const [downloading, setDownloading] = useState<number>();
  const [downloadError, setDownloadError] = useState('');

  const activeDownload = useRef<AbortController | undefined>(undefined);
  const detailRequest = useRef(0);
  const latestDetail = useRef<AbortController | undefined>(undefined);

  const fail = useCallback(
    (failure: unknown) => {
      if (failure instanceof PortalError && failure.code === 401) {
        void navigate(`/portal/${encodeURIComponent(tenantCode)}/login`, {
          replace: true,
          state: { message: '门户登录状态已失效，请重新登录。' },
        });
      }
      return failure instanceof Error ? failure.message : '知识库暂不可用';
    },
    [navigate, tenantCode],
  );

  useEffect(() => {
    const controller = new AbortController();
    setError('');
    setLoading(true);
    if (!/^[A-Za-z0-9][A-Za-z0-9_-]{0,49}$/.test(tenantCode)) {
      setError('企业代码无效，请使用邀请中的门户地址');
      setLoading(false);
      return;
    }
    void portal
      .knowledgeList(tenantCode, query, pageNum, controller.signal)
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
  }, [tenantCode, query, pageNum, revision, fail]);

  const refreshDetail = useCallback(async () => {
    if (!documentId) return;
    activeDownload.current?.abort();
    activeDownload.current = undefined;
    setDownloading(undefined);
    setDownloadError('');
    latestDetail.current?.abort();
    const controller = new AbortController();
    latestDetail.current = controller;
    const sequence = ++detailRequest.current;
    setDetailError('');
    setDetailLoading(true);
    try {
      const result = await portal.knowledgeDetail(tenantCode, documentId, controller.signal);
      if (!controller.signal.aborted && sequence === detailRequest.current) setDetail(result);
    } catch (failure) {
      if (!controller.signal.aborted && sequence === detailRequest.current) {
        setDetailError(fail(failure));
        setRevision((v) => v + 1);
      }
    } finally {
      if (!controller.signal.aborted && sequence === detailRequest.current) setDetailLoading(false);
    }
  }, [tenantCode, documentId, fail]);

  // 零 30s 盲轮询：打开文档或点击刷新时拉取
  useEffect(() => {
    if (!documentId) return;
    void refreshDetail();
    return () => {
      latestDetail.current?.abort();
      activeDownload.current?.abort();
      activeDownload.current = undefined;
      detailRequest.current++;
    };
  }, [documentId, refreshDetail]);

  const download = async (file: PortalKnowledge['attachments'][number]) => {
    if (!detail || activeDownload.current) return;
    const controller = new AbortController();
    activeDownload.current = controller;
    const sequence = detailRequest.current;
    setDownloading(file.fileId);
    setDownloadError('');
    try {
      const data = await portal.knowledgeDownload(tenantCode, detail.documentId, detail.versionId, file.fileId, controller.signal);
      if (controller.signal.aborted || sequence !== detailRequest.current) return;
      const url = URL.createObjectURL(data);
      const anchor = document.createElement('a');
      anchor.href = url;
      anchor.download = file.fileName;
      document.body.appendChild(anchor);
      anchor.click();
      anchor.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (failure) {
      if (!controller.signal.aborted && sequence === detailRequest.current) {
        setDownloadError(fail(failure));
        if (failure instanceof PortalError && (failure.code === 401 || failure.code === 404)) {
          setDetail(undefined);
          setRevision((v) => v + 1);
        }
      }
    } finally {
      if (activeDownload.current === controller) {
        activeDownload.current = undefined;
        setDownloading(undefined);
      }
    }
  };

  const close = () => {
    latestDetail.current?.abort();
    activeDownload.current?.abort();
    detailRequest.current++;
    setDocumentId(undefined);
    setDetail(undefined);
    setDetailError('');
    setDownloadError('');
  };

  return (
    <main className="min-h-screen bg-muted/30 px-4 py-8">
      <div className="mx-auto max-w-4xl">
        <Card>
          <CardHeader className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex items-center gap-3">
              <div className="flex h-10 w-10 items-center justify-center rounded-[10px] bg-primary/10 text-primary">
                <IconBook className="h-5 w-5" />
              </div>
              <div>
                <p className="text-xs text-muted-foreground">CloudFlow Pro · 客户服务</p>
                <CardTitle className="text-lg">客户知识库</CardTitle>
                <CardDescription>仅展示明确对外发布的知识版本及获准公开的附件。</CardDescription>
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
                placeholder="搜索已公开文档标题…"
                value={keyword}
                maxLength={100}
                onChange={(event) => setKeyword(event.target.value)}
              />
              <Button type="submit" variant="outline" disabled={loading}>
                搜索
              </Button>
            </form>

            {loading && <p className="text-sm text-muted-foreground">正在读取知识库…</p>}
            {error && (
              <Alert variant="error">
                <AlertDescription>{error}</AlertDescription>
              </Alert>
            )}

            {page && (
              <div className="space-y-3">
                <p className="text-xs text-muted-foreground">
                  共 {page.total} 篇 · 第 {page.pageNum} 页
                </p>
                {page.rows.map((row) => (
                  <article
                    key={row.documentId}
                    className="flex flex-wrap items-center justify-between gap-3 rounded-[10px] border border-border bg-card p-4"
                  >
                    <div className="space-y-1">
                      <h2 className="font-medium text-foreground">{row.title}</h2>
                      <Badge tone="neutral">公开版本 v{row.versionNo}</Badge>
                    </div>
                    <Button
                      size="sm"
                      variant="outline"
                      onClick={() => {
                        setDetail(undefined);
                        setDocumentId(row.documentId);
                      }}
                    >
                      阅读
                    </Button>
                  </article>
                ))}
                {!page.rows.length && (
                  <p className="rounded-[8px] border border-dashed border-border p-8 text-center text-sm text-muted-foreground">
                    暂无符合条件的公开知识文档。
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

      <Dialog open={Boolean(documentId)} onOpenChange={(next) => !next && close()}>
        <DialogContent className="max-w-3xl max-h-[85vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle>{detail?.title || '阅读公开知识'}</DialogTitle>
            <DialogDescription>{detail ? `公开版本 v${detail.versionNo}` : '正在核对公开版本'}</DialogDescription>
          </DialogHeader>

          {detailLoading && <p className="text-sm text-muted-foreground">正在确认当前公开版本…</p>}
          {detailError && (
            <Alert variant="error">
              <AlertDescription>{detailError}</AlertDescription>
            </Alert>
          )}
          {downloadError && (
            <Alert variant="error">
              <AlertDescription>{downloadError}</AlertDescription>
            </Alert>
          )}

          {detail && (
            <article className="space-y-5">
              <KnowledgeExternalContent content={detail.content || ''} />
              {detail.attachments.length > 0 && (
                <section className="space-y-2 border-t border-border pt-4">
                  <h3 className="text-xs font-semibold text-muted-foreground">公开附件</h3>
                  <ul className="space-y-2">
                    {detail.attachments.map((file) => (
                      <li
                        key={file.fileId}
                        className="flex flex-wrap items-center justify-between gap-2 rounded-[8px] border border-border p-2.5 text-sm"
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
            </article>
          )}

          <DialogFooter>
            <Button variant="outline" onClick={close}>
              关闭
            </Button>
            <Button variant="outline" disabled={detailLoading} onClick={() => void refreshDetail()}>
              <IconRefresh className="mr-1.5 h-3.5 w-3.5" />
              刷新版本
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </main>
  );
}
