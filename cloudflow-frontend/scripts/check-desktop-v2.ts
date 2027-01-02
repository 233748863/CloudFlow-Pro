import assert from 'node:assert/strict';
import {
  classifyNotificationCategory,
  isAllowedDeepLinkPath,
  isDndCurrentlyActive,
  parseAndValidateDeepLink,
  resolveDesktopDownloadUrl,
  sanitizeDesktopNotificationBody,
  DEFAULT_DESKTOP_PREFERENCES,
} from '../src/services/desktop/desktopBridge';

let passed = 0;
function check(name: string, fn: () => void) {
  fn();
  passed += 1;
  console.log(`  [PASS] ${name}`);
}

console.log('Running Desktop V2 frontend foundation assertions...');

check('allows whitelisted internal deep-link paths', () => {
  assert.equal(isAllowedDeepLinkPath('/dashboard'), true);
  assert.equal(isAllowedDeepLinkPath('/workflow/task/12345'), true);
  assert.equal(isAllowedDeepLinkPath('/office/crm/tickets?id=88'), true);
  assert.equal(isAllowedDeepLinkPath('/hr/ess'), true);
  assert.equal(isAllowedDeepLinkPath('/system/bi'), true);
});

check('blocks path traversal, protocol injection, and non-whitelisted paths', () => {
  assert.equal(isAllowedDeepLinkPath('//evil.com/phish'), false);
  assert.equal(isAllowedDeepLinkPath('/workflow/../../etc/passwd'), false);
  assert.equal(isAllowedDeepLinkPath('javascript:alert(1)'), false);
  assert.equal(isAllowedDeepLinkPath('https://evil.com/workflow/task/1'), false);
  assert.equal(isAllowedDeepLinkPath('/workflow/task/1\r\nInjected'), false);
  assert.equal(isAllowedDeepLinkPath('/system/users'), false);
  assert.equal(isAllowedDeepLinkPath(''), false);
});

check('parses cloudflow://open and rejects tampered open links', () => {
  const ok = parseAndValidateDeepLink('cloudflow://open?path=%2Fworkflow%2Ftask%2F9527');
  assert.equal(ok.kind, 'open');
  if (ok.kind === 'open') {
    assert.equal(ok.path, '/workflow/task/9527');
  }

  const blocked = parseAndValidateDeepLink('cloudflow://open?path=https://evil.com');
  assert.equal(blocked.kind, 'invalid');
});

check('parses cloudflow://connect and validates schemes', () => {
  const ok = parseAndValidateDeepLink(
    'cloudflow://connect?api=https%3A%2F%2Foa.company.com%2F&tenant=xinyuan&name=%E7%94%9F%E4%BA%A7%E6%9C%8D',
  );
  assert.equal(ok.kind, 'connect');
  if (ok.kind === 'connect') {
    assert.equal(ok.server.apiBaseUrl, 'https://oa.company.com');
    assert.equal(ok.server.defaultTenantCode, 'xinyuan');
    assert.equal(ok.server.name, '生产服');
  }

  const badApi = parseAndValidateDeepLink('cloudflow://connect?api=javascript:alert(1)');
  assert.equal(badApi.kind, 'invalid');

  const badWs = parseAndValidateDeepLink('cloudflow://connect?api=https://oa.company.com&ws=http://not-ws');
  assert.equal(badWs.kind, 'invalid');
});

check('masks sensitive PII and salary/price fields in desktop notification body', () => {
  const masked = sanitizeDesktopNotificationBody(
    '客户张三手机号 13812345678，身份证 110101199001011234，合同底价：¥188,000.00，实发薪资: 25600.50元',
  );
  assert.equal(masked.includes('13812345678'), false);
  assert.equal(masked.includes('138****5678'), true);
  assert.equal(masked.includes('110101199001011234'), false);
  assert.equal(masked.includes('188,000'), false);
  assert.equal(masked.includes('25600'), false);
});

check('classifies approval, ticket/risk, and announcement notifications accurately', () => {
  const approval = classifyNotificationCategory('超时催办：采购审批', '请尽快处理', '/workflow/task/10');
  assert.equal(approval.category, 'APPROVAL');
  assert.equal(approval.urgent, true);

  const ticket = classifyNotificationCategory('工单 SLA 临近超时', '客户工单 #88', '/office/crm/tickets?id=88');
  assert.equal(ticket.category, 'TICKET_RISK');
  assert.equal(ticket.urgent, true);

  const notice = classifyNotificationCategory('节假日放假通知', '国庆放假安排', '/announcement');
  assert.equal(notice.category, 'ANNOUNCEMENT');
  assert.equal(notice.urgent, false);
});

check('evaluates DND windows correctly', () => {
  assert.equal(isDndCurrentlyActive(DEFAULT_DESKTOP_PREFERENCES, 1000), false);
  assert.equal(
    isDndCurrentlyActive({ ...DEFAULT_DESKTOP_PREFERENCES, dndMode: 'ONE_HOUR', dndUntilEpochMs: 5000 }, 4000),
    true,
  );
  assert.equal(
    isDndCurrentlyActive({ ...DEFAULT_DESKTOP_PREFERENCES, dndMode: 'ONE_HOUR', dndUntilEpochMs: 5000 }, 5001),
    false,
  );
  assert.equal(
    isDndCurrentlyActive({ ...DEFAULT_DESKTOP_PREFERENCES, dndMode: 'MANUAL' }, 999999),
    true,
  );
});

check('resolves full release download URL from private server or mirror', () => {
  const hosted = resolveDesktopDownloadUrl('https://oa.company.com', {
    releaseId: 108,
    downloadFileId: 5001,
    resolvedDownloadPath: '/auth/desktop/release/108/download',
  });
  assert.equal(hosted, 'https://oa.company.com/auth/desktop/release/108/download');
});

console.log(`Desktop V2 assertions OK (${passed} checks passed).`);
