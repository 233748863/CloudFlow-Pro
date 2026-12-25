import request from '@/services/api/request';
import { normalizePage } from './common';

export interface VehicleVO {
  vehicleId: number;
  plateNumber: string;
  brand?: string;
  model?: string;
  color?: string;
  seats?: number;
  fuelType?: string;
  currentMileage?: number;
  status?: string;
  insuranceExpireDate?: string;
  inspectionExpireDate?: string;
  remark?: string;
  version?: number;
}

export interface VehicleStatsVO {
  total?: number;
  available?: number;
  inUse?: number;
  maintenance?: number;
  pendingUsage?: number;
  usage30d?: number;
  expense30d?: number;
}

export interface VehicleUsageVO {
  usageId: number;
  vehicleId?: number;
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
  plateNumber?: string;
  expenseType?: string;
  amount?: number;
  expenseDate?: string;
  description?: string;
}

export interface VehicleMaintenanceVO {
  maintenanceId: number;
  vehicleId?: number;
  plateNumber?: string;
  maintenanceType?: string;
  maintenanceDate?: string;
  cost?: number;
  vendor?: string;
  description?: string;
}

export interface VehicleFuelLogVO {
  fuelLogId: number;
  vehicleId?: number;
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
  plateNumber?: string;
  violationDate?: string;
  location?: string;
  fineAmount?: number;
  deductPoints?: number;
  status?: string;
  description?: string;
}

export const oaVehicleApi = {
  listVehicles: async (params?: Record<string, unknown>) =>
    normalizePage<VehicleVO>(await request.get('/oa/vehicle/list', { params })),
  listAvailable: () => request.get<VehicleVO[]>('/oa/vehicle/available'),
  getStats: () => request.get<VehicleStatsVO>('/oa/vehicle/stats'),
  getProfile: (id: number) => request.get<Record<string, unknown>>(`/oa/vehicle/${id}/profile`),
  createVehicle: (data: Partial<VehicleVO>) => request.post('/oa/vehicle', data),
  updateVehicle: (data: Partial<VehicleVO>) => request.put('/oa/vehicle', data),
  deleteVehicles: (ids: number[]) => request.delete(`/oa/vehicle/${ids.join(',')}`),

  listUsages: async (params?: Record<string, unknown>) =>
    normalizePage<VehicleUsageVO>(await request.get('/oa/vehicle/usage/list', { params })),
  submitUsage: (data: Partial<VehicleUsageVO>) => request.post('/oa/vehicle/usage', data),
  dispatchUsage: (id: number, data: { vehicleId?: number; driverName?: string; startMileage?: number; remark?: string }) =>
    request.put(`/oa/vehicle/usage/${id}/dispatch`, data),
  returnVehicle: (id: number, data: { endMileage?: number; returnLocation?: string; remark?: string }) =>
    request.put(`/oa/vehicle/usage/${id}/return`, data),
  cancelUsage: (id: number) => request.put(`/oa/vehicle/usage/${id}/cancel`),

  listExpenses: async (params?: Record<string, unknown>) =>
    normalizePage<VehicleExpenseVO>(await request.get('/oa/vehicle/expense/list', { params })),
  addExpense: (data: Partial<VehicleExpenseVO>) => request.post('/oa/vehicle/expense', data),
  listMaintenance: async (params?: Record<string, unknown>) =>
    normalizePage<VehicleMaintenanceVO>(await request.get('/oa/vehicle/maintenance/list', { params })),
  addMaintenance: (data: Partial<VehicleMaintenanceVO>) => request.post('/oa/vehicle/maintenance', data),
  listFuelLogs: async (params?: Record<string, unknown>) =>
    normalizePage<VehicleFuelLogVO>(await request.get('/oa/vehicle/fuel/list', { params })),
  addFuelLog: (data: Partial<VehicleFuelLogVO>) => request.post('/oa/vehicle/fuel', data),
  listViolations: async (params?: Record<string, unknown>) =>
    normalizePage<VehicleViolationVO>(await request.get('/oa/vehicle/violation/list', { params })),
  addViolation: (data: Partial<VehicleViolationVO>) => request.post('/oa/vehicle/violation', data),
};
