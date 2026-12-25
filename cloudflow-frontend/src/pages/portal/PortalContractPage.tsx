import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { IconArrowLeft, IconFileText, IconRefresh } from '@tabler/icons-react';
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
import PortalContractContent from '@/components/contract/PortalContractContent';
import { portal, PortalError } from '@/services/portal';
import type { PortalContract, PortalContractPage as ContractPage } from '@/services/portalContractTypes';
import { portalContractMoney, portalContractStatus } from '@/utils/portalContractDisplay';

function ContractSummary({ contract }: { contract: PortalContract }) {
  return (
    <dl className="grid grid-cols-2 gap-3 rounded-[8px] border border-border bg-muted/30 p-3 text-xs sm:grid-cols-3">
      <div>
        <dt className="text-muted-foreground">合同编号</dt>
        <dd className="mt-0.5 font-mono font-medium text-foreground">{contract.contractNo}</dd>
      </div>
      <div>
        <dt className="text-muted-foreground">合同金额</dt>
        <dd className="mt-0.5 font-medium text-foreground">{portalContractMoney(contract.amount, contract.currency)}</dd>
      </div>
      <div>
        <dt className="text-muted-foreground">合同相对方</dt>
        <dd className="mt-0.5 text-foreground">{contract.counterpartyName || '未填写'}</dd>
      </div>
      <div>
        <dt className="text-muted-foreground">履行状态</dt>
        <dd className="mt-0.5 text-foreground">{portalContractStatus(contract.status)}</dd>
      </div>
      <div>
        <dt className="text-muted-foreground">开始日期</dt>
        <dd className="mt-0.5 text-foreground">{contract.startDate || '未填写'}</dd>
      </div>
      <div>
        <dt className="text-muted-foreground">结束日期</dt>
        <dd className="mt-0.5 text-foreground">{contract.endDate || '未填写'}</dd>
      </div>
    </dl>
  );
}

export default function PortalContractPage() {
  const { tenantCode = '' } = useParams();
  const navigate = useNavigate();
  const [keyword, setKeyword] = useState('');
  const [query, setQuery] = useState('');
  const [pageNum, setPageNum] = useState(1);
  const [listRevision, setListRevision] = useState(0);
  const [detailRevision, setDetailRevision] = useState(0);
  const [page, setPage] = useState<ContractPage>();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [contractId, setContractId] = useState<string>();
  const [detail, setDetail] = useState<PortalContract>();
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');

  const listRequest = useRef<AbortController | undefined>(undefined);
  const detailRequest = useRef<AbortController | undefined>(undefined);

  const fail = useCallback(
    (failure: unknown) => {
      if (failure instanceof PortalError && failure.code === 401) {
        setPage(undefined);
        setDetail(undefined);
        void navigate(`/portal/${encodeURIComponent(tenantCode)}/login`, {
          replace: true,
          state: { message: '门户登录状态已失效，请重新登录。' },
        });
      }
      return failure instanceof Error ? failure.message : '合同暂不可用，请重新加载';
    },
    [navigate, tenantCode],
  );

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
      .contractList(tenantCode, query, pageNum, controller.signal)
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
  }, [tenantCode, query, pageNum, listRevision, fail]);

  useEffect(() => {
    setDetail(undefined);
    setDetailError('');
    if (!contractId) {
      setDetailLoading(false);
      return;
    }
    const controller = new AbortController();
    detailRequest.current = controller;
    setDetailLoading(true);
    void portal
      .contractDetail(tenantCode, contractId, controller.signal)
      .then((result) => {
        if (!controller.signal.aborted) setDetail(result);
      })
      .catch((failure) => {
        if (!controller.signal.aborted) {
          setDetailError(fail(failure));
          setListRevision((v) => v + 1);
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setDetailLoading(false);
      });
    return () => controller.abort();
  }, [tenantCode, contractId, detailRevision, fail]);

  const close = () => {
    detailRequest.current?.abort();
    setContractId(undefined);
    setDetail(undefined);
    setDetailError('');
  };

  return (
    <main className="min-h-screen bg-muted/30 px-4 py-8">
      <div className="mx-auto max-w-4xl">
        <Card>
          <CardHeader className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex items-center gap-3">
              <div className="flex h-10 w-10 items-center justify-center rounded-[10px] bg-primary/10 text-primary">
                <IconFileText className="h-5 w-5" />
              </div>
              <div>
                <p className="text-xs text-muted-foreground">CloudFlow Pro · 客户服务</p>
                <CardTitle className="text-lg">本公司合同</CardTitle>
                <CardDescription>仅展示本公司审批通过且双方签署的已开放合同及公开履约节点。</CardDescription>
              </div>
            </div>
            <div className="flex gap-2">
              <Button size="sm" variant="outline" onClick={() => void navigate(`/portal/${encodeURIComponent(tenantCode)}`)}>
                <IconArrowLeft className="mr-1.5 h-4 w-4" />
                返回门户
              </Button>
              <Button size="sm" variant="outline" disabled={loading} onClick={() => setListRevision((v) => v + 1)}>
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
                setListRevision((v) => v + 1);
              }}
            >
              <Input
                className="min-w-[200px] flex-1"
                placeholder="输入合同名称或编号…"
                value={keyword}
                maxLength={100}
                onChange={(event) => setKeyword(event.target.value)}
              />
              <Button type="submit" variant="outline" disabled={loading}>
                搜索
              </Button>
            </form>

            {loading && <p className="text-sm text-muted-foreground">正在读取合同…</p>}
            {error && (
              <Alert variant="error">
                <AlertDescription>{error}</AlertDescription>
              </Alert>
            )}

            {page && (
              <div className="space-y-3">
                <p className="text-xs text-muted-foreground">
                  共 {page.total} 份 · 第 {page.pageNum} 页
                </p>
                {page.rows.map((row) => (
                  <article key={row.contractId} className="space-y-3 rounded-[10px] border border-border bg-card p-4">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <h2 className="font-medium text-foreground">{row.contractName}</h2>
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={() => {
                          setDetail(undefined);
                          setContractId(row.contractId);
                        }}
                      >
                        查看详情
                      </Button>
                    </div>
                    <ContractSummary contract={row} />
                  </article>
                ))}
                {!page.rows.length && (
                  <p className="rounded-[8px] border border-dashed border-border p-8 text-center text-sm text-muted-foreground">
                    暂无符合条件的已开放合同。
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

      <Dialog open={Boolean(contractId)} onOpenChange={(next) => !next && close()}>
        <DialogContent className="max-w-3xl max-h-[85vh] overflow-y-auto">
          <DialogHeader>
            <DialogTitle>{detail?.contractName || '合同详情'}</DialogTitle>
            <DialogDescription>履约条款、关键节点和付款计划仅展示已勾选公开的项目。</DialogDescription>
          </DialogHeader>
          {detailLoading && <p className="text-sm text-muted-foreground">正在核对合同开放状态…</p>}
          {detailError && (
            <Alert variant="error">
              <AlertDescription>{detailError}</AlertDescription>
            </Alert>
          )}
          {detail && (
            <div className="space-y-5">
              <ContractSummary contract={detail} />
              <PortalContractContent contract={detail} />
            </div>
          )}
          <DialogFooter>
            <Button variant="outline" onClick={close}>
              关闭
            </Button>
            <Button variant="outline" disabled={detailLoading} onClick={() => setDetailRevision((v) => v + 1)}>
              <IconRefresh className="mr-1.5 h-3.5 w-3.5" />
              核对最新状态
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </main>
  );
}
