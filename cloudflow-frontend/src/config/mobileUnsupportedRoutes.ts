export interface UnsupportedMobileRouteRule {
  pattern: string;
  matchType: 'exact' | 'prefix';
  title: string;
  reason: string;
}

const SESSION_ALLOW_KEY = 'cf-mobile-allow-desktop-routes-v1';

/**
 * 集中维护不适配手机竖屏的高复杂度后台配置与设计器页面（PRD-V2-07 §3.2）
 */
export const MOBILE_UNSUPPORTED_ROUTES: UnsupportedMobileRouteRule[] = [
  { pattern: '/workflow/designer', matchType: 'prefix', title: '流程画布设计器', reason: '可视化节点拖拽连线与属性编排需宽屏鼠标精准操作。' },
  { pattern: '/workflow/design', matchType: 'prefix', title: '流程画布设计器', reason: '可视化节点拖拽连线与属性编排需宽屏鼠标精准操作。' },
  { pattern: '/workflow/create', matchType: 'prefix', title: '流程画布设计器', reason: '可视化节点拖拽连线与属性编排需宽屏鼠标精准操作。' },
  { pattern: '/workflow/forms', matchType: 'prefix', title: '低代码表单设计器', reason: '表单栅格排版、字段权限矩阵与公式配置需大屏操作。' },
  { pattern: '/workflow/definitions', matchType: 'prefix', title: '流程定义治理', reason: '流程版本对比、发布审批与灰度治理适合在电脑端完成。' },
  { pattern: '/workflow/templates', matchType: 'prefix', title: '流程模板治理', reason: '模板编排与批量治理适合在电脑端完成。' },
  { pattern: '/templates/manage', matchType: 'prefix', title: '流程模板治理', reason: '模板编排与批量治理适合在电脑端完成。' },
  { pattern: '/workflow/monitor', matchType: 'prefix', title: '流程引擎监控台', reason: '实例干预、死信队列与 SLA 指标排查适合在电脑端完成。' },

  { pattern: '/system/users', matchType: 'prefix', title: '组织与用户治理', reason: '多级组织架构树与批量账号授权适合在电脑端管理。' },
  { pattern: '/system/user', matchType: 'exact', title: '组织与用户治理', reason: '多级组织架构树与批量账号授权适合在电脑端管理。' },
  { pattern: '/system/dept', matchType: 'prefix', title: '部门组织管理', reason: '多级组织架构树编排适合在电脑端操作。' },
  { pattern: '/system/post', matchType: 'prefix', title: '岗位管理', reason: '岗位与编制维护适合在电脑端操作。' },
  { pattern: '/org-structure', matchType: 'prefix', title: '组织架构图', reason: '全局组织树视图适合在宽屏展示与调整。' },
  { pattern: '/system/role', matchType: 'prefix', title: '角色与权限矩阵', reason: '细粒度菜单权限与数据权限分配适合在电脑端操作。' },
  { pattern: '/system/menu', matchType: 'prefix', title: '菜单路由配置', reason: '系统菜单树与权限码配置适合在电脑端操作。' },
  { pattern: '/system/dict', matchType: 'prefix', title: '数据字典配置', reason: '系统字典项维护适合在电脑端操作。' },
  { pattern: '/admin/dict', matchType: 'prefix', title: '数据字典配置', reason: '系统字典项维护适合在电脑端操作。' },
  { pattern: '/system/config', matchType: 'prefix', title: '系统参数配置', reason: '全局运行参数调整适合在电脑端操作。' },
  { pattern: '/system/business-rules', matchType: 'prefix', title: '业务规则中心', reason: '规则脚本版本发布与命中复盘适合在电脑端操作。' },
  { pattern: '/system/rules', matchType: 'prefix', title: '业务规则中心', reason: '规则脚本版本发布与命中复盘适合在电脑端操作。' },
  { pattern: '/system/tenant', matchType: 'prefix', title: '多租户与套餐治理', reason: '租户初始化、套餐配额与数据源绑定适合在电脑端操作。' },
  { pattern: '/system/data-sources', matchType: 'prefix', title: '动态数据源配置', reason: '数据库连接池配置适合在电脑端操作。' },
  { pattern: '/system/message', matchType: 'prefix', title: '消息中心管理后台', reason: '消息通道凭据与模板配置适合在电脑端操作。' },
  { pattern: '/message/channel', matchType: 'prefix', title: '消息通道配置', reason: '消息通道凭据配置适合在电脑端操作。' },
  { pattern: '/message/template', matchType: 'prefix', title: '消息模板配置', reason: '消息模板编排适合在电脑端操作。' },
  { pattern: '/message/record', matchType: 'prefix', title: '消息投递日志', reason: '批量投递审计记录适合在电脑端查阅。' },
  { pattern: '/system/job', matchType: 'prefix', title: '定时任务调度平台', reason: 'Cron 表达式调度与执行日志排查适合在电脑端操作。' },
  { pattern: '/system/holiday', matchType: 'prefix', title: '节假日日历配置', reason: '年度日历批量维护适合在电脑端操作。' },
  { pattern: '/holiday/', matchType: 'prefix', title: '节假日日历配置', reason: '年度日历批量维护适合在电脑端操作。' },
  { pattern: '/system/file', matchType: 'prefix', title: '文件存储治理', reason: '对象存储策略与配额治理适合在电脑端操作。' },
  { pattern: '/system/import', matchType: 'prefix', title: '批量 Excel 导入中心', reason: '模板下载、大文件上传与错误行核对须在电脑端完成。' },
  { pattern: '/system/print', matchType: 'prefix', title: '打印模板配置', reason: '套打模板字段编排适合在电脑端完成。' },
  { pattern: '/system/codegen', matchType: 'prefix', title: '代码生成器', reason: '代码生成配置仅适用于桌面开发环境。' },
  { pattern: '/system/im', matchType: 'prefix', title: '企业 IM 集成配置', reason: '企微/钉钉/飞书凭据与组织同步治理适合在电脑端操作。' },
  { pattern: '/system/oauth2-clients', matchType: 'prefix', title: 'OAuth2 应用管理', reason: '客户端密钥与回调白名单管理适合在电脑端操作。' },
  { pattern: '/system/portal-users', matchType: 'prefix', title: '客户门户账号治理', reason: '外部账号批量授权适合在电脑端操作。' },
  { pattern: '/system/automation', matchType: 'prefix', title: '跨模块自动化引擎', reason: '触发器与条件动作流编排适合在电脑端操作。' },
  { pattern: '/system/webhooks', matchType: 'prefix', title: 'Webhook 开放平台', reason: '签名密钥轮换与重放排查适合在电脑端操作。' },
  { pattern: '/system/log', matchType: 'prefix', title: '安全审计与日志中心', reason: '多列操作/审计日志对比适合在宽屏查阅。' },
  { pattern: '/system/security', matchType: 'prefix', title: '访问控制中心', reason: 'IP 白名单、限流与黑名单策略适合在电脑端维护。' },
  { pattern: '/system/online', matchType: 'prefix', title: '在线会话管控', reason: '会话审计与强退管理适合在电脑端操作。' },
  { pattern: '/system/ip-acl', matchType: 'prefix', title: 'IP 访问控制', reason: '网段策略配置适合在电脑端操作。' },
  { pattern: '/system/api-ratelimit', matchType: 'prefix', title: '接口限流策略', reason: '阈值策略配置适合在电脑端操作。' },
  { pattern: '/system/user-blacklist', matchType: 'prefix', title: '用户黑名单管理', reason: '安全黑名单配置适合在电脑端操作。' },
  { pattern: '/system/observability', matchType: 'prefix', title: '系统可观测中心', reason: '错误堆栈与链路追踪适合在电脑端排查。' },
  { pattern: '/system/cache', matchType: 'prefix', title: '缓存监控中心', reason: '缓存键值监控适合在电脑端排查。' },

  { pattern: '/hr/people', matchType: 'prefix', title: '人事花名册与编制', reason: '大宽表员工档案与组织编制管理适合在电脑端操作。' },
  { pattern: '/hr/employees', matchType: 'prefix', title: '员工花名册', reason: '大宽表员工档案维护适合在电脑端操作。' },
  { pattern: '/hr/organization', matchType: 'prefix', title: 'HR 组织编制', reason: '岗位编制维护适合在电脑端操作。' },
  { pattern: '/hr/lifecycle', matchType: 'prefix', title: '入转调离与结算后台', reason: '复杂人事异动与离职经济补偿核算适合在电脑端操作。' },
  { pattern: '/hr/final-settlements', matchType: 'prefix', title: '离职结算核算', reason: '离职补偿与扣项核算适合在电脑端操作。' },
  { pattern: '/hr/severance-rules', matchType: 'prefix', title: '经济补偿规则', reason: '补偿公式配置适合在电脑端操作。' },
  { pattern: '/hr/recruitment', matchType: 'prefix', title: '招聘 ATS 后台', reason: '招聘漏斗与批量候选人评估适合在电脑端操作。' },
  { pattern: '/hr/payroll', matchType: 'prefix', title: '算薪批处理与审计', reason: '大批量薪酬运算、个税累计预扣与环比审计须在电脑端操作。' },
  { pattern: '/hr/compensation', matchType: 'prefix', title: '薪酬核算后台', reason: '大批量薪酬核算适合在电脑端操作。' },
  { pattern: '/hr/salary', matchType: 'prefix', title: '薪酬核算后台', reason: '大批量薪酬核算适合在电脑端操作。' },
  { pattern: '/hr/performance', matchType: 'prefix', title: '绩效周期治理', reason: '绩效方案与考核周期配置适合在电脑端操作。' },
  { pattern: '/hr/relations', matchType: 'prefix', title: '员工关系台账', reason: '工伤与劳资争议专卷管理适合在电脑端操作。' },

  { pattern: '/admin/supplier', matchType: 'prefix', title: '供应商准入与评分', reason: '供应商多维评审台账适合在电脑端操作。' },
  { pattern: '/office/rfqs', matchType: 'prefix', title: '询价比价后台', reason: '多供应商报价横向对比表适合在电脑端操作。' },
  { pattern: '/admin/consumable', matchType: 'prefix', title: '耗材库存台账', reason: '多仓批次进销存台账适合在电脑端操作。' },
  { pattern: '/admin/seal', matchType: 'prefix', title: '印章台账后台', reason: '印章保管与登记台账适合在电脑端操作。' },
  { pattern: '/admin/license', matchType: 'prefix', title: '证照台账后台', reason: '证照年检与借阅台账适合在电脑端操作。' },
  { pattern: '/admin/visitor', matchType: 'prefix', title: '访客管理后台', reason: '访客登记批量审核适合在电脑端操作。' },
  { pattern: '/admin/duty-schedule', matchType: 'prefix', title: '值班排班矩阵', reason: '跨周排班表矩阵适合在电脑端编排。' },
  { pattern: '/admin/risk-alerts', matchType: 'prefix', title: '行政风险告警台账', reason: '全量风险核查与处理适合在电脑端操作。' },
  { pattern: '/office/budget', matchType: 'prefix', title: '全面预算台账', reason: '多维预算编制与执行监控表适合在电脑端操作。' },
  { pattern: '/office/invoice', matchType: 'prefix', title: '发票核验台账', reason: '大批量发票验真与台账核销适合在电脑端操作。' },
  { pattern: '/crm/leads', matchType: 'prefix', title: '线索池与派单规则', reason: '线索批量清洗与自动派单规则配置适合在电脑端操作。' },
  { pattern: '/office/crm/leads', matchType: 'prefix', title: '线索池与派单规则', reason: '线索批量清洗与自动派单规则配置适合在电脑端操作。' },
  { pattern: '/office/crm/campaigns', matchType: 'prefix', title: '营销活动管理', reason: '营销群发与转化漏斗配置适合在电脑端操作。' },
  { pattern: '/crm/products', matchType: 'prefix', title: '产品与价目表后台', reason: '多级价目表与产品规格维护适合在电脑端操作。' },
  { pattern: '/office/crm/products', matchType: 'prefix', title: '产品与价目表后台', reason: '多级价目表与产品规格维护适合在电脑端操作。' },
  { pattern: '/office/crm/price-books', matchType: 'prefix', title: '价目表配置', reason: '阶梯价目表维护适合在电脑端操作。' },
  { pattern: '/crm/receivables', matchType: 'prefix', title: '回款核销与提成后台', reason: '多期回款核销与业绩提成结算适合在电脑端操作。' },
  { pattern: '/office/crm/receivables', matchType: 'prefix', title: '回款核销与提成后台', reason: '多期回款核销与业绩提成结算适合在电脑端操作。' },
];

export function matchUnsupportedMobileRoute(pathname: string): UnsupportedMobileRouteRule | null {
  const normalized = pathname.trim().toLowerCase();
  for (const rule of MOBILE_UNSUPPORTED_ROUTES) {
    if (rule.matchType === 'exact' && normalized === rule.pattern) {
      return rule;
    }
    if (rule.matchType === 'prefix' && (normalized === rule.pattern || normalized.startsWith(`${rule.pattern}/`) || normalized.startsWith(rule.pattern))) {
      return rule;
    }
  }
  return null;
}

function readAllowedSet(): Set<string> {
  try {
    const raw = sessionStorage.getItem(SESSION_ALLOW_KEY);
    if (!raw) return new Set();
    const parsed = JSON.parse(raw) as unknown;
    return Array.isArray(parsed) ? new Set(parsed.filter((item): item is string => typeof item === 'string')) : new Set();
  } catch {
    return new Set();
  }
}

export function isRouteTemporarilyAllowed(pathname: string): boolean {
  return readAllowedSet().has(pathname.trim().toLowerCase());
}

export function allowRouteTemporarily(pathname: string): void {
  const set = readAllowedSet();
  set.add(pathname.trim().toLowerCase());
  try {
    sessionStorage.setItem(SESSION_ALLOW_KEY, JSON.stringify(Array.from(set)));
  } catch {
    // 忽略隐私模式存储限制
  }
}
