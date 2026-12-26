import request from '@/services/http';
import { normalizePage } from './common';

export interface VehicleVO {
  vehicleId: number;
  licensePlate?: string;
  plateNumber: string;
  brand?: string;
  model?: string;
  color?: string;
  capacity?: number;
  seats?: number;
  fuelType?: string;
  mileage?: number;
  currentMileage?: number;
  status?: string;
  runtimeStatus?: string;
  insuranceExpiry?: string;
  insuranceExpireDate?: string;
  annualInspectionExpiry?: string;
  inspectionExpireDate?: string;
  location?: string;
  remark?: string;
  version?: number;
}

export interface VehicleStatsVO {
  total?: number;
  available?: number;
  inUse?: number;
  maintenance?: number;
  pendingUsage?: number;
  usageCount30d?: number;
  usage30d?: number;
  expenseAmount30d?: number;
  expense30d?: number;
}

export interface VehicleUsageVO {
  usageId: number;
  vehicleId?: number;
  vehiclePlate?: string;
  plateNumber?: string;
  applicantId?: number;
  applicantName?: string;
  driverName?: string;
  purpose?: string;
  destination?: string;
  startTime?: string;
  endTime?: string;
  passengerCount?: number;
  startMileage?: number;
  endMileage?: number;
  status?: string;
  instanceId?: string;
  remark?: string;
}

export interface VehicleExpenseVO {
  expenseId: number;
  vehicleId?: number;
  vehiclePlate?: string;
  plateNumber?: string;
  expenseType?: string;
  amount?: number;
  expenseDate?: string;
  description?: string;
}

export interface VehicleMaintenanceVO {
  maintenanceId: number;
  vehicleId?: number;
  vehiclePlate?: string;
  plateNumber?: string;
  maintenanceType?: string;
  maintenanceDate?: string;
  costAmount?: number;
  cost?: number;
  providerName?: string;
  vendor?: string;
  title?: string;
  description?: string;
}

export interface VehicleFuelLogVO {
  fuelLogId: number;
  vehicleId?: number;
  vehiclePlate?: string;
  plateNumber?: string;
  fuelDate?: string;
  liters?: number;
  unitPrice?: number;
  totalAmount?: number;
  startMileage?: number;
  endMileage?: number;
  driveDistance?: number;
  fuelPer100km?: number;
}

export interface VehicleViolationVO {
  violationId: number;
  vehicleId?: number;
  vehiclePlate?: string;
  plateNumber?: string;
  violationDate?: string;
  location?: string;
  fineAmount?: number;
  deductPoints?: number;
  status?: string;
  description?: string;
}

function normalizeVehicle(raw: VehicleVO): VehicleVO {
  return {
    ...raw,
    plateNumber: raw.plateNumber || raw.licensePlate || `#${raw.vehicleId}`,
    licensePlate: raw.licensePlate || raw.plateNumber,
    seats: raw.seats ?? raw.capacity,
    currentMileage: raw.currentMileage ?? raw.mileage,
    insuranceExpireDate:
      raw.insuranceExpireDate || (raw.insuranceExpiry ? String(raw.insuranceExpiry).slice(0, 10) : undefined),
    inspectionExpireDate:
      raw.inspectionExpireDate
      || (raw.annualInspectionExpiry ? String(raw.annualInspectionExpiry).slice(0, 10) : undefined),
  };
}

function normalizeMaintenance(raw: VehicleMaintenanceVO): VehicleMaintenanceVO {
  return {
    ...raw,
    plateNumber: raw.plateNumber || raw.vehiclePlate,
    cost: raw.cost ?? raw.costAmount,
    vendor: raw.vendor || raw.providerName,
    description: raw.description || raw.title,
  };
}

function toVehicleBackendPayload(data: Partial<VehicleVO>): Record<string, unknown> {
  return {
    vehicleId: data.vehicleId,
    licensePlate: data.licensePlate ?? data.plateNumber,
    brand: data.brand,
    model: data.model,
    color: data.color,
    capacity: data.capacity ?? data.seats,
    mileage: data.mileage ?? data.currentMileage,
    status: data.status,
    insuranceExpiry: data.insuranceExpiry ?? (data.insuranceExpireDate ? `${data.insuranceExpireDate} 00:00:00` : undefined),
    annualInspectionExpiry: data.annualInspectionExpiry ?? (data.inspectionExpireDate ? `${data.inspectionExpireDate} 00:00:00` : undefined),
    remark: data.remark,
    version: data.version,
  };
}

export const oaVehicleApi = {
  listVehicles: async (params?: Record<string, unknown>) => {
    const page = normalizePage<VehicleVO>(await request.get('/oa/vehicle/list', { params }));
    return { ...page, items: page.items.map(normalizeVehicle) };
  },
  listAvailable: async () => {
    const list = await request.get<VehicleVO[]>('/oa/vehicle/available');
    return Array.isArray(list) ? list.map(normalizeVehicle) : [];
  },
  getStats: async (): Promise<VehicleStatsVO> => {
    const raw = await request.get<VehicleStatsVO>('/oa/vehicle/stats');
    return {
      ...raw,
      usage30d: raw.usage30d ?? raw.usageCount30d,
      expense30d: raw.expense30d ?? raw.expenseAmount30d,
    };
  },
  getProfile: (id: number) => request.get<Record<string, unknown>>(`/oa/vehicle/${id}/profile`),
  createVehicle: (data: Partial<VehicleVO>) => request.post('/oa/vehicle', toVehicleBackendPayload(data)),
  updateVehicle: (data: Partial<VehicleVO>) => request.put('/oa/vehicle', toVehicleBackendPayload(data)),
  deleteVehicles: (ids: number[]) => request.delete(`/oa/vehicle/${ids.join(',')}`),

  listUsages: async (params?: Record<string, unknown>) => {
    const page = normalizePage<VehicleUsageVO>(await request.get('/oa/vehicle/usage/list', { params }));
    return {
      ...page,
      items: page.items.map((u) => ({ ...u, plateNumber: u.plateNumber || u.vehiclePlate })),
    };
  },
  submitUsage: (data: Partial<VehicleUsageVO>) => request.post('/oa/vehicle/usage', data),
  dispatchUsage: (id: number, data: { vehicleId?: number; driverName?: string; startMileage?: number; remark?: string }) =>
    request.put(`/oa/vehicle/usage/${id}/dispatch`, data),
  returnVehicle: (id: number, data: { endMileage?: number; returnLocation?: string; remark?: string }) =>
    request.put(`/oa/vehicle/usage/${id}/return`, data),
  cancelUsage: (id: number) => request.put(`/oa/vehicle/usage/${id}/cancel`),

  listExpenses: async (params?: Record<string, unknown>) => {
    const page = normalizePage<VehicleExpenseVO>(await request.get('/oa/vehicle/expense/list', { params }));
    return {
      ...page,
      items: page.items.map((e) => ({ ...e, plateNumber: e.plateNumber || e.vehiclePlate })),
    };
  },
  addExpense: (data: Partial<VehicleExpenseVO>) => request.post('/oa/vehicle/expense', data),
  listMaintenance: async (params?: Record<string, unknown>) => {
    const page = normalizePage<VehicleMaintenanceVO>(await request.get('/oa/vehicle/maintenance/list', { params }));
    return { ...page, items: page.items.map(normalizeMaintenance) };
  },
  addMaintenance: (data: Partial<VehicleMaintenanceVO>) =>
    request.post('/oa/vehicle/maintenance', {
      ...data,
      costAmount: data.costAmount ?? data.cost,
      providerName: data.providerName ?? data.vendor,
    }),
  listFuelLogs: async (params?: Record<string, unknown>) => {
    const page = normalizePage<VehicleFuelLogVO>(await request.get('/oa/vehicle/fuel/list', { params }));
    return {
      ...page,
      items: page.items.map((f) => ({ ...f, plateNumber: f.plateNumber || f.vehiclePlate })),
    };
  },
  addFuelLog: (data: Partial<VehicleFuelLogVO>) => request.post('/oa/vehicle/fuel', data),
  listViolations: async (params?: Record<string, unknown>) => {
    const page = normalizePage<VehicleViolationVO>(await request.get('/oa/vehicle/violation/list', { params }));
    return {
      ...page,
      items: page.items.map((v) => ({ ...v, plateNumber: v.plateNumber || v.vehiclePlate })),
    };
  },
  addViolation: (data: Partial<VehicleViolationVO>) => request.post('/oa/vehicle/violation', data),
};
