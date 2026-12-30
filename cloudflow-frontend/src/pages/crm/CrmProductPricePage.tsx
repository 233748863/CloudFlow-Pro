import * as React from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBook,
  IconCircleCheck,
  IconCoin,
  IconLayoutGrid,
  IconList,
  IconPackage,
  IconPlus,
  IconSearch,
  IconTrash,
} from '@tabler/icons-react';
import {
  deleteCrmPriceBookEntry,
  listCrmPriceBookEntries,
  listCrmPriceBooks,
  listCrmProducts,
  saveCrmPriceBook,
  saveCrmPriceBookEntry,
  saveCrmProduct,
  type CrmPriceBookEntryVO,
  type CrmPriceBookVO,
  type CrmProductVO,
} from '@/services/crm/products';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import {
  COMMON_STATUS_LABELS,
  CRM_PRODUCT_CATEGORY_LABELS,
  CURRENCY_LABELS,
  labelOf,
} from '@/lib/enum-labels';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { Pagination } from '@/components/ui/pagination';
import { KpiBoard, type KpiStatItem } from '@/components/ui/kpi-board';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { CompactBreakdown, type BreakdownSegment } from '@/components/ui/compact-breakdown';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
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
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet';
import { toast } from '@/components/ui/toast';

function fmtMoney(v?: number | null): string {
  return `¥${Number(v ?? 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

export function CrmProductPricePage({
  defaultTab = 'products',
}: {
  defaultTab?: 'products' | 'price-books';
} = {}) {
  const queryClient = useQueryClient();
  const [tab, setTab] = useRouteTab<'products' | 'price-books'>(defaultTab, ['products', 'price-books']);
  const [viewMode, setViewMode] = React.useState<'GALLERY' | 'TABLE'>('TABLE');
  const [showBreakdown, setShowBreakdown] = React.useState(false);
  const [productPage, setProductPage] = React.useState(1);
  const [keyword, setKeyword] = React.useState('');

  const [productOpen, setProductOpen] = React.useState(false);
  const [productForm, setProductForm] = React.useState<Partial<CrmProductVO>>({
    productCode: '',
    productName: '',
    category: 'SOFTWARE',
    unit: '套',
    standardPrice: 0,
    status: 'ACTIVE',
  });

  const [bookOpen, setBookOpen] = React.useState(false);
  const [bookForm, setBookForm] = React.useState<Partial<CrmPriceBookVO>>({
    bookName: '',
    currency: 'CNY',
    status: 'ACTIVE',
  });

  const [selectedBook, setSelectedBook] = React.useState<CrmPriceBookVO | null>(null);
  const [entryForm, setEntryForm] = React.useState({ productId: '', listPrice: '', minDiscountRate: '80' });

  const formatDiscountPercent = (value?: number | null): string => {
    if (value == null || !Number.isFinite(Number(value))) return '不限';
    const num = Number(value);
    const formatted = Number.isInteger(num) ? String(num) : num.toFixed(2).replace(/\.?0+$/, '');
    return `${formatted}%`;
  };

  const productsQuery = useQuery({
    queryKey: ['crm', 'products', keyword, productPage],
    queryFn: () => listCrmProducts({ productName: keyword || undefined, pageNum: productPage, pageSize: 20 }),
  });

  const pickerProductsQuery = useQuery({
    queryKey: ['crm', 'products', 'picker-all'],
    queryFn: () => listCrmProducts({ pageNum: 1, pageSize: 100 }),
    enabled: Boolean(selectedBook),
  });

  const booksQuery = useQuery({
    queryKey: ['crm', 'price-books'],
    queryFn: () => listCrmPriceBooks({ pageNum: 1, pageSize: 50 }),
  });

  const entriesQuery = useQuery({
    queryKey: ['crm', 'price-book-entries', selectedBook?.priceBookId],
    queryFn: () => listCrmPriceBookEntries(selectedBook!.priceBookId),
    enabled: Boolean(selectedBook),
  });

  const saveProductMutation = useMutation({
    mutationFn: saveCrmProduct,
    onSuccess: () => {
      toast({ message: '产品目录已保存', state: 'success' });
      setProductOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['crm', 'products'] });
    },
  });

  const saveBookMutation = useMutation({
    mutationFn: saveCrmPriceBook,
    onSuccess: () => {
      toast({ message: '价目表已保存', state: 'success' });
      setBookOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['crm', 'price-books'] });
    },
  });

  const saveEntryMutation = useMutation({
    mutationFn: ({ bookId, payload }: { bookId: number; payload: Partial<CrmPriceBookEntryVO> }) =>
      saveCrmPriceBookEntry(bookId, payload),
    onSuccess: () => {
      toast({ message: '价目表明细已更新', state: 'success' });
      setEntryForm({ productId: '', listPrice: '', minDiscountRate: '80' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'price-book-entries', selectedBook?.priceBookId] });
    },
    onError: (err) => {
      toast({ message: err instanceof Error ? err.message : '价目表明细保存失败', state: 'error' });
    },
  });

  const deleteEntryMutation = useMutation({
    mutationFn: ({ bookId, entryId }: { bookId: number; entryId: number }) => deleteCrmPriceBookEntry(bookId, entryId),
    onSuccess: () => {
      toast({ message: '已移除价目表明细', state: 'success' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'price-book-entries', selectedBook?.priceBookId] });
    },
  });

  const productColumns: CrmTableColumn<CrmProductVO>[] = [
    {
      key: 'product',
      title: '产品编码 / 名称',
      width: 240,
      render: (r) => (
        <div>
          <div className="font-medium text-foreground">{r.productName}</div>
          <div className="font-mono text-xs text-muted-foreground">{r.productCode}</div>
        </div>
      ),
    },
    { key: 'category', title: '分类', width: 120, render: (r) => labelOf(r.category, CRM_PRODUCT_CATEGORY_LABELS) },
    { key: 'unit', title: '单位', width: 80, render: (r) => r.unit || '套' },
    { key: 'price', title: '标准挂牌价', width: 130, align: 'right', render: (r) => <span className="tabular-nums font-medium">{fmtMoney(r.standardPrice)}</span> },
    { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={r.status === 'ACTIVE' ? 'success' : 'neutral'}>{labelOf(r.status, COMMON_STATUS_LABELS)}</Badge> },
  ];

  const bookColumns: CrmTableColumn<CrmPriceBookVO>[] = [
    { key: 'name', title: '价目表名称', width: 240, render: (r) => <span className="font-medium">{r.bookName}</span> },
    { key: 'currency', title: '币种', width: 90, render: (r) => labelOf(r.currency || 'CNY', CURRENCY_LABELS) },
    { key: 'period', title: '有效期', width: 200, render: (r) => `${r.effectiveStart || '长期'} ~ ${r.effectiveEnd || '长期'}` },
    { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={r.status === 'ACTIVE' ? 'success' : 'neutral'}>{labelOf(r.status, COMMON_STATUS_LABELS)}</Badge> },
    {
      key: 'actions',
      title: '阶梯定价明细',
      width: 160,
      pinned: 'right',
      render: (r) => (
        <Button size="sm" variant="outline" onClick={() => setSelectedBook(r)}>
          <IconBook className="mr-1.5 size-3.5" />
          配置定价矩阵
        </Button>
      ),
    },
  ];

  const entryColumns: CrmTableColumn<CrmPriceBookEntryVO>[] = [
    { key: 'product', title: '产品', width: 200, render: (r) => r.productName || `产品 #${r.productId}` },
    { key: 'listPrice', title: '价目表单价', width: 120, align: 'right', render: (r) => <span className="tabular-nums font-medium">{fmtMoney(r.listPrice)}</span> },
    {
      key: 'minDiscount',
      title: '最低折扣红线',
      width: 110,
      align: 'right',
      render: (r) => <span className="tabular-nums">{formatDiscountPercent(r.minDiscountRate)}</span>,
    },
    {
      key: 'op',
      title: '操作',
      width: 80,
      render: (r) => (
        <Button
          size="sm"
          variant="ghost"
          onClick={() => selectedBook && r.entryId && deleteEntryMutation.mutate({ bookId: selectedBook.priceBookId, entryId: r.entryId })}
        >
          <IconTrash className="size-3.5 text-[var(--error)]" />
        </Button>
      ),
    },
  ];

  const productItems = productsQuery.data?.items ?? [];
  const bookItems = booksQuery.data?.items ?? [];

  const productStats = React.useMemo(() => {
    const activeCount = productItems.filter((p) => p.status === 'ACTIVE').length;
    const avgPrice =
      productItems.length > 0
        ? Math.round(productItems.reduce((acc, p) => acc + Number(p.standardPrice || 0), 0) / productItems.length)
        : 0;
    const catMap = new Map<string, number>();
    const colors = ['#2F6BFF', '#74A0FF', '#B4CBFF', '#A8A8AE', '#D4D4D8', '#E4E4E7'];
    for (const p of productItems) {
      const k = (p.category || 'SOFTWARE').toUpperCase();
      catMap.set(k, (catMap.get(k) ?? 0) + 1);
    }
    const segments: BreakdownSegment[] = Array.from(catMap.entries()).map(([k, v], i) => ({
      id: k,
      label: labelOf(k, CRM_PRODUCT_CATEGORY_LABELS),
      value: v,
      color: colors[i % colors.length],
    }));
    return { activeCount, avgPrice, segments };
  }, [productItems]);

  const kpis: KpiStatItem[] = React.useMemo(
    () => [
      {
        id: 'prods',
        label: '标准产品总数',
        value: productsQuery.data?.total ?? productItems.length,
        unit: '款',
        tone: 'info',
        hint: `当前页 ${productItems.length} 款`,
        icon: <IconPackage className="size-4" stroke={1.75} />,
      },
      {
        id: 'active-prods',
        label: '在售启用产品',
        value: productStats.activeCount,
        unit: '款',
        tone: 'success',
        hint: '支持报价单自动引用',
        icon: <IconCircleCheck className="size-4" stroke={1.75} />,
      },
      {
        id: 'books',
        label: '生效价目表',
        value: bookItems.length,
        unit: '套',
        tone: 'default',
        hint: '含阶梯价格与折扣红线',
        icon: <IconBook className="size-4" stroke={1.75} />,
      },
      {
        id: 'avg',
        label: '平均标准挂牌价',
        value: productStats.avgPrice,
        unit: '元',
        tone: 'warning',
        hint: '按当前页目录均价估算',
        icon: <IconCoin className="size-4" stroke={1.75} />,
      },
    ],
    [productsQuery.data?.total, productItems.length, productStats, bookItems.length],
  );

  return (
    <div className="flex min-h-0 min-w-0 flex-1 flex-col">
      <PageHeader
        title="产品目录与价目表"
        subtitle="全租户共享价目表与阶梯定价矩阵，报价单自动套用定价与折扣红线"
        extraLeft={
          <SegmentedControl<'products' | 'price-books'>
            size="sm"
            value={tab}
            onChange={setTab}
            options={[
              { value: 'products', label: '产品目录', icon: <IconPackage className="size-3.5" />, count: productsQuery.data?.total ?? productItems.length },
              { value: 'price-books', label: '价目表与定价矩阵', icon: <IconBook className="size-3.5" />, count: bookItems.length },
            ]}
          />
        }
        actions={
          <div className="flex items-center gap-2">
            {tab === 'products' ? (
              <Button size="default" onClick={() => setProductOpen(true)}>
                <IconPlus className="size-3.5" stroke={2} />
                <span>新增产品</span>
              </Button>
            ) : (
              <Button size="default" onClick={() => setBookOpen(true)}>
                <IconPlus className="size-3.5" stroke={2} />
                <span>新增价目表</span>
              </Button>
            )}
          </div>
        }
        filterBar={
          tab === 'products' ? (
            <>
              <div className="relative w-64">
                <IconSearch className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-slate-400" stroke={1.75} />
                <Input
                  className="pl-8"
                  placeholder="搜索产品名称…"
                  value={keyword}
                  onChange={(e) => { setKeyword(e.target.value); setProductPage(1); }}
                />
              </div>
              <SegmentedControl<'TABLE' | 'GALLERY'>
                size="sm"
                value={viewMode}
                onChange={setViewMode}
                options={[
                  { value: 'TABLE', label: '表格', icon: <IconList className="size-3.5" /> },
                  { value: 'GALLERY', label: '橱窗', icon: <IconLayoutGrid className="size-3.5" /> },
                ]}
              />
              <Button
                size="sm"
                variant="outline"
                onClick={() => setShowBreakdown((v) => !v)}
              >
                <span>{showBreakdown ? '收起分类占比' : '分类占比'}</span>
              </Button>
            </>
          ) : undefined
        }
      />

      <div className="min-h-0 min-w-0 flex-1 space-y-3 overflow-y-auto p-4">
        <KpiBoard items={kpis} />

        {tab === 'products' ? (
          <>
            {showBreakdown ? (
              <CompactBreakdown
                title="产品分类结构占比"
                subtitle="按产品线自动归类统计"
                unit="款"
                segments={productStats.segments}
              />
            ) : null}

            {viewMode === 'GALLERY' ? (
              <div className="space-y-3">
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
                  {productItems.map((p) => (
                    <div
                      key={p.productId}
                      className="rounded-[18px] bg-[#F0F0F0] p-1 dark:bg-[#161618]"
                    >
                      <div className="rounded-[14px] border border-[#E5E5E5] bg-card p-4 shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
                        <div className="flex items-start justify-between gap-2">
                          <Badge tone="neutral">{labelOf(p.category, CRM_PRODUCT_CATEGORY_LABELS)}</Badge>
                          <Badge tone={p.status === 'ACTIVE' ? 'success' : 'neutral'} dot>
                            {labelOf(p.status, COMMON_STATUS_LABELS)}
                          </Badge>
                        </div>
                        <div className="mt-3">
                          <div className="truncate text-[14px] font-medium text-foreground">{p.productName}</div>
                          <div className="mt-0.5 truncate font-mono text-[11px] text-muted-foreground">{p.productCode}</div>
                        </div>
                        <div className="mt-4 flex items-baseline justify-between border-t border-border pt-3">
                          <span className="text-[11px] text-muted-foreground">标准挂牌价</span>
                          <div className="flex items-baseline gap-1">
                            <span className="text-[16px] font-semibold tracking-tight text-foreground tabular-nums">
                              {fmtMoney(p.standardPrice)}
                            </span>
                            <span className="text-xs text-muted-foreground">/{p.unit || '套'}</span>
                          </div>
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
                <div className="rounded-[14px] bg-[#F0F0F0] p-1 dark:bg-[#161618]">
                  <Pagination pageNum={productPage} pageSize={20} total={productsQuery.data?.total ?? 0} onPageChange={setProductPage} className="border-t-0" />
                </div>
              </div>
            ) : (
              <CrmTable
                columns={productColumns}
                data={productItems}
                rowKey={(r) => r.productId}
                loading={productsQuery.isLoading}
                footer={
                  <Pagination
                    pageNum={productPage}
                    pageSize={20}
                    total={productsQuery.data?.total ?? 0}
                    onPageChange={setProductPage}
                    className="border-t-0 px-2.5 pt-2 pb-1"
                  />
                }
              />
            )}
          </>
        ) : (
          <div className="space-y-3">
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
              {bookItems.map((b) => (
                <div
                  key={b.priceBookId}
                  onClick={() => setSelectedBook(b)}
                  className="cursor-pointer rounded-[18px] bg-[#F0F0F0] p-1 transition-opacity hover:opacity-95 dark:bg-[#161618]"
                >
                  <div className="rounded-[14px] border border-[#E5E5E5] bg-card p-4 shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
                    <div className="flex items-start justify-between gap-2">
                      <span className="flex size-8 items-center justify-center rounded-[8px] bg-[#F4F4F4] text-[#525252] dark:bg-[#26262A] dark:text-[#D4D4D8]">
                        <IconBook className="size-4" stroke={1.75} />
                      </span>
                      <Badge tone={b.status === 'ACTIVE' ? 'success' : 'neutral'} dot>
                        {labelOf(b.status, COMMON_STATUS_LABELS)}
                      </Badge>
                    </div>
                    <div className="mt-3 text-[14px] font-medium text-foreground">{b.bookName}</div>
                    <div className="mt-1 flex items-center gap-2 text-xs text-muted-foreground">
                      <Badge tone="neutral">{labelOf(b.currency || 'CNY', CURRENCY_LABELS)}</Badge>
                      <span className="tabular-nums">{b.effectiveStart || '长期'} ~ {b.effectiveEnd || '长期'}</span>
                    </div>
                    <div className="mt-3 flex justify-end border-t border-border pt-2.5">
                      <Button size="xs" variant="outline" onClick={(e) => { e.stopPropagation(); setSelectedBook(b); }}>
                        <IconBook className="size-3" />
                        <span>配置定价矩阵</span>
                      </Button>
                    </div>
                  </div>
                </div>
              ))}
            </div>
            <CrmTable columns={bookColumns} data={bookItems} rowKey={(r) => r.priceBookId} loading={booksQuery.isLoading} />
          </div>
        )}
      </div>

      {/* 新增产品 */}
      <Dialog open={productOpen} onOpenChange={setProductOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>新增产品</DialogTitle>
          </DialogHeader>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <Input placeholder="产品编码 *" value={productForm.productCode || ''} onChange={(e) => setProductForm((p) => ({ ...p, productCode: e.target.value }))} />
            <Input placeholder="产品名称 *" value={productForm.productName || ''} onChange={(e) => setProductForm((p) => ({ ...p, productName: e.target.value }))} />
            <Input placeholder="单位（套/年/人天）" value={productForm.unit || ''} onChange={(e) => setProductForm((p) => ({ ...p, unit: e.target.value }))} />
            <Input type="number" placeholder="标准价格" value={String(productForm.standardPrice ?? 0)} onChange={(e) => setProductForm((p) => ({ ...p, standardPrice: Number(e.target.value) }))} />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setProductOpen(false)}>取消</Button>
            <Button disabled={!productForm.productCode?.trim() || !productForm.productName?.trim()} onClick={() => saveProductMutation.mutate(productForm)}>
              保存产品
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增价目表 */}
      <Dialog open={bookOpen} onOpenChange={setBookOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>新增价目表</DialogTitle>
          </DialogHeader>
          <div className="space-y-3">
            <Input placeholder="价目表名称 *" value={bookForm.bookName || ''} onChange={(e) => setBookForm((p) => ({ ...p, bookName: e.target.value }))} />
            <Input placeholder="币种（默认 CNY）" value={bookForm.currency || 'CNY'} onChange={(e) => setBookForm((p) => ({ ...p, currency: e.target.value }))} />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setBookOpen(false)}>取消</Button>
            <Button disabled={!bookForm.bookName?.trim()} onClick={() => saveBookMutation.mutate(bookForm)}>保存价目表</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 价目表明细抽屉 */}
      <Sheet
        open={Boolean(selectedBook)}
        onOpenChange={(open) => {
          if (!open) {
            setSelectedBook(null);
            setEntryForm({ productId: '', listPrice: '', minDiscountRate: '80' });
          }
        }}
      >
        <SheetContent side="right" size="md">
          <SheetHeader>
            <SheetTitle>{selectedBook?.bookName} · 产品定价明细</SheetTitle>
            <SheetDescription>配置此价目表下各产品的执行单价与最低折扣红线（0~100%）。</SheetDescription>
          </SheetHeader>

          <div className="flex-1 space-y-4 overflow-y-auto px-5 py-4">
            <div className="space-y-3 rounded-[10px] border border-border bg-muted/20 p-3.5">
              <div className="space-y-1">
                <label className="block text-xs font-medium text-muted-foreground">选择产品</label>
                <Select
                  value={entryForm.productId}
                  onValueChange={(v) => {
                    if (!v) return;
                    const existing = (entriesQuery.data ?? []).find((e) => String(e.productId) === v);
                    const picked = (pickerProductsQuery.data?.items ?? productsQuery.data?.items ?? []).find(
                      (prod) => String(prod.productId) === v,
                    );
                    setEntryForm({
                      productId: v,
                      listPrice:
                        existing?.listPrice != null
                          ? String(existing.listPrice)
                          : picked?.standardPrice != null
                            ? String(picked.standardPrice)
                            : '',
                      minDiscountRate:
                        existing?.minDiscountRate != null ? String(existing.minDiscountRate) : '80',
                    });
                  }}
                >
                  <SelectTrigger>
                    <SelectValue placeholder="请选择需要配置定价的产品" />
                  </SelectTrigger>
                  <SelectContent>
                    {(pickerProductsQuery.data?.items ?? productsQuery.data?.items ?? []).map((prod) => (
                      <SelectItem key={prod.productId} value={String(prod.productId)}>
                        {prod.productName} ({prod.productCode})
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-12 sm:items-end">
                <div className="space-y-1 sm:col-span-5">
                  <label className="block text-xs font-medium text-muted-foreground">价目单价（元）</label>
                  <Input
                    type="number"
                    min={0}
                    step="0.01"
                    placeholder="如 1000.00"
                    value={entryForm.listPrice}
                    onChange={(e) => setEntryForm((p) => ({ ...p, listPrice: e.target.value }))}
                  />
                </div>
                <div className="space-y-1 sm:col-span-4">
                  <label className="block text-xs font-medium text-muted-foreground">最低折扣红线（%）</label>
                  <Input
                    type="number"
                    min={0}
                    max={100}
                    step="1"
                    placeholder="0~100，如 80"
                    value={entryForm.minDiscountRate}
                    onChange={(e) => setEntryForm((p) => ({ ...p, minDiscountRate: e.target.value }))}
                  />
                </div>
                <div className="sm:col-span-3">
                  <Button
                    className="w-full"
                    disabled={!entryForm.productId || entryForm.listPrice === '' || !selectedBook || saveEntryMutation.isPending}
                    onClick={() => {
                      if (!selectedBook) return;
                      const price = Number(entryForm.listPrice);
                      const discount = entryForm.minDiscountRate === '' ? 70 : Number(entryForm.minDiscountRate);
                      if (!Number.isFinite(price) || price < 0) {
                        toast({ message: '价目单价必须为不小于 0 的数字', state: 'error' });
                        return;
                      }
                      if (!Number.isFinite(discount) || discount < 0 || discount > 100) {
                        toast({ message: '最低折扣红线须在 0~100% 之间', state: 'error' });
                        return;
                      }
                      saveEntryMutation.mutate({
                        bookId: selectedBook.priceBookId,
                        payload: {
                          productId: Number(entryForm.productId),
                          listPrice: price,
                          minDiscountRate: discount,
                          currency: selectedBook.currency || 'CNY',
                        },
                      });
                    }}
                  >
                    添加/覆盖
                  </Button>
                </div>
              </div>
            </div>

            <CrmTable
              columns={entryColumns}
              data={entriesQuery.data ?? []}
              rowKey={(r) => r.entryId ?? `${r.priceBookId}-${r.productId}`}
              loading={entriesQuery.isLoading}
            />
          </div>
        </SheetContent>
      </Sheet>
    </div>
  );
}

export default CrmProductPricePage;
