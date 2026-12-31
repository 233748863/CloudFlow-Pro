import * as React from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useAuth } from '@/context/AuthContext';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconAlertTriangle,
  IconArrowBackUp,
  IconBan,
  IconCar,
  IconEdit,
  IconEye,
  IconGasStation,
  IconPlus,
  IconReceipt,
  IconRefresh,
  IconSearch,
  IconTool,
  IconTrash,
  IconTruckDelivery,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatMoney, getStatusMeta, type BadgeTone as OaBadgeTone, type StatusMeta } from '@/services/oa/common';
import {
  oaVehicleApi,
  type VehicleExpenseVO,
  type VehicleFuelLogVO,
  type VehicleMaintenanceVO,
  type VehicleUsageVO,
  type VehicleVO,
  type VehicleViolationVO,
} from '@/services/oa/vehicle';

type MainTab = 'usage' | 'vehicles' | 'records';
type RecordSubTab = 'expense' | 'maintenance' | 'fuel' | 'violation';

const VEHICLE_STATUS_META: Record<string, StatusMeta> = {
  '1': { label: '空闲可用', tone: 'success' },
  '2': { label: '已预约', tone: 'info' },
  '3': { label: '使用中', tone: 'brand' },
  '4': { label: '维修中', tone: 'warning' },
  '5': { label: '已报废', tone: 'danger' },
  AVAILABLE: { label: '空闲可用', tone: 'success' },
  IDLE: { label: '空闲可用', tone: 'success' },
  BOOKED: { label: '已预约', tone: 'info' },
  IN_USE: { label: '使用中', tone: 'brand' },
  DISPATCHED: { label: '已派车', tone: 'brand' },
  MAINTENANCE: { label: '维保中', tone: 'warning' },
  REPAIRING: { label: '维修中', tone: 'warning' },
  DISABLED: { label: '已停用', tone: 'neutral' },
  SCRAPPED: { label: '已报废', tone: 'danger' },
};

const MAINTENANCE_TYPE_LABELS: Record<string, string> = {
  MAINTENANCE: '常规保养',
  REGULAR: '常规保养',
  INSPECTION: '年检检测',
  REPAIR: '故障维修',
  EMERGENCY: '紧急抢修',
  OTHER: '其他维保',
};

const VEHICLE_PROFILE_META: Record<string, { label: string; isMoney?: boolean; suffix?: string }> = {
  expenseAmount30d: { label: '近30天车务费用', isMoney: true },
  expenseAmount90d: { label: '近90天车务费用', isMoney: true },
  tripDistance30d: { label: '近30天行驶里程', suffix: ' km' },
  costPerKm30d: { label: '近30天单公里成本', isMoney: true, suffix: '/km' },
};

const VIOLATION_STATUS_META: Record<string, StatusMeta> = {
  UNHANDLED: { label: '待处理', tone: 'danger' },
  PENDING: { label: '待处理', tone: 'warning' },
  HANDLED: { label: '已处理', tone: 'success' },
  PAID: { label: '已缴款', tone: 'success' },
};

function toBadgeTone(tone?: OaBadgeTone): BadgeTone {
  if (!tone) return 'neutral';
  return tone === 'brand' ? 'purple' : tone;
}

function upper(s?: string | null): string {
  return (s || '').toUpperCase();
}

function canDispatchUsage(status?: string | null): boolean {
  const s = upper(status);
  return s === 'APPROVED' || s === 'PENDING_DISPATCH';
}

function canReturnUsage(status?: string | null): boolean {
  const s = upper(status);
  return s === 'DISPATCHED' || s === 'IN_USE';
}

function canCancelUsage(status?: string | null): boolean {
  const s = upper(status);
  return s === 'DRAFT' || s === 'PENDING' || s === 'APPROVING' || s === 'SUBMITTED' || s === 'APPROVED';
}

export default function VehicleCenterPage({ defaultTab = 'usage' }: { defaultTab?: MainTab } = {}) {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuth();
  const canManageVehicles = hasPermission(['oa:vehicle:add', 'oa:vehicle:edit', 'oa:vehicle:list']);
  const allowedTabs = React.useMemo<readonly MainTab[]>(
    () => (canManageVehicles ? (['usage', 'vehicles', 'records'] as const) : (['usage'] as const)),
    [canManageVehicles],
  );
  const [tab, setTab] = useRouteTab<MainTab>(defaultTab, allowedTabs);
  const [recordSubTab, setRecordSubTab] = React.useState<RecordSubTab>('expense');
  const [keyword, setKeyword] = React.useState('');
  const [statusFilter, setStatusFilter] = React.useState('ALL');
  const [vehicleFilter, setVehicleFilter] = React.useState('ALL');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);

  // 详情抽屉
  const [selectedUsage, setSelectedUsage] = React.useState<VehicleUsageVO | null>(null);
  const [selectedVehicle, setSelectedVehicle] = React.useState<VehicleVO | null>(null);

  // 发起用车申请弹窗（提交后进入统一审批流，无直接审批按钮）
  const [usageDialogOpen, setUsageDialogOpen] = React.useState(false);
  const [usageForm, setUsageForm] = React.useState({
    vehicleId: '',
    purpose: '',
    destination: '',
    startTime: '',
    endTime: '',
    passengerCount: '1',
    remark: '',
  });

  // 调度派车弹窗
  const [dispatchTarget, setDispatchTarget] = React.useState<VehicleUsageVO | null>(null);
  const [dispatchForm, setDispatchForm] = React.useState({
    vehicleId: '',
    driverName: '',
    startMileage: '',
    remark: '',
  });

  // 归还还车弹窗
  const [returnTarget, setReturnTarget] = React.useState<VehicleUsageVO | null>(null);
  const [returnForm, setReturnForm] = React.useState({
    endMileage: '',
    returnLocation: '',
    remark: '',
  });

  // 车辆档案弹窗
  const [vehicleDialogOpen, setVehicleDialogOpen] = React.useState(false);
  const [editingVehicle, setEditingVehicle] = React.useState<VehicleVO | null>(null);
  const [vehicleForm, setVehicleForm] = React.useState({
    plateNumber: '',
    brand: '',
    model: '',
    color: '',
    seats: '5',
    fuelType: 'GASOLINE',
    currentMileage: '0',
    status: 'AVAILABLE',
    insuranceExpireDate: '',
    inspectionExpireDate: '',
    remark: '',
  });

  // 车务记录新增弹窗
  const [recordDialogOpen, setRecordDialogOpen] = React.useState(false);
  const [expenseForm, setExpenseForm] = React.useState({
    vehicleId: '',
    expenseType: 'TOLL',
    amount: '',
    expenseDate: '',
    description: '',
  });
  const [maintenanceForm, setMaintenanceForm] = React.useState({
    vehicleId: '',
    maintenanceType: 'REGULAR',
    maintenanceDate: '',
    cost: '',
    vendor: '',
    description: '',
  });
  const [fuelForm, setFuelForm] = React.useState({
    vehicleId: '',
    fuelDate: '',
    liters: '',
    unitPrice: '',
    totalAmount: '',
    startMileage: '',
    endMileage: '',
  });
  const [violationForm, setViolationForm] = React.useState({
    vehicleId: '',
    violationDate: '',
    location: '',
    fineAmount: '',
    deductPoints: '0',
    status: 'UNHANDLED',
    description: '',
  });

  const statsQuery = useQuery({
    queryKey: ['oa-vehicle-stats'],
    queryFn: () => oaVehicleApi.getStats(),
  });

  const availableVehiclesQuery = useQuery({
    queryKey: ['oa-vehicles-available'],
    queryFn: () => oaVehicleApi.listAvailable(),
  });

  const allVehiclesOptionsQuery = useQuery({
    queryKey: ['oa-vehicles-all-options'],
    queryFn: () => oaVehicleApi.listVehicles({ pageNum: 1, pageSize: 200 }),
  });

  const queryParams = React.useMemo(
    () => ({
      pageNum,
      pageSize,
      keyword: keyword.trim() || undefined,
      status: statusFilter === 'ALL' ? undefined : statusFilter,
      vehicleId: vehicleFilter === 'ALL' ? undefined : Number(vehicleFilter),
    }),
    [pageNum, pageSize, keyword, statusFilter, vehicleFilter],
  );

  const usagesQuery = useQuery({
    queryKey: ['oa-vehicle-usages', queryParams],
    queryFn: () => oaVehicleApi.listUsages(queryParams),
    enabled: tab === 'usage',
  });

  const vehiclesQuery = useQuery({
    queryKey: ['oa-vehicles', queryParams],
    queryFn: () => oaVehicleApi.listVehicles(queryParams),
    enabled: tab === 'vehicles',
  });

  const vehicleProfileQuery = useQuery({
    queryKey: ['oa-vehicle-profile', selectedVehicle?.vehicleId],
    queryFn: () => oaVehicleApi.getProfile(selectedVehicle!.vehicleId),
    enabled: Boolean(selectedVehicle?.vehicleId),
  });

  const expensesQuery = useQuery({
    queryKey: ['oa-vehicle-expenses', queryParams],
    queryFn: () => oaVehicleApi.listExpenses(queryParams),
    enabled: tab === 'records' && recordSubTab === 'expense',
  });

  const maintenanceQuery = useQuery({
    queryKey: ['oa-vehicle-maintenance', queryParams],
    queryFn: () => oaVehicleApi.listMaintenance(queryParams),
    enabled: tab === 'records' && recordSubTab === 'maintenance',
  });

  const fuelQuery = useQuery({
    queryKey: ['oa-vehicle-fuel', queryParams],
    queryFn: () => oaVehicleApi.listFuelLogs(queryParams),
    enabled: tab === 'records' && recordSubTab === 'fuel',
  });

  const violationQuery = useQuery({
    queryKey: ['oa-vehicle-violations', queryParams],
    queryFn: () => oaVehicleApi.listViolations(queryParams),
    enabled: tab === 'records' && recordSubTab === 'violation',
  });

  const invalidateAll = React.useCallback(() => {
    void queryClient.invalidateQueries({ queryKey: ['oa-vehicle-stats'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-vehicles-available'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-vehicles-all-options'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-vehicle-usages'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-vehicles'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-vehicle-expenses'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-vehicle-maintenance'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-vehicle-fuel'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-vehicle-violations'] });
  }, [queryClient]);

  const actionMutation = useMutation({
    mutationFn: async (fn: () => Promise<unknown>) => fn(),
    onSuccess: () => invalidateAll(),
    onError: (err) => toast.error(getErrorMessage(err, '操作失败')),
  });

  const vehicleOptions = allVehiclesOptionsQuery.data?.items ?? [];

  const handleSubmitUsage = () => {
    if (!usageForm.purpose.trim()) {
      toast.warning('请填写用车事由');
      return;
    }
    if (!usageForm.destination.trim()) {
      toast.warning('请填写目的地');
      return;
    }
    actionMutation.mutate(
      () =>
        oaVehicleApi.submitUsage({
          vehicleId: usageForm.vehicleId ? Number(usageForm.vehicleId) : undefined,
          purpose: usageForm.purpose.trim(),
          destination: usageForm.destination.trim(),
          startTime: usageForm.startTime || undefined,
          endTime: usageForm.endTime || undefined,
          passengerCount: Math.max(1, Number(usageForm.passengerCount) || 1),
          remark: usageForm.remark.trim() || undefined,
        }),
      {
        onSuccess: () => {
          toast.success('用车申请已提交，已进入统一审批流程');
          setUsageDialogOpen(false);
          setUsageForm({
            vehicleId: '',
            purpose: '',
            destination: '',
            startTime: '',
            endTime: '',
            passengerCount: '1',
            remark: '',
          });
        },
      },
    );
  };

  const openDispatchDialog = (row: VehicleUsageVO) => {
    setDispatchTarget(row);
    setDispatchForm({
      vehicleId: row.vehicleId ? String(row.vehicleId) : '',
      driverName: row.driverName || '',
      startMileage: row.startMileage !== undefined ? String(row.startMileage) : '',
      remark: '',
    });
  };

  const handleConfirmDispatch = () => {
    if (!dispatchTarget) return;
    if (!dispatchForm.vehicleId) {
      toast.warning('请选择调度分配的车辆');
      return;
    }
    actionMutation.mutate(
      () =>
        oaVehicleApi.dispatchUsage(dispatchTarget.usageId, {
          vehicleId: Number(dispatchForm.vehicleId),
          driverName: dispatchForm.driverName.trim() || undefined,
          startMileage: dispatchForm.startMileage ? Number(dispatchForm.startMileage) : undefined,
          remark: dispatchForm.remark.trim() || undefined,
        }),
      {
        onSuccess: () => {
          toast.success('已完成派车调度');
          setDispatchTarget(null);
          setSelectedUsage(null);
        },
      },
    );
  };

  const openReturnDialog = (row: VehicleUsageVO) => {
    setReturnTarget(row);
    setReturnForm({
      endMileage: row.startMileage !== undefined ? String(row.startMileage) : '',
      returnLocation: '',
      remark: '',
    });
  };

  const handleConfirmReturn = () => {
    if (!returnTarget) return;
    actionMutation.mutate(
      () =>
        oaVehicleApi.returnVehicle(returnTarget.usageId, {
          endMileage: returnForm.endMileage ? Number(returnForm.endMileage) : undefined,
          returnLocation: returnForm.returnLocation.trim() || undefined,
          remark: returnForm.remark.trim() || undefined,
        }),
      {
        onSuccess: () => {
          toast.success('已登记还车');
          setReturnTarget(null);
          setSelectedUsage(null);
        },
      },
    );
  };

  const openVehicleForm = (item?: VehicleVO) => {
    if (item) {
      setEditingVehicle(item);
      setVehicleForm({
        plateNumber: item.plateNumber || '',
        brand: item.brand || '',
        model: item.model || '',
        color: item.color || '',
        seats: item.seats ? String(item.seats) : '5',
        fuelType: item.fuelType || 'GASOLINE',
        currentMileage: item.currentMileage !== undefined ? String(item.currentMileage) : '0',
        status: item.status || 'AVAILABLE',
        insuranceExpireDate: item.insuranceExpireDate || '',
        inspectionExpireDate: item.inspectionExpireDate || '',
        remark: item.remark || '',
      });
    } else {
      setEditingVehicle(null);
      setVehicleForm({
        plateNumber: '',
        brand: '',
        model: '',
        color: '',
        seats: '5',
        fuelType: 'GASOLINE',
        currentMileage: '0',
        status: 'AVAILABLE',
        insuranceExpireDate: '',
        inspectionExpireDate: '',
        remark: '',
      });
    }
    setVehicleDialogOpen(true);
  };

  const handleSaveVehicle = () => {
    if (!vehicleForm.plateNumber.trim()) {
      toast.warning('请输入车牌号');
      return;
    }
    const payload: Partial<VehicleVO> = {
      ...(editingVehicle ? { vehicleId: editingVehicle.vehicleId, version: editingVehicle.version } : {}),
      plateNumber: vehicleForm.plateNumber.trim(),
      brand: vehicleForm.brand.trim() || undefined,
      model: vehicleForm.model.trim() || undefined,
      color: vehicleForm.color.trim() || undefined,
      seats: Number(vehicleForm.seats) || 5,
      fuelType: vehicleForm.fuelType,
      currentMileage: Number(vehicleForm.currentMileage) || 0,
      status: vehicleForm.status,
      insuranceExpireDate: vehicleForm.insuranceExpireDate || undefined,
      inspectionExpireDate: vehicleForm.inspectionExpireDate || undefined,
      remark: vehicleForm.remark.trim() || undefined,
    };
    actionMutation.mutate(
      () => (editingVehicle ? oaVehicleApi.updateVehicle(payload) : oaVehicleApi.createVehicle(payload)),
      {
        onSuccess: () => {
          toast.success(editingVehicle ? '车辆档案已更新' : '车辆档案已创建');
          setVehicleDialogOpen(false);
        },
      },
    );
  };

  const handleSaveRecord = () => {
    if (recordSubTab === 'expense') {
      if (!expenseForm.vehicleId || !expenseForm.amount) {
        toast.warning('请选择车辆并填写费用金额');
        return;
      }
      actionMutation.mutate(
        () =>
          oaVehicleApi.addExpense({
            vehicleId: Number(expenseForm.vehicleId),
            expenseType: expenseForm.expenseType,
            amount: Number(expenseForm.amount),
            expenseDate: expenseForm.expenseDate || undefined,
            description: expenseForm.description.trim() || undefined,
          }),
        {
          onSuccess: () => {
            toast.success('车务费用已登记');
            setRecordDialogOpen(false);
            setExpenseForm({ vehicleId: '', expenseType: 'TOLL', amount: '', expenseDate: '', description: '' });
          },
        },
      );
      return;
    }
    if (recordSubTab === 'maintenance') {
      if (!maintenanceForm.vehicleId || !maintenanceForm.cost) {
        toast.warning('请选择车辆并填写维保费用');
        return;
      }
      actionMutation.mutate(
        () =>
          oaVehicleApi.addMaintenance({
            vehicleId: Number(maintenanceForm.vehicleId),
            maintenanceType: maintenanceForm.maintenanceType,
            maintenanceDate: maintenanceForm.maintenanceDate || undefined,
            cost: Number(maintenanceForm.cost),
            vendor: maintenanceForm.vendor.trim() || undefined,
            description: maintenanceForm.description.trim() || undefined,
          }),
        {
          onSuccess: () => {
            toast.success('维保记录已登记');
            setRecordDialogOpen(false);
            setMaintenanceForm({
              vehicleId: '',
              maintenanceType: 'REGULAR',
              maintenanceDate: '',
              cost: '',
              vendor: '',
              description: '',
            });
          },
        },
      );
      return;
    }
    if (recordSubTab === 'fuel') {
      if (!fuelForm.vehicleId || !fuelForm.liters) {
        toast.warning('请选择车辆并填写加油升数');
        return;
      }
      const liters = Number(fuelForm.liters);
      const unitPrice = fuelForm.unitPrice ? Number(fuelForm.unitPrice) : undefined;
      const totalAmount = fuelForm.totalAmount
        ? Number(fuelForm.totalAmount)
        : unitPrice
          ? Number((liters * unitPrice).toFixed(2))
          : undefined;
      actionMutation.mutate(
        () =>
          oaVehicleApi.addFuelLog({
            vehicleId: Number(fuelForm.vehicleId),
            fuelDate: fuelForm.fuelDate || undefined,
            liters,
            unitPrice,
            totalAmount,
            startMileage: fuelForm.startMileage ? Number(fuelForm.startMileage) : undefined,
            endMileage: fuelForm.endMileage ? Number(fuelForm.endMileage) : undefined,
          }),
        {
          onSuccess: () => {
            toast.success('油耗记录已登记');
            setRecordDialogOpen(false);
            setFuelForm({
              vehicleId: '',
              fuelDate: '',
              liters: '',
              unitPrice: '',
              totalAmount: '',
              startMileage: '',
              endMileage: '',
            });
          },
        },
      );
      return;
    }
    if (!violationForm.vehicleId || !violationForm.location.trim()) {
      toast.warning('请选择车辆并填写违章地点');
      return;
    }
    actionMutation.mutate(
      () =>
        oaVehicleApi.addViolation({
          vehicleId: Number(violationForm.vehicleId),
          violationDate: violationForm.violationDate || undefined,
          location: violationForm.location.trim(),
          fineAmount: violationForm.fineAmount ? Number(violationForm.fineAmount) : 0,
          deductPoints: violationForm.deductPoints ? Number(violationForm.deductPoints) : 0,
          status: violationForm.status,
          description: violationForm.description.trim() || undefined,
        }),
      {
        onSuccess: () => {
          toast.success('违章记录已登记');
          setRecordDialogOpen(false);
          setViolationForm({
            vehicleId: '',
            violationDate: '',
            location: '',
            fineAmount: '',
            deductPoints: '0',
            status: 'UNHANDLED',
            description: '',
          });
        },
      },
    );
  };

  // 列定义：用车申请与调度（严禁任何直接审批操作按钮）
  const usageColumns: DataTableColumn<VehicleUsageVO>[] = [
    {
      key: 'purpose',
      title: '事由 / 目的地',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.purpose || '-'}</div>
          <div className="truncate text-xs text-muted-foreground">目的地：{row.destination || '-'}</div>
        </div>
      ),
    },
    {
      key: 'vehicle',
      title: '分配车辆 / 司机',
      width: 150,
      render: (row) => (
        <div className="text-xs">
          <div className="font-medium text-foreground">{row.plateNumber || '待调度分配'}</div>
          <div className="text-muted-foreground">
            {row.driverName ? `司机：${row.driverName}` : `${row.passengerCount ?? 1}人乘车`}
          </div>
        </div>
      ),
    },
    {
      key: 'applicant',
      title: '申请人',
      width: 110,
      render: (row) => <span className="text-xs text-foreground">{row.applicantName || '-'}</span>,
    },
    {
      key: 'time',
      title: '用车时段',
      width: 185,
      render: (row) => (
        <div className="text-xs tabular-nums text-muted-foreground">
          <div>起：{row.startTime || '-'}</div>
          <div>止：{row.endTime || '-'}</div>
        </div>
      ),
    },
    {
      key: 'mileage',
      title: '里程 (km)',
      width: 120,
      render: (row) => (
        <span className="text-xs tabular-nums text-muted-foreground">
          {row.startMileage ?? '-'} → {row.endMileage ?? '-'}
        </span>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 100,
      render: (row) => {
        const meta = getStatusMeta(row.status, VEHICLE_STATUS_META);
        return <Badge tone={toBadgeTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '调度操作',
      width: 210,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          <Button size="xs" variant="ghost" onClick={() => setSelectedUsage(row)}>
            <IconEye className="size-3.5" stroke={1.75} />
          </Button>
          {canDispatchUsage(row.status) ? (
            <Button size="xs" variant="outline" onClick={() => openDispatchDialog(row)}>
              <IconTruckDelivery className="size-3.5" stroke={1.75} />
              派车
            </Button>
          ) : null}
          {canReturnUsage(row.status) ? (
            <Button size="xs" variant="outline" onClick={() => openReturnDialog(row)}>
              <IconArrowBackUp className="size-3.5" stroke={1.75} />
              还车
            </Button>
          ) : null}
          {canCancelUsage(row.status) ? (
            <Button
              size="xs"
              variant="ghost"
              onClick={() =>
                actionMutation.mutate(() => oaVehicleApi.cancelUsage(row.usageId), {
                  onSuccess: () => toast.success('用车申请已取消'),
                })
              }
            >
              <IconBan className="size-3.5" stroke={1.75} />
              取消
            </Button>
          ) : null}
        </div>
      ),
    },
  ];

  // 列定义：车辆档案
  const vehicleColumns: DataTableColumn<VehicleVO>[] = [
    {
      key: 'plateNumber',
      title: '车牌号 / 车型',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.plateNumber}</div>
          <div className="truncate text-xs text-muted-foreground">
            {[row.brand, row.model, row.color].filter(Boolean).join(' · ') || '-'}
          </div>
        </div>
      ),
    },
    {
      key: 'spec',
      title: '座位数 / 能源',
      width: 130,
      render: (row) => (
        <span className="text-xs text-muted-foreground">
          {row.seats ?? '-'}座 · {row.fuelType || '-'}
        </span>
      ),
    },
    {
      key: 'mileage',
      title: '当前里程',
      width: 120,
      align: 'right',
      render: (row) => (
        <span className="text-xs font-medium tabular-nums text-foreground">
          {row.currentMileage !== undefined ? `${row.currentMileage.toLocaleString()} km` : '-'}
        </span>
      ),
    },
    {
      key: 'expire',
      title: '保险 / 年检到期',
      width: 175,
      render: (row) => (
        <div className="text-xs tabular-nums text-muted-foreground">
          <div>保险：{row.insuranceExpireDate || '-'}</div>
          <div>年检：{row.inspectionExpireDate || '-'}</div>
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 100,
      render: (row) => {
        const meta = getStatusMeta(row.status, VEHICLE_STATUS_META);
        return <Badge tone={toBadgeTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 130,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          <Button size="xs" variant="ghost" onClick={() => setSelectedVehicle(row)}>
            <IconEye className="size-3.5" stroke={1.75} />
          </Button>
          <Button size="xs" variant="ghost" onClick={() => openVehicleForm(row)}>
            <IconEdit className="size-3.5" stroke={1.75} />
          </Button>
          <Button
            size="xs"
            variant="ghost"
            onClick={() =>
              actionMutation.mutate(() => oaVehicleApi.deleteVehicles([row.vehicleId]), {
                onSuccess: () => toast.success('车辆档案已删除'),
              })
            }
          >
            <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
          </Button>
        </div>
      ),
    },
  ];

  // 列定义：车务费用
  const expenseColumns: DataTableColumn<VehicleExpenseVO>[] = [
    { key: 'plate', title: '车牌号', width: 130, render: (r) => <span className="font-medium">{r.plateNumber || `#${r.vehicleId}`}</span> },
    { key: 'type', title: '费用类型', width: 120, render: (r) => <Badge tone="info">{r.expenseType || '-'}</Badge> },
    { key: 'amount', title: '金额', width: 130, align: 'right', render: (r) => <span className="font-medium tabular-nums">{formatMoney(r.amount)}</span> },
    { key: 'date', title: '发生日期', width: 130, render: (r) => <span className="text-xs tabular-nums text-muted-foreground">{r.expenseDate || '-'}</span> },
    { key: 'desc', title: '说明', render: (r) => <span className="text-xs text-muted-foreground">{r.description || '-'}</span> },
  ];

  // 列定义：维修保养
  const maintenanceColumns: DataTableColumn<VehicleMaintenanceVO>[] = [
    { key: 'plate', title: '车牌号', width: 130, render: (r) => <span className="font-medium">{r.plateNumber || `#${r.vehicleId}`}</span> },
    {
      key: 'type',
      title: '维保类型',
      width: 120,
      render: (r) => {
        const key = (r.maintenanceType || '').toUpperCase();
        return <Badge tone="warning">{MAINTENANCE_TYPE_LABELS[key] ?? r.maintenanceType ?? '-'}</Badge>;
      },
    },
    { key: 'cost', title: '费用', width: 120, align: 'right', render: (r) => <span className="font-medium tabular-nums">{formatMoney(r.cost)}</span> },
    { key: 'vendor', title: '服务商', width: 160, render: (r) => <span className="text-xs">{r.vendor || '-'}</span> },
    { key: 'date', title: '维保日期', width: 120, render: (r) => <span className="text-xs tabular-nums text-muted-foreground">{r.maintenanceDate || '-'}</span> },
    { key: 'desc', title: '说明', render: (r) => <span className="text-xs text-muted-foreground">{r.description || '-'}</span> },
  ];

  // 列定义：油耗记录
  const fuelColumns: DataTableColumn<VehicleFuelLogVO>[] = [
    { key: 'plate', title: '车牌号', width: 130, render: (r) => <span className="font-medium">{r.plateNumber || `#${r.vehicleId}`}</span> },
    { key: 'date', title: '加油日期', width: 120, render: (r) => <span className="text-xs tabular-nums text-muted-foreground">{r.fuelDate || '-'}</span> },
    { key: 'liters', title: '加油量 / 单价', width: 140, render: (r) => <span className="text-xs tabular-nums">{r.liters ?? 0} L · {formatMoney(r.unitPrice)}</span> },
    { key: 'total', title: '总金额', width: 120, align: 'right', render: (r) => <span className="font-medium tabular-nums">{formatMoney(r.totalAmount)}</span> },
    { key: 'mileage', title: '行驶里程', width: 160, render: (r) => <span className="text-xs tabular-nums text-muted-foreground">{r.startMileage ?? '-'} → {r.endMileage ?? '-'} ({r.driveDistance ?? '-'} km)</span> },
    { key: 'rate', title: '百公里油耗', width: 110, align: 'right', render: (r) => <Badge tone="neutral">{r.fuelPer100km !== undefined ? `${r.fuelPer100km} L` : '-'}</Badge> },
  ];

  // 列定义：违章记录
  const violationColumns: DataTableColumn<VehicleViolationVO>[] = [
    { key: 'plate', title: '车牌号', width: 130, render: (r) => <span className="font-medium">{r.plateNumber || `#${r.vehicleId}`}</span> },
    { key: 'date', title: '违章日期', width: 120, render: (r) => <span className="text-xs tabular-nums text-muted-foreground">{r.violationDate || '-'}</span> },
    { key: 'location', title: '违章地点', width: 180, render: (r) => <span className="text-xs text-foreground">{r.location || '-'}</span> },
    { key: 'fine', title: '罚款 / 扣分', width: 140, render: (r) => <span className="text-xs tabular-nums">{formatMoney(r.fineAmount)} · -{r.deductPoints ?? 0}分</span> },
    {
      key: 'status',
      title: '状态',
      width: 96,
      render: (r) => {
        const meta = getStatusMeta(r.status, VIOLATION_STATUS_META);
        return <Badge tone={toBadgeTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    { key: 'desc', title: '违章说明', render: (r) => <span className="text-xs text-muted-foreground">{r.description || '-'}</span> },
  ];

  const stats = statsQuery.data;
  const kpiCards = [
    { label: '车辆总数', value: String(stats?.total ?? 0), tone: 'neutral' as const },
    { label: '空闲可用', value: String(stats?.available ?? 0), tone: 'success' as const },
    { label: '使用中', value: String(stats?.inUse ?? 0), tone: 'purple' as const },
    { label: '维保中', value: String(stats?.maintenance ?? 0), tone: 'warning' as const },
    { label: '近30天用车', value: `${stats?.usage30d ?? 0} 次`, tone: 'info' as const },
    { label: '近30天车务费用', value: formatMoney(stats?.expense30d), tone: 'danger' as const },
  ];

  const primaryAction = () => {
    if (tab === 'vehicles') {
      openVehicleForm();
      return;
    }
    if (tab === 'records') {
      setRecordDialogOpen(true);
      return;
    }
    setUsageDialogOpen(true);
  };

  const primaryButtonText =
    tab === 'vehicles'
      ? '新增车辆'
      : tab === 'records'
        ? recordSubTab === 'expense'
          ? '登记费用'
          : recordSubTab === 'maintenance'
            ? '登记维保'
            : recordSubTab === 'fuel'
              ? '登记油耗'
              : '登记违章'
        : '发起用车申请';

  return (
    <div className="flex min-h-0 flex-1 flex-col bg-background">
      <PageHeader
        title="公务车辆与车务中心"
        badge={<Badge tone="info">可用 {stats?.available ?? 0} / {stats?.total ?? 0}</Badge>}
        actions={
          <>
            <Button size="sm" onClick={primaryAction}>
              <IconPlus className="size-3.5" stroke={1.75} />
              {primaryButtonText}
            </Button>
            <Button size="sm" variant="outline" onClick={invalidateAll}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
          </>
        }
        filterBar={
          <div className="flex w-full flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative w-60">
                <IconSearch
                  className="pointer-events-none absolute left-2.5 top-2 size-4 text-muted-foreground"
                  stroke={1.75}
                />
                <Input
                  value={keyword}
                  onChange={(e) => {
                    setKeyword(e.target.value);
                    setPageNum(1);
                  }}
                  placeholder="搜索车牌号、事由、目的地、司机…"
                  className="pl-8"
                />
              </div>
              {tab === 'records' ? (
                <Select
                  value={vehicleFilter}
                  onValueChange={(v) => {
                    setVehicleFilter(String(v ?? 'ALL'));
                    setPageNum(1);
                  }}
                >
                  <SelectTrigger className="w-40">
                    <SelectValue placeholder="全部车辆" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="ALL">全部车辆</SelectItem>
                    {vehicleOptions.map((v) => (
                      <SelectItem key={v.vehicleId} value={String(v.vehicleId)}>
                        {v.plateNumber}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              ) : (
                <Select
                  value={statusFilter}
                  onValueChange={(v) => {
                    setStatusFilter(String(v ?? 'ALL'));
                    setPageNum(1);
                  }}
                >
                  <SelectTrigger className="w-36">
                    <SelectValue placeholder="全部状态" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="ALL">全部状态</SelectItem>
                    <SelectItem value="APPROVING">审批中</SelectItem>
                    <SelectItem value="APPROVED">已通过</SelectItem>
                    <SelectItem value="DISPATCHED">已派车</SelectItem>
                    <SelectItem value="IN_USE">使用中</SelectItem>
                    <SelectItem value="RETURNED">已还车</SelectItem>
                    <SelectItem value="AVAILABLE">空闲可用</SelectItem>
                    <SelectItem value="MAINTENANCE">维保中</SelectItem>
                    <SelectItem value="CANCELLED">已取消</SelectItem>
                  </SelectContent>
                </Select>
              )}
            </div>
            <div className="flex items-center gap-1.5 text-xs text-muted-foreground">
              <IconCar className="size-3.5" stroke={1.75} />
              <span>用车申请统一进入审批中心流转，通过后在此派车还车</span>
            </div>
          </div>
        }
      />

      {/* 顶部紧凑 KPI 条 */}
      <div className="grid shrink-0 grid-cols-2 gap-2 border-b border-border bg-muted/30 px-4 py-2.5 sm:grid-cols-3 lg:grid-cols-6">
        {kpiCards.map((item) => (
          <Card key={item.label} className="bg-card">
            <CardContent className="flex items-center justify-between px-3 py-2">
              <span className="text-xs text-muted-foreground">{item.label}</span>
              <Badge tone={item.tone} size="md">
                {item.value}
              </Badge>
            </CardContent>
          </Card>
        ))}
      </div>

      <Tabs
        value={tab}
        onValueChange={(v) => {
          setTab(String(v) as MainTab);
          setPageNum(1);
        }}
        className="flex min-h-0 flex-1 flex-col"
      >
        <TabsList>
          <TabsTrigger value="usage">用车申请与调度</TabsTrigger>
          {canManageVehicles ? <TabsTrigger value="vehicles">车辆档案</TabsTrigger> : null}
          {canManageVehicles ? <TabsTrigger value="records">车务费用维保油耗违章</TabsTrigger> : null}
        </TabsList>

        <TabsContent value="usage" className="flex min-h-0 flex-1 flex-col p-4">
          <DataTablePro
            className="min-h-0 flex-1"
            columns={usageColumns}
            data={usagesQuery.data?.items ?? []}
            rowKey={(row) => row.usageId}
            loading={usagesQuery.isLoading}
            pageNum={pageNum}
            pageSize={pageSize}
            total={usagesQuery.data?.total ?? 0}
            onPageChange={setPageNum}
            onPageSizeChange={(size) => {
              setPageSize(size);
              setPageNum(1);
            }}
            onRowClick={(row) => setSelectedUsage(row)}
            emptyTitle="暂无用车申请记录"
            emptyDescription="发起用车申请后将自动进入统一审批流，审批通过后可进行派车调度与还车登记"
          />
        </TabsContent>

        <TabsContent value="vehicles" className="flex min-h-0 flex-1 flex-col p-4">
          <DataTablePro
            className="min-h-0 flex-1"
            columns={vehicleColumns}
            data={vehiclesQuery.data?.items ?? []}
            rowKey={(row) => row.vehicleId}
            loading={vehiclesQuery.isLoading}
            pageNum={pageNum}
            pageSize={pageSize}
            total={vehiclesQuery.data?.total ?? 0}
            onPageChange={setPageNum}
            onPageSizeChange={(size) => {
              setPageSize(size);
              setPageNum(1);
            }}
            onRowClick={(row) => setSelectedVehicle(row)}
            emptyTitle="暂无车辆档案"
            emptyDescription="点击右上角新增车辆，维护车牌、里程及保险年检到期信息"
          />
        </TabsContent>

        <TabsContent value="records" className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <div className="flex shrink-0 flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-1.5">
              {(
                [
                  { key: 'expense', label: '车务费用', icon: IconReceipt },
                  { key: 'maintenance', label: '维修保养', icon: IconTool },
                  { key: 'fuel', label: '加油油耗', icon: IconGasStation },
                  { key: 'violation', label: '违章记录', icon: IconAlertTriangle },
                ] as const
              ).map((sub) => {
                const IconComp = sub.icon;
                const active = recordSubTab === sub.key;
                return (
                  <Button
                    key={sub.key}
                    size="sm"
                    variant={active ? 'default' : 'outline'}
                    onClick={() => {
                      setRecordSubTab(sub.key);
                      setPageNum(1);
                    }}
                  >
                    <IconComp className="size-3.5" stroke={1.75} />
                    {sub.label}
                  </Button>
                );
              })}
            </div>
          </div>

          {recordSubTab === 'expense' ? (
            <DataTablePro
              className="min-h-0 flex-1"
              columns={expenseColumns}
              data={expensesQuery.data?.items ?? []}
              rowKey={(row) => row.expenseId}
              loading={expensesQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={expensesQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => {
                setPageSize(size);
                setPageNum(1);
              }}
              emptyTitle="暂无车务费用记录"
            />
          ) : recordSubTab === 'maintenance' ? (
            <DataTablePro
              className="min-h-0 flex-1"
              columns={maintenanceColumns}
              data={maintenanceQuery.data?.items ?? []}
              rowKey={(row) => row.maintenanceId}
              loading={maintenanceQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={maintenanceQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => {
                setPageSize(size);
                setPageNum(1);
              }}
              emptyTitle="暂无维修保养记录"
            />
          ) : recordSubTab === 'fuel' ? (
            <DataTablePro
              className="min-h-0 flex-1"
              columns={fuelColumns}
              data={fuelQuery.data?.items ?? []}
              rowKey={(row) => row.fuelLogId}
              loading={fuelQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={fuelQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => {
                setPageSize(size);
                setPageNum(1);
              }}
              emptyTitle="暂无油耗记录"
            />
          ) : (
            <DataTablePro
              className="min-h-0 flex-1"
              columns={violationColumns}
              data={violationQuery.data?.items ?? []}
              rowKey={(row) => row.violationId}
              loading={violationQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={violationQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => {
                setPageSize(size);
                setPageNum(1);
              }}
              emptyTitle="暂无违章记录"
            />
          )}
        </TabsContent>
      </Tabs>

      {/* 用车详情抽屉（仅展示与调度/还车/取消，不提供直接审批） */}
      <DetailDrawer
        open={Boolean(selectedUsage)}
        onOpenChange={(open) => {
          if (!open) setSelectedUsage(null);
        }}
        approvalInstanceId={selectedUsage?.instanceId}
        onApprovalActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['oa', 'vehicle'] })}
        title={selectedUsage?.purpose || '用车申请详情'}
        description={selectedUsage ? `申请单 #${selectedUsage.usageId}` : undefined}
        headerExtra={
          selectedUsage ? (
            <Badge tone={toBadgeTone(getStatusMeta(selectedUsage.status, VEHICLE_STATUS_META).tone)} dot>
              {getStatusMeta(selectedUsage.status, VEHICLE_STATUS_META).label}
            </Badge>
          ) : null
        }
        footer={
          selectedUsage ? (
            <>
              {canDispatchUsage(selectedUsage.status) ? (
                <Button size="sm" onClick={() => openDispatchDialog(selectedUsage)}>
                  派车调度
                </Button>
              ) : null}
              {canReturnUsage(selectedUsage.status) ? (
                <Button size="sm" onClick={() => openReturnDialog(selectedUsage)}>
                  登记还车
                </Button>
              ) : null}
              {canCancelUsage(selectedUsage.status) ? (
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() =>
                    actionMutation.mutate(() => oaVehicleApi.cancelUsage(selectedUsage.usageId), {
                      onSuccess: () => {
                        toast.success('用车申请已取消');
                        setSelectedUsage(null);
                      },
                    })
                  }
                >
                  取消申请
                </Button>
              ) : null}
            </>
          ) : null
        }
      >
        {selectedUsage ? (
          <div className="grid grid-cols-2 gap-3 text-xs">
            <InfoCell label="申请人" value={selectedUsage.applicantName} />
            <InfoCell label="流程实例号" value={selectedUsage.instanceId || '统一审批流'} />
            <InfoCell label="分配车辆" value={selectedUsage.plateNumber || '待派车'} />
            <InfoCell label="司机" value={selectedUsage.driverName} />
            <InfoCell label="目的地" value={selectedUsage.destination} />
            <InfoCell label="乘车人数" value={selectedUsage.passengerCount ?? 1} />
            <InfoCell label="开始时间" value={selectedUsage.startTime} />
            <InfoCell label="结束时间" value={selectedUsage.endTime} />
            <InfoCell label="出车里程" value={selectedUsage.startMileage} />
            <InfoCell label="还车里程" value={selectedUsage.endMileage} />
            <InfoCell label="用车事由" value={selectedUsage.purpose} span2 />
            <InfoCell label="备注" value={selectedUsage.remark} span2 />
          </div>
        ) : null}
      </DetailDrawer>

      {/* 车辆档案详情抽屉 */}
      <DetailDrawer
        open={Boolean(selectedVehicle)}
        onOpenChange={(open) => {
          if (!open) setSelectedVehicle(null);
        }}
        title={selectedVehicle?.plateNumber || '车辆档案'}
        description={
          selectedVehicle ? [selectedVehicle.brand, selectedVehicle.model].filter(Boolean).join(' · ') : undefined
        }
        headerExtra={
          selectedVehicle ? (
            <Badge tone={toBadgeTone(getStatusMeta(selectedVehicle.status, VEHICLE_STATUS_META).tone)} dot>
              {getStatusMeta(selectedVehicle.status, VEHICLE_STATUS_META).label}
            </Badge>
          ) : null
        }
      >
        {selectedVehicle ? (
          <div className="space-y-4">
            <div className="grid grid-cols-2 gap-3 text-xs">
              <InfoCell label="车牌号" value={selectedVehicle.plateNumber} />
              <InfoCell label="品牌型号" value={[selectedVehicle.brand, selectedVehicle.model].filter(Boolean).join(' ')} />
              <InfoCell label="颜色" value={selectedVehicle.color} />
              <InfoCell label="座位数" value={selectedVehicle.seats} />
              <InfoCell label="能源类型" value={selectedVehicle.fuelType} />
              <InfoCell label="当前里程" value={selectedVehicle.currentMileage !== undefined ? `${selectedVehicle.currentMileage} km` : '-'} />
              <InfoCell label="保险到期" value={selectedVehicle.insuranceExpireDate} />
              <InfoCell label="年检到期" value={selectedVehicle.inspectionExpireDate} />
              <InfoCell label="备注" value={selectedVehicle.remark} span2 />
            </div>
            {vehicleProfileQuery.data ? (
              <Card>
                <CardContent className="space-y-2 p-3">
                  <div className="text-xs font-semibold text-foreground">车务画像汇总</div>
                  <div className="grid grid-cols-2 gap-2 text-xs">
                    {Object.entries(vehicleProfileQuery.data)
                      .filter(([, val]) => typeof val === 'string' || typeof val === 'number')
                      .slice(0, 8)
                      .map(([k, val]) => {
                        const meta = VEHICLE_PROFILE_META[k];
                        const formatted = meta?.isMoney
                          ? `${formatMoney(Number(val))}${meta.suffix ?? ''}`
                          : `${String(val)}${meta?.suffix ?? ''}`;
                        return (
                          <div key={k} className="flex items-center justify-between rounded bg-muted/40 px-2 py-1">
                            <span className="text-muted-foreground">{meta?.label ?? k}</span>
                            <span className="font-medium tabular-nums text-foreground">{formatted}</span>
                          </div>
                        );
                      })}
                  </div>
                </CardContent>
              </Card>
            ) : null}
          </div>
        ) : null}
      </DetailDrawer>

      {/* 发起用车申请弹窗 */}
      <Dialog open={usageDialogOpen} onOpenChange={setUsageDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>发起用车申请</DialogTitle>
            <DialogDescription>提交后将自动进入统一审批流程，审批通过后由车管员派车调度</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4">
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">期望车辆（选填，调度时可调整）</label>
              <Select
                value={usageForm.vehicleId || '__NONE__'}
                onValueChange={(v) => {
                  const val = String(v ?? '__NONE__');
                  setUsageForm((prev) => ({ ...prev, vehicleId: val === '__NONE__' ? '' : val }));
                }}
              >
                <SelectTrigger>
                  <SelectValue placeholder="由管理员调度分配" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="__NONE__">不指定（由管理员调度）</SelectItem>
                  {(availableVehiclesQuery.data ?? []).map((v) => (
                    <SelectItem key={v.vehicleId} value={String(v.vehicleId)}>
                      {v.plateNumber} {v.brand ? `· ${v.brand}` : ''}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">用车事由 *</label>
              <Input
                value={usageForm.purpose}
                onChange={(e) => setUsageForm((prev) => ({ ...prev, purpose: e.target.value }))}
                placeholder="例如：客户现场商务拜访"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">目的地 *</label>
              <Input
                value={usageForm.destination}
                onChange={(e) => setUsageForm((prev) => ({ ...prev, destination: e.target.value }))}
                placeholder="例如：高新区科技园"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">乘车人数</label>
              <Input
                type="number"
                min={1}
                value={usageForm.passengerCount}
                onChange={(e) => setUsageForm((prev) => ({ ...prev, passengerCount: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">计划出车时间</label>
              <Input
                type="datetime-local"
                value={usageForm.startTime}
                onChange={(e) => setUsageForm((prev) => ({ ...prev, startTime: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">预计还车时间</label>
              <Input
                type="datetime-local"
                value={usageForm.endTime}
                onChange={(e) => setUsageForm((prev) => ({ ...prev, endTime: e.target.value }))}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">备注</label>
              <Textarea
                value={usageForm.remark}
                onChange={(e) => setUsageForm((prev) => ({ ...prev, remark: e.target.value }))}
                placeholder="选填"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setUsageDialogOpen(false)}>
              取消
            </Button>
            <Button onClick={handleSubmitUsage} disabled={actionMutation.isPending}>
              提交审批
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 派车调度弹窗 */}
      <Dialog
        open={Boolean(dispatchTarget)}
        onOpenChange={(open) => {
          if (!open) setDispatchTarget(null);
        }}
      >
        <DialogContent>
          <DialogHeader>
            <DialogTitle>派车调度</DialogTitle>
            <DialogDescription>
              为「{dispatchTarget?.purpose}」指定出车车辆、驾驶员及出车里程
            </DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4">
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">分配车辆 *</label>
              <Select
                value={dispatchForm.vehicleId}
                onValueChange={(v) => setDispatchForm((prev) => ({ ...prev, vehicleId: String(v ?? '') }))}
              >
                <SelectTrigger>
                  <SelectValue placeholder="请选择可用车辆" />
                </SelectTrigger>
                <SelectContent>
                  {vehicleOptions.map((v) => (
                    <SelectItem key={v.vehicleId} value={String(v.vehicleId)}>
                      {v.plateNumber} ({getStatusMeta(v.status, VEHICLE_STATUS_META).label})
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">驾驶员姓名</label>
              <Input
                value={dispatchForm.driverName}
                onChange={(e) => setDispatchForm((prev) => ({ ...prev, driverName: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">出车里程 (km)</label>
              <Input
                type="number"
                value={dispatchForm.startMileage}
                onChange={(e) => setDispatchForm((prev) => ({ ...prev, startMileage: e.target.value }))}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">调度备注</label>
              <Textarea
                value={dispatchForm.remark}
                onChange={(e) => setDispatchForm((prev) => ({ ...prev, remark: e.target.value }))}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDispatchTarget(null)}>
              取消
            </Button>
            <Button onClick={handleConfirmDispatch} disabled={actionMutation.isPending}>
              确认派车
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 还车登记弹窗 */}
      <Dialog
        open={Boolean(returnTarget)}
        onOpenChange={(open) => {
          if (!open) setReturnTarget(null);
        }}
      >
        <DialogContent>
          <DialogHeader>
            <DialogTitle>登记还车</DialogTitle>
            <DialogDescription>
              车辆 {returnTarget?.plateNumber || '-'} · 填写归还里程与停放位置
            </DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">还车里程 (km)</label>
              <Input
                type="number"
                value={returnForm.endMileage}
                onChange={(e) => setReturnForm((prev) => ({ ...prev, endMileage: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">停放位置</label>
              <Input
                value={returnForm.returnLocation}
                onChange={(e) => setReturnForm((prev) => ({ ...prev, returnLocation: e.target.value }))}
                placeholder="例如：地下车库B1区"
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">还车备注</label>
              <Textarea
                value={returnForm.remark}
                onChange={(e) => setReturnForm((prev) => ({ ...prev, remark: e.target.value }))}
                placeholder="记录车况、油量或异常说明"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setReturnTarget(null)}>
              取消
            </Button>
            <Button onClick={handleConfirmReturn} disabled={actionMutation.isPending}>
              确认还车
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 车辆档案新增/编辑弹窗 */}
      <Dialog open={vehicleDialogOpen} onOpenChange={setVehicleDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{editingVehicle ? '编辑车辆档案' : '新增车辆档案'}</DialogTitle>
            <DialogDescription>维护企业公务车辆基础参数与证照年检周期</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">车牌号 *</label>
              <Input
                value={vehicleForm.plateNumber}
                onChange={(e) => setVehicleForm((prev) => ({ ...prev, plateNumber: e.target.value }))}
                placeholder="例如：京A·88888"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">状态</label>
              <Select
                value={vehicleForm.status}
                onValueChange={(v) => setVehicleForm((prev) => ({ ...prev, status: String(v ?? 'AVAILABLE') }))}
              >
                <SelectTrigger>
                  <SelectValue placeholder="选择状态" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="AVAILABLE">空闲可用</SelectItem>
                  <SelectItem value="IN_USE">使用中</SelectItem>
                  <SelectItem value="MAINTENANCE">维保中</SelectItem>
                  <SelectItem value="DISABLED">已停用</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">品牌</label>
              <Input
                value={vehicleForm.brand}
                onChange={(e) => setVehicleForm((prev) => ({ ...prev, brand: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">车型</label>
              <Input
                value={vehicleForm.model}
                onChange={(e) => setVehicleForm((prev) => ({ ...prev, model: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">颜色</label>
              <Input
                value={vehicleForm.color}
                onChange={(e) => setVehicleForm((prev) => ({ ...prev, color: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">座位数</label>
              <Input
                type="number"
                value={vehicleForm.seats}
                onChange={(e) => setVehicleForm((prev) => ({ ...prev, seats: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">能源类型</label>
              <Select
                value={vehicleForm.fuelType}
                onValueChange={(v) => setVehicleForm((prev) => ({ ...prev, fuelType: String(v ?? 'GASOLINE') }))}
              >
                <SelectTrigger>
                  <SelectValue placeholder="能源类型" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="GASOLINE">汽油</SelectItem>
                  <SelectItem value="ELECTRIC">纯电</SelectItem>
                  <SelectItem value="HYBRID">混动</SelectItem>
                  <SelectItem value="DIESEL">柴油</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">当前里程 (km)</label>
              <Input
                type="number"
                value={vehicleForm.currentMileage}
                onChange={(e) => setVehicleForm((prev) => ({ ...prev, currentMileage: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">保险到期日</label>
              <Input
                type="date"
                value={vehicleForm.insuranceExpireDate}
                onChange={(e) => setVehicleForm((prev) => ({ ...prev, insuranceExpireDate: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">年检到期日</label>
              <Input
                type="date"
                value={vehicleForm.inspectionExpireDate}
                onChange={(e) => setVehicleForm((prev) => ({ ...prev, inspectionExpireDate: e.target.value }))}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">备注</label>
              <Textarea
                value={vehicleForm.remark}
                onChange={(e) => setVehicleForm((prev) => ({ ...prev, remark: e.target.value }))}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setVehicleDialogOpen(false)}>
              取消
            </Button>
            <Button onClick={handleSaveVehicle} disabled={actionMutation.isPending}>
              保存
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 车务记录新增弹窗（按当前子类型动态展示） */}
      <Dialog open={recordDialogOpen} onOpenChange={setRecordDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>
              {recordSubTab === 'expense'
                ? '登记车务费用'
                : recordSubTab === 'maintenance'
                  ? '登记维修保养'
                  : recordSubTab === 'fuel'
                    ? '登记加油油耗'
                    : '登记违章记录'}
            </DialogTitle>
            <DialogDescription>关联车辆台账，自动计入30天车务统计</DialogDescription>
          </DialogHeader>

          {recordSubTab === 'expense' ? (
            <div className="grid grid-cols-2 gap-3 px-5 py-4">
              <div className="col-span-2 space-y-1">
                <label className="text-xs font-medium text-muted-foreground">选择车辆 *</label>
                <Select
                  value={expenseForm.vehicleId}
                  onValueChange={(v) => setExpenseForm((prev) => ({ ...prev, vehicleId: String(v ?? '') }))}
                >
                  <SelectTrigger>
                    <SelectValue placeholder="请选择车辆" />
                  </SelectTrigger>
                  <SelectContent>
                    {vehicleOptions.map((v) => (
                      <SelectItem key={v.vehicleId} value={String(v.vehicleId)}>
                        {v.plateNumber}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">费用类型</label>
                <Select
                  value={expenseForm.expenseType}
                  onValueChange={(v) => setExpenseForm((prev) => ({ ...prev, expenseType: String(v ?? 'TOLL') }))}
                >
                  <SelectTrigger>
                    <SelectValue placeholder="选择类型" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="TOLL">路桥费</SelectItem>
                    <SelectItem value="PARKING">停车费</SelectItem>
                    <SelectItem value="INSURANCE">保险费</SelectItem>
                    <SelectItem value="WASH">洗车美容</SelectItem>
                    <SelectItem value="OTHER">其他费用</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">金额 (元) *</label>
                <Input
                  type="number"
                  step="0.01"
                  value={expenseForm.amount}
                  onChange={(e) => setExpenseForm((prev) => ({ ...prev, amount: e.target.value }))}
                />
              </div>
              <div className="col-span-2 space-y-1">
                <label className="text-xs font-medium text-muted-foreground">发生日期</label>
                <Input
                  type="date"
                  value={expenseForm.expenseDate}
                  onChange={(e) => setExpenseForm((prev) => ({ ...prev, expenseDate: e.target.value }))}
                />
              </div>
              <div className="col-span-2 space-y-1">
                <label className="text-xs font-medium text-muted-foreground">费用说明</label>
                <Textarea
                  value={expenseForm.description}
                  onChange={(e) => setExpenseForm((prev) => ({ ...prev, description: e.target.value }))}
                />
              </div>
            </div>
          ) : recordSubTab === 'maintenance' ? (
            <div className="grid grid-cols-2 gap-3 px-5 py-4">
              <div className="col-span-2 space-y-1">
                <label className="text-xs font-medium text-muted-foreground">选择车辆 *</label>
                <Select
                  value={maintenanceForm.vehicleId}
                  onValueChange={(v) => setMaintenanceForm((prev) => ({ ...prev, vehicleId: String(v ?? '') }))}
                >
                  <SelectTrigger>
                    <SelectValue placeholder="请选择车辆" />
                  </SelectTrigger>
                  <SelectContent>
                    {vehicleOptions.map((v) => (
                      <SelectItem key={v.vehicleId} value={String(v.vehicleId)}>
                        {v.plateNumber}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">维保类型</label>
                <Select
                  value={maintenanceForm.maintenanceType}
                  onValueChange={(v) =>
                    setMaintenanceForm((prev) => ({ ...prev, maintenanceType: String(v ?? 'REGULAR') }))
                  }
                >
                  <SelectTrigger>
                    <SelectValue placeholder="维保类型" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="REGULAR">常规保养</SelectItem>
                    <SelectItem value="REPAIR">故障维修</SelectItem>
                    <SelectItem value="TIRE">轮胎更换</SelectItem>
                    <SelectItem value="INSPECTION">年检检测</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">维保费用 (元) *</label>
                <Input
                  type="number"
                  step="0.01"
                  value={maintenanceForm.cost}
                  onChange={(e) => setMaintenanceForm((prev) => ({ ...prev, cost: e.target.value }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">维保日期</label>
                <Input
                  type="date"
                  value={maintenanceForm.maintenanceDate}
                  onChange={(e) => setMaintenanceForm((prev) => ({ ...prev, maintenanceDate: e.target.value }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">维修厂/服务商</label>
                <Input
                  value={maintenanceForm.vendor}
                  onChange={(e) => setMaintenanceForm((prev) => ({ ...prev, vendor: e.target.value }))}
                />
              </div>
              <div className="col-span-2 space-y-1">
                <label className="text-xs font-medium text-muted-foreground">维保内容</label>
                <Textarea
                  value={maintenanceForm.description}
                  onChange={(e) => setMaintenanceForm((prev) => ({ ...prev, description: e.target.value }))}
                />
              </div>
            </div>
          ) : recordSubTab === 'fuel' ? (
            <div className="grid grid-cols-2 gap-3 px-5 py-4">
              <div className="col-span-2 space-y-1">
                <label className="text-xs font-medium text-muted-foreground">选择车辆 *</label>
                <Select
                  value={fuelForm.vehicleId}
                  onValueChange={(v) => setFuelForm((prev) => ({ ...prev, vehicleId: String(v ?? '') }))}
                >
                  <SelectTrigger>
                    <SelectValue placeholder="请选择车辆" />
                  </SelectTrigger>
                  <SelectContent>
                    {vehicleOptions.map((v) => (
                      <SelectItem key={v.vehicleId} value={String(v.vehicleId)}>
                        {v.plateNumber}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">加油日期</label>
                <Input
                  type="date"
                  value={fuelForm.fuelDate}
                  onChange={(e) => setFuelForm((prev) => ({ ...prev, fuelDate: e.target.value }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">加油量 (L) *</label>
                <Input
                  type="number"
                  step="0.01"
                  value={fuelForm.liters}
                  onChange={(e) => setFuelForm((prev) => ({ ...prev, liters: e.target.value }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">单价 (元/L)</label>
                <Input
                  type="number"
                  step="0.01"
                  value={fuelForm.unitPrice}
                  onChange={(e) => setFuelForm((prev) => ({ ...prev, unitPrice: e.target.value }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">总金额 (元)</label>
                <Input
                  type="number"
                  step="0.01"
                  value={fuelForm.totalAmount}
                  onChange={(e) => setFuelForm((prev) => ({ ...prev, totalAmount: e.target.value }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">上次里程 (km)</label>
                <Input
                  type="number"
                  value={fuelForm.startMileage}
                  onChange={(e) => setFuelForm((prev) => ({ ...prev, startMileage: e.target.value }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">本次里程 (km)</label>
                <Input
                  type="number"
                  value={fuelForm.endMileage}
                  onChange={(e) => setFuelForm((prev) => ({ ...prev, endMileage: e.target.value }))}
                />
              </div>
            </div>
          ) : (
            <div className="grid grid-cols-2 gap-3 px-5 py-4">
              <div className="col-span-2 space-y-1">
                <label className="text-xs font-medium text-muted-foreground">选择车辆 *</label>
                <Select
                  value={violationForm.vehicleId}
                  onValueChange={(v) => setViolationForm((prev) => ({ ...prev, vehicleId: String(v ?? '') }))}
                >
                  <SelectTrigger>
                    <SelectValue placeholder="请选择车辆" />
                  </SelectTrigger>
                  <SelectContent>
                    {vehicleOptions.map((v) => (
                      <SelectItem key={v.vehicleId} value={String(v.vehicleId)}>
                        {v.plateNumber}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">违章日期</label>
                <Input
                  type="date"
                  value={violationForm.violationDate}
                  onChange={(e) => setViolationForm((prev) => ({ ...prev, violationDate: e.target.value }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">处理状态</label>
                <Select
                  value={violationForm.status}
                  onValueChange={(v) => setViolationForm((prev) => ({ ...prev, status: String(v ?? 'UNHANDLED') }))}
                >
                  <SelectTrigger>
                    <SelectValue placeholder="处理状态" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="UNHANDLED">待处理</SelectItem>
                    <SelectItem value="HANDLED">已处理</SelectItem>
                    <SelectItem value="PAID">已缴款</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="col-span-2 space-y-1">
                <label className="text-xs font-medium text-muted-foreground">违章地点 *</label>
                <Input
                  value={violationForm.location}
                  onChange={(e) => setViolationForm((prev) => ({ ...prev, location: e.target.value }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">罚款金额 (元)</label>
                <Input
                  type="number"
                  value={violationForm.fineAmount}
                  onChange={(e) => setViolationForm((prev) => ({ ...prev, fineAmount: e.target.value }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">扣分</label>
                <Input
                  type="number"
                  value={violationForm.deductPoints}
                  onChange={(e) => setViolationForm((prev) => ({ ...prev, deductPoints: e.target.value }))}
                />
              </div>
              <div className="col-span-2 space-y-1">
                <label className="text-xs font-medium text-muted-foreground">违章行为说明</label>
                <Textarea
                  value={violationForm.description}
                  onChange={(e) => setViolationForm((prev) => ({ ...prev, description: e.target.value }))}
                />
              </div>
            </div>
          )}

          <DialogFooter>
            <Button variant="outline" onClick={() => setRecordDialogOpen(false)}>
              取消
            </Button>
            <Button onClick={handleSaveRecord} disabled={actionMutation.isPending}>
              保存登记
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

function InfoCell({
  label,
  value,
  span2 = false,
}: {
  label: string;
  value?: string | number | null;
  span2?: boolean;
}) {
  return (
    <div className={cn('rounded-[6px] border border-border bg-muted/30 p-2.5', span2 && 'col-span-2')}>
      <div className="text-[11px] text-muted-foreground">{label}</div>
      <div className="mt-1 whitespace-pre-wrap break-words text-xs font-medium text-foreground">
        {value !== null && value !== undefined && String(value).trim() !== '' ? String(value) : '-'}
      </div>
    </div>
  );
}
