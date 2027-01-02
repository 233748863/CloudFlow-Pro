export type GeofenceOutsidePolicy = 'ALLOW_WITH_FLAG' | 'REQUIRE_OUTSIDE_REMARK' | 'BLOCK';

export function attendanceLocationMessage(flag: number | null | undefined) {
  return flag === 1 ? '位置核验通过' : flag === 0 ? '位置异常，待人事核查' : '位置核验结果待确认';
}

export function outsidePolicyLabel(policy?: string | null): string {
  if (policy === 'BLOCK') return '严格围栏管控（围栏外禁止打卡）';
  if (policy === 'REQUIRE_OUTSIDE_REMARK') return '外勤受控（围栏外须填外勤说明）';
  return '宽松围栏（围栏外标记异常放行）';
}

export function validateAttendancePhoto(file: Pick<File, 'size' | 'name'>): string | null {
  if (!Number.isFinite(file.size) || file.size <= 0 || file.size > 5 * 1024 * 1024) {
    return '照片大小须大于0且不超过5MiB';
  }
  if (!/\.(jpe?g|png|webp)$/i.test(file.name)) {
    return '请选择JPG、PNG或WebP照片';
  }
  return null;
}

export function calculateDistanceMeters(lat1: number, lon1: number, lat2: number, lon2: number): number {
  const radLat1 = (lat1 * Math.PI) / 180;
  const radLat2 = (lat2 * Math.PI) / 180;
  const deltaLat = radLat1 - radLat2;
  const deltaLon = ((lon1 - lon2) * Math.PI) / 180;
  const haversine =
    Math.sin(deltaLat / 2) ** 2 +
    Math.cos(radLat1) * Math.cos(radLat2) * Math.sin(deltaLon / 2) ** 2;
  return Math.round(6371000 * 2 * Math.asin(Math.sqrt(Math.min(1, haversine))));
}

export async function compressAttendancePhoto(file: File, maxBytes = 2 * 1024 * 1024): Promise<File> {
  if (file.size <= maxBytes || typeof window === 'undefined' || typeof document === 'undefined') {
    return file;
  }
  const dataUrl = await new Promise<string>((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result ?? ''));
    reader.onerror = () => reject(new Error('读取打卡照片失败'));
    reader.readAsDataURL(file);
  });
  const img = await new Promise<HTMLImageElement>((resolve, reject) => {
    const image = new Image();
    image.onload = () => resolve(image);
    image.onerror = () => reject(new Error('解析打卡照片失败'));
    image.src = dataUrl;
  });
  const maxSide = 1600;
  const scale = Math.min(1, maxSide / Math.max(img.width, img.height, 1));
  const canvas = document.createElement('canvas');
  canvas.width = Math.max(1, Math.round(img.width * scale));
  canvas.height = Math.max(1, Math.round(img.height * scale));
  const ctx = canvas.getContext('2d');
  if (!ctx) return file;
  ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
  const blob = await new Promise<Blob | null>((resolve) =>
    canvas.toBlob(resolve, 'image/jpeg', 0.82),
  );
  if (!blob || blob.size >= file.size) return file;
  const baseName = file.name.replace(/\.[^.]+$/, '') || 'checkin';
  return new File([blob], `${baseName}.jpg`, { type: 'image/jpeg' });
}

export function locateForAttendance(): Promise<GeolocationPosition> {
  if (!navigator.geolocation) {
    return Promise.reject(new Error('当前浏览器不支持定位，请使用支持定位的浏览器'));
  }
  return new Promise((resolve, reject) =>
    navigator.geolocation.getCurrentPosition(
      resolve,
      (error) => {
        reject(
          new Error(
            error.code === 1
              ? '定位权限被拒绝，请在浏览器或系统设置中允许定位后再打卡'
              : error.code === 3
                ? '定位超时，请移动到信号良好处重新定位'
                : '暂时无法获取位置，请开启设备定位后重试',
          ),
        );
      },
      { enableHighAccuracy: true, timeout: 10000, maximumAge: 0 },
    ),
  );
}
