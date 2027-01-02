import assert from 'node:assert/strict';
import { resolveBreakpoint } from '../src/hooks/useBreakpoint';
import { matchUnsupportedMobileRoute } from '../src/config/mobileUnsupportedRoutes';
import {
  attendanceLocationMessage,
  calculateDistanceMeters,
  outsidePolicyLabel,
  validateAttendancePhoto,
} from '../src/utils/attendanceCheckin';
import {
  buildServerQrPayload,
  isValidServerUrl,
  parseServerQrPayload,
} from '../src/services/desktopConfig';

// 1. 视口断点边界
assert.equal(resolveBreakpoint(360), 'mobile');
assert.equal(resolveBreakpoint(639), 'mobile');
assert.equal(resolveBreakpoint(640), 'tablet');
assert.equal(resolveBreakpoint(1023), 'tablet');
assert.equal(resolveBreakpoint(1024), 'desktop');
assert.equal(resolveBreakpoint(1440), 'desktop');

// 2. 不适配页面清单与允许访问页面区分
assert.ok(matchUnsupportedMobileRoute('/workflow/designer'), '流程设计器应命中不适配引导');
assert.ok(matchUnsupportedMobileRoute('/system/roles'), '角色权限应命中不适配引导');
assert.ok(matchUnsupportedMobileRoute('/hr/payroll'), '批量算薪应命中不适配引导');
assert.equal(matchUnsupportedMobileRoute('/workflow/tasks'), null, '待办审批应支持移动访问');
assert.equal(matchUnsupportedMobileRoute('/hr/mobile-checkin'), null, '移动定位打卡应支持移动访问');
assert.equal(matchUnsupportedMobileRoute('/office/knowledge'), null, '知识库阅读应支持移动访问');
assert.equal(matchUnsupportedMobileRoute('/system/bi'), null, 'BI看板应支持移动访问');

// 3. 考勤定位距离计算、策略文案与照片校验
const samePoint = calculateDistanceMeters(31.230416, 121.473701, 31.230416, 121.473701);
assert.equal(samePoint, 0);
const nearby = calculateDistanceMeters(31.230416, 121.473701, 31.231416, 121.473701);
assert.ok(nearby > 100 && nearby < 120, `预期约111米，实际=${nearby}`);
assert.equal(attendanceLocationMessage(1), '位置核验通过');
assert.equal(attendanceLocationMessage(0), '位置异常，待人事核查');
assert.match(outsidePolicyLabel('BLOCK'), /禁止打卡/);
assert.match(outsidePolicyLabel('REQUIRE_OUTSIDE_REMARK'), /外勤说明/);
assert.equal(validateAttendancePhoto({ name: 'ok.jpg', size: 1024 * 500 }), null);
assert.ok(validateAttendancePhoto({ name: 'bad.exe', size: 1024 }));
assert.ok(validateAttendancePhoto({ name: 'huge.png', size: 6 * 1024 * 1024 }));

// 4. 私有化服务器扫码配置编解码与校验
assert.equal(isValidServerUrl('https://oa.company.com:8443'), true);
assert.equal(isValidServerUrl('http://192.168.1.10:9000'), true);
assert.equal(isValidServerUrl('ftp://bad.host'), false);
const qr = buildServerQrPayload({
  apiBaseUrl: 'https://oa.company.com/',
  defaultTenantCode: 'xinyuan',
  name: '生产服',
});
const parsedQr = parseServerQrPayload(qr);
assert.deepEqual(parsedQr, {
  apiBaseUrl: 'https://oa.company.com',
  wsBaseUrl: undefined,
  defaultTenantCode: 'xinyuan',
  name: '生产服',
});
const parsedJson = parseServerQrPayload('{"apiBaseUrl":"http://10.0.0.8:9000/","tenantCode":"demo"}');
assert.equal(parsedJson?.apiBaseUrl, 'http://10.0.0.8:9000');
assert.equal(parsedJson?.defaultTenantCode, 'demo');

console.log('MOBILE_FOUNDATION_CHECKS_PASSED: 22 assertions ok');
