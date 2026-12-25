import request from '@/services/api/request';
import { normalizePage } from './common';

export interface AssetCategoryVO {
  categoryId: number;
  parentId?: number;
  categoryCode?: string;
  categoryName: string;
  depreciationMethod?: string;
  usefulLifeMonths?: number;
  residualRate?: number;
  children?: AssetCategoryVO[];
}

export interface AssetVO {
  assetId: number;
  assetCode?: string;
  name: string;
  categoryId?: number;
  categoryName?: string;
  model?: string;
  brand?: string;
  serialNo?: string;
  purchaseDate?: string;
  purchasePrice?: number;
  netValue?: number;
  accumulatedDepreciation?: number;
  status?: string;
  location?: string;
  custodianId?: number;
  custodianName?: string;
  deptId?: number;
  deptName?: string;
  remark?: string;
  version?: number;
}

export interface AssetMovementVO {
  movementId?: number;
  id?: number;
  movementNo?: string;
  assetId?: number;
  assetName?: string;
  movementType?: string;
  applicantName?: string;
  targetUserName?: string;
  reason?: string;
  status?: string;
  createTime?: string;
}

export interface AssetRepairVO {
  repairId?: number;
  id?: number;
  repairNo?: string;
  assetId?: number;
  assetName?: string;
  faultDescription?: string;
  estimatedCost?: number;
  actualCost?: number;
  vendorName?: string;
  status?: string;
  createTime?: string;
}

export interface AssetDepreciationVO {
  recordId?: number;
  id?: number;
  periodMonth?: string;
  assetId?: number;
  assetName?: string;
  depreciationAmount?: number;
  accumulatedAmount?: number;
  netValueAfter?: number;
  status?: string;
}

export interface AssetStocktakeVO {
  stocktakeId: number;
  stocktakeNo?: string;
  title: string;
  deptId?: number;
  categoryId?: number;
  planDate?: string;
  status?: string;
  totalCount?: number;
  matchedCount?: number;
  surplusCount?: number;
  lossCount?: number;
  remark?: string;
  createTime?: string;
}

export interface AssetStocktakeItemVO {
  itemId: number;
  stocktakeId: number;
  assetId: number;
  assetCode?: string;
  assetName?: string;
  expectedLocation?: string;
  actualLocation?: string;
  expectedCustodianName?: string;
  resultStatus?: string;
  checkedTime?: string;
  remark?: string;
}

export interface AssetDrawerVO {
  asset: AssetVO;
  movements?: AssetMovementVO[];
  repairs?: AssetRepairVO[];
  depreciations?: AssetDepreciationVO[];
}

export const oaAssetApi = {
  listCategories: () => request.get<AssetCategoryVO[]>('/oa/asset/categories'),
  listAssets: async (params?: Record<string, unknown>) =>
    normalizePage<AssetVO>(await request.get('/oa/asset/list', { params })),
  getAssetDrawer: (id: number) => request.get<AssetDrawerVO>(`/oa/asset/${id}/drawer`),
  createAsset: (data: Partial<AssetVO>) => request.post('/oa/asset', data),
  updateAsset: (data: Partial<AssetVO>) => request.put('/oa/asset', data),
  deleteAssets: (ids: number[]) => request.delete(`/oa/asset/${ids.join(',')}`),

  listMovements: async (params?: Record<string, unknown>) =>
    normalizePage<AssetMovementVO>(await request.get('/oa/asset/movements', { params })),
  createMovement: (data: Record<string, unknown>) => request.post('/oa/asset/movements', data),
  submitMovement: (id: number) => request.post(`/oa/asset/movements/${id}/submit`),

  listRepairs: async (params?: Record<string, unknown>) =>
    normalizePage<AssetRepairVO>(await request.get('/oa/asset/repairs', { params })),
  createRepair: (data: Record<string, unknown>) => request.post('/oa/asset/repairs', data),
  submitRepair: (id: number) => request.post(`/oa/asset/repairs/${id}/submit`),

  listDepreciations: async (params?: Record<string, unknown>) =>
    normalizePage<AssetDepreciationVO>(await request.get('/oa/asset/depreciation/records', { params })),
  runDepreciation: (periodMonth: string) =>
    request.post('/oa/asset/depreciation/run', { periodMonth }),

  listStocktakes: async (params?: Record<string, unknown>) =>
    normalizePage<AssetStocktakeVO>(await request.get('/oa/asset/stocktake/list', { params })),
  getStocktakeDetail: (id: number) =>
    request.get<{ stocktake: AssetStocktakeVO; items: AssetStocktakeItemVO[] }>(`/oa/asset/stocktake/${id}`),
  createStocktake: (data: { title: string; deptId?: number; categoryId?: number; planDate?: string; remark?: string }) =>
    request.post<AssetStocktakeVO>('/oa/asset/stocktake', data),
  scanStocktakeItem: (
    stocktakeId: number,
    data: { assetCode?: string; assetId?: number; resultStatus: string; actualLocation?: string; remark?: string },
  ) => request.post<AssetStocktakeItemVO>(`/oa/asset/stocktake/${stocktakeId}/scan`, data),
  completeStocktake: (stocktakeId: number) =>
    request.post<AssetStocktakeVO>(`/oa/asset/stocktake/${stocktakeId}/complete`),
};
