import request from '@/services/http';
import { parseBusinessSearchResponse, validBusinessSearchKeyword } from '@/utils/businessSearch';

export async function searchBusiness(keyword: string, signal: AbortSignal, limitPerType = 5) {
  const trimmed = keyword.trim();
  if (!validBusinessSearchKeyword(trimmed) || !Number.isInteger(limitPerType) || limitPerType < 1 || limitPerType > 10) {
    throw new Error('请输入2至64个字符，每类最多查询10条。');
  }
  const result = await request.get<unknown>('/auth/system/search/business', {
    params: { keyword: trimmed, limitPerType },
    signal,
  });
  return parseBusinessSearchResponse(result, trimmed, limitPerType);
}
