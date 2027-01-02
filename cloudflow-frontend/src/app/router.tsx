import React, { Suspense } from 'react';
import {
  createBrowserRouter,
  isRouteErrorResponse,
  Navigate,
  Outlet,
  useRouteError,
} from 'react-router-dom';
import { LoginPage } from '@/pages/auth/LoginPage';
import { AppShell } from '@/components/patterns/app-shell/AppShell';
import { PageLoading } from '@/components/common/PageLoading';
import { RouteGuard } from '@/components/common/RouteGuard';
import { Result404, Result500 } from '@/components/common/result';
import { DynamicMenuRoute } from './DynamicMenuRoute';

/* 阶段 0~1 核心工作台与系统治理页（全部基于 ui-vault 设计系统） */
const WorkplacePage = React.lazy(() => import('@/pages/workplace/WorkplacePage'));
const ProfilePage = React.lazy(() => import('@/pages/workplace/ProfilePage'));
const CrmDashboardPage = React.lazy(() => import('@/pages/crm/CrmDashboardPage'));
const CrmMarketingLeadPage = React.lazy(() => import('@/pages/crm/CrmMarketingLeadPage'));
const CrmCustomerWorkspacePage = React.lazy(() => import('@/pages/crm/CrmCustomerWorkspacePage'));
const CrmOpportunityQuotePage = React.lazy(() => import('@/pages/crm/CrmOpportunityQuotePage'));
const CrmProductPricePage = React.lazy(() => import('@/pages/crm/CrmProductPricePage'));
const CrmReceivablePerformancePage = React.lazy(() => import('@/pages/crm/CrmReceivablePerformancePage'));
const CrmActivityTicketPage = React.lazy(() => import('@/pages/crm/CrmActivityTicketPage'));
const ApprovalCenterPage = React.lazy(() => import('@/pages/workflow/ApprovalCenterPage'));
const LaunchCatalogPage = React.lazy(() => import('@/pages/workflow/LaunchCatalogPage'));
const ProcessManagePage = React.lazy(() => import('@/pages/workflow/ProcessManagePage'));
const ProcessDesignerPage = React.lazy(() => import('@/pages/workflow/ProcessDesignerPage'));
const FormManagePage = React.lazy(() => import('@/pages/workflow/FormManagePage'));
const TemplateMarketPage = React.lazy(() => import('@/pages/workflow/TemplateMarketPage'));
const WorkflowMonitorPage = React.lazy(() => import('@/pages/workflow/WorkflowMonitorPage'));

/* 系统治理与平台能力整合页 */
const OrganizationUsersPage = React.lazy(() => import('@/pages/system/organization/OrganizationUsersPage'));
const RolePermissionPage = React.lazy(() => import('@/pages/system/access/RolePermissionPage'));
const MenuManagePage = React.lazy(() => import('@/pages/system/access/MenuManagePage'));
const DictManagePage = React.lazy(() => import('@/pages/system/config/DictManagePage'));
const ParamConfigPage = React.lazy(() => import('@/pages/system/config/ParamConfigPage'));
const BusinessRulePage = React.lazy(() => import('@/pages/system/config/BusinessRulePage'));
const TenantManagePage = React.lazy(() => import('@/pages/system/tenant/TenantManagePage'));
const TenantPackagePage = React.lazy(() => import('@/pages/system/tenant/TenantPackagePage'));
const DataSourcePage = React.lazy(() => import('@/pages/system/tenant/DataSourcePage'));
const MessageAdminPage = React.lazy(() => import('@/pages/system/message/MessageAdminPage'));
const JobSchedulePage = React.lazy(() => import('@/pages/system/job/JobSchedulePage'));
const HolidayCalendarPage = React.lazy(() => import('@/pages/system/holiday/HolidayCalendarPage'));
const FileManagePage = React.lazy(() => import('@/pages/system/storage/FileManagePage'));
const ImportCenterPage = React.lazy(() => import('@/pages/system/storage/ImportCenterPage'));
const PrintTemplatePage = React.lazy(() => import('@/pages/system/storage/PrintTemplatePage'));
const BiDashboardPage = React.lazy(() => import('@/pages/system/bi/BiDashboardPage'));
const CodegenPage = React.lazy(() => import('@/pages/system/codegen/CodegenPage'));
const ImIntegrationPage = React.lazy(() => import('@/pages/system/integration/ImIntegrationPage'));
const OauthClientPage = React.lazy(() => import('@/pages/system/integration/OauthClientPage'));
const PortalAccountPage = React.lazy(() => import('@/pages/system/integration/PortalAccountPage'));
const AutomationCenterPage = React.lazy(() => import('@/pages/system/automation/AutomationCenterPage'));
const WebhookCenterPage = React.lazy(() => import('@/pages/system/integration/WebhookCenterPage'));
const ClientReleaseManagePage = React.lazy(() => import('@/pages/system/release/ClientReleaseManagePage'));
const LogAuditCenterPage = React.lazy(() => import('@/pages/system/security/LogAuditCenterPage'));
const AccessControlPage = React.lazy(() => import('@/pages/system/security/AccessControlPage'));
const ObservabilityPage = React.lazy(() => import('@/pages/system/security/ObservabilityPage'));

/* 协同办公 OA 重构高密度工作台（全部基于 ui-vault 设计系统） */
const MeetingCenterPage = React.lazy(() => import('@/pages/oa/meeting/MeetingCenterPage'));
const ScheduleCalendarPage = React.lazy(() => import('@/pages/oa/schedule/ScheduleCalendarPage'));
const EmployeeDirectoryPage = React.lazy(() => import('@/pages/oa/directory/EmployeeDirectoryPage'));
const VisitorManagePage = React.lazy(() => import('@/pages/oa/admin/VisitorManagePage'));
const DutyRosterPage = React.lazy(() => import('@/pages/oa/admin/DutyRosterPage'));
const RiskAlertCenterPage = React.lazy(() => import('@/pages/oa/admin/RiskAlertCenterPage'));
const SealLicenseCenterPage = React.lazy(() => import('@/pages/oa/seal-license/SealLicenseCenterPage'));
const VehicleCenterPage = React.lazy(() => import('@/pages/oa/vehicle/VehicleCenterPage'));
const KnowledgeBasePage = React.lazy(() => import('@/pages/oa/knowledge/KnowledgeBasePage'));
const ConsumableCenterPage = React.lazy(() => import('@/pages/oa/consumable/ConsumableCenterPage'));
const AssetWorkspacePage = React.lazy(() => import('@/pages/oa/asset/AssetWorkspacePage'));
const SupplierWorkspacePage = React.lazy(() => import('@/pages/oa/procurement/SupplierWorkspacePage'));
const ProcurementRfqPage = React.lazy(() => import('@/pages/oa/procurement/ProcurementRfqPage'));
const ProjectWorkspacePage = React.lazy(() => import('@/pages/oa/project/ProjectWorkspacePage'));
const TimesheetCenterPage = React.lazy(() => import('@/pages/oa/project/TimesheetCenterPage'));
const ContractCenterPage = React.lazy(() => import('@/pages/oa/contract/ContractCenterPage'));
const BudgetCenterPage = React.lazy(() => import('@/pages/oa/finance/BudgetCenterPage'));
const ExpensePaymentCenterPage = React.lazy(() => import('@/pages/oa/finance/ExpensePaymentCenterPage'));
const InvoiceCenterPage = React.lazy(() => import('@/pages/oa/finance/InvoiceCenterPage'));
const FinanceAccountingPage = React.lazy(() => import('@/pages/oa/finance/FinanceAccountingPage'));
const V2DepthWorkspacePage = React.lazy(() => import('@/pages/v2/V2DepthWorkspacePage'));

/* 人力资源 HR 重构高密度工作台（全部基于 ui-vault 设计系统） */
const HrOverviewPage = React.lazy(() => import('@/pages/hr/HrOverviewPage'));
const HrPeopleOrgPage = React.lazy(() => import('@/pages/hr/HrPeopleOrgPage'));
const HrLifecycleSettlementPage = React.lazy(() => import('@/pages/hr/HrLifecycleSettlementPage'));
const HrRecruitmentPage = React.lazy(() => import('@/pages/hr/HrRecruitmentPage'));
const HrAttendanceLeavePage = React.lazy(() => import('@/pages/hr/HrAttendanceLeavePage'));
const HrPayrollAdvancePage = React.lazy(() => import('@/pages/hr/HrPayrollAdvancePage'));
const HrPerformanceTalentPage = React.lazy(() => import('@/pages/hr/HrPerformanceTalentPage'));
const HrEmployeeRelationPage = React.lazy(() => import('@/pages/hr/HrEmployeeRelationPage'));
const HrEssCenterPage = React.lazy(() => import('@/pages/hr/HrEssCenterPage'));
const HrMobileCheckinPage = React.lazy(() => import('@/pages/hr/HrMobileCheckinPage'));

/* 客户门户与 OAuth2 授权页 */
const PortalPage = React.lazy(() => import('@/pages/portal/PortalPage'));
const PortalKnowledgePage = React.lazy(() => import('@/pages/portal/PortalKnowledgePage'));
const PortalTicketPage = React.lazy(() => import('@/pages/portal/PortalTicketPage'));
const PortalContractPage = React.lazy(() => import('@/pages/portal/PortalContractPage'));
const PortalFinancePage = React.lazy(() => import('@/pages/portal/PortalFinancePage'));
const OauthAuthorizationPage = React.lazy(() => import('@/pages/OauthAuthorizationPage'));

const Loading = () => <PageLoading tip="正在加载工作区…" />;

const withSuspense = (node: React.ReactNode) => (
  <Suspense fallback={<Loading />}>{node}</Suspense>
);

const guarded = (node: React.ReactNode, requiredPermissions: string[] = []) => (
  <RouteGuard requiredPermissions={requiredPermissions}>{withSuspense(node)}</RouteGuard>
);

const ModernRouteErrorPage = () => {
  const error = useRouteError();

  if (isRouteErrorResponse(error)) {
    if (error.status === 404) {
      return <Result404 />;
    }
    return <Result500 error={new Error(error.statusText || '路由资源加载失败')} />;
  }

  return <Result500 error={error instanceof Error ? error : new Error('发生了未知错误')} />;
};

export const router = createBrowserRouter([
  {
    path: '/portal/:tenantCode/login',
    element: withSuspense(<PortalPage key="portal-login" mode="login" />),
    errorElement: <ModernRouteErrorPage />,
  },
  {
    path: '/portal/:tenantCode/activate',
    element: withSuspense(<PortalPage key="portal-activate" mode="activate" />),
    errorElement: <ModernRouteErrorPage />,
  },
  {
    path: '/portal/:tenantCode',
    element: withSuspense(<PortalPage key="portal-session" mode="session" />),
    errorElement: <ModernRouteErrorPage />,
  },
  {
    path: '/portal/:tenantCode/knowledge',
    element: withSuspense(<PortalKnowledgePage />),
    errorElement: <ModernRouteErrorPage />,
  },
  {
    path: '/portal/:tenantCode/tickets',
    element: withSuspense(<PortalTicketPage />),
    errorElement: <ModernRouteErrorPage />,
  },
  {
    path: '/portal/:tenantCode/contracts',
    element: withSuspense(<PortalContractPage />),
    errorElement: <ModernRouteErrorPage />,
  },
  {
    path: '/portal/:tenantCode/finance',
    element: withSuspense(<PortalFinancePage />),
    errorElement: <ModernRouteErrorPage />,
  },
  {
    path: '/workflow/task/:taskId',
    element: guarded(<ApprovalCenterPage />),
    errorElement: <ModernRouteErrorPage />,
  },
  {
    path: '/oauth2/authorize',
    element: withSuspense(<OauthAuthorizationPage />),
    errorElement: <ModernRouteErrorPage />,
  },
  {
    path: '/login',
    element: <LoginPage initialMode="login" />,
    errorElement: <ModernRouteErrorPage />,
  },
  {
    path: '/register',
    element: <LoginPage initialMode="register" />,
    errorElement: <ModernRouteErrorPage />,
  },
  {
    element: (
      <RouteGuard>
        <Outlet />
      </RouteGuard>
    ),
    errorElement: <ModernRouteErrorPage />,
    children: [
      {
        element: <AppShell />,
        errorElement: <ModernRouteErrorPage />,
        children: [
          { index: true, element: guarded(<WorkplacePage />) },
          { path: '/dashboard', element: guarded(<WorkplacePage />) },
          { path: '/profile', element: guarded(<ProfilePage defaultTab="profile" />, ['system:user:profile:view']) },
          { path: '/workspace/im-bindings', element: guarded(<ProfilePage defaultTab="im" />, ['system:user:profile:view']) },
          { path: '/workspace/oauth2-grants', element: guarded(<ProfilePage defaultTab="oauth" />, ['system:user:profile:view']) },

          /* 组织与权限 */
          { path: '/system/users', element: guarded(<OrganizationUsersPage defaultTab="users" />, ['system:user:list']) },
          { path: '/system/user', element: guarded(<OrganizationUsersPage defaultTab="users" />, ['system:user:list']) },
          { path: '/system/dept', element: guarded(<OrganizationUsersPage defaultTab="orgchart" />, ['system:dept:list']) },
          { path: '/system/post', element: guarded(<OrganizationUsersPage defaultTab="posts" />, ['system:post:list']) },
          { path: '/org-structure', element: guarded(<OrganizationUsersPage defaultTab="orgchart" />, ['system:dept:list']) },
          { path: '/system/roles', element: guarded(<RolePermissionPage />, ['system:role:list']) },
          { path: '/system/role', element: guarded(<RolePermissionPage />, ['system:role:list']) },
          { path: '/system/menus', element: guarded(<MenuManagePage />, ['system:menu:list']) },
          { path: '/system/menu', element: guarded(<MenuManagePage />, ['system:menu:list']) },

          /* 字典、参数、业务规则 */
          { path: '/system/dict', element: guarded(<DictManagePage />, ['system:dict:list']) },
          { path: '/admin/dict', element: guarded(<DictManagePage />, ['system:dict:list']) },
          { path: '/system/config', element: guarded(<ParamConfigPage />, ['system:config:list']) },
          { path: '/system/business-rules', element: guarded(<BusinessRulePage />, ['system:rule:list']) },
          { path: '/system/rules', element: guarded(<BusinessRulePage />, ['system:rule:list']) },

          /* 多租户与数据源 */
          { path: '/system/tenant', element: guarded(<TenantManagePage />, ['system:tenant:list']) },
          { path: '/system/tenant-packages', element: guarded(<TenantPackagePage />, ['system:tenant-package:list']) },
          { path: '/system/data-sources', element: guarded(<DataSourcePage />, ['system:data-source:list']) },

          /* 消息、调度、节假日、存储与打印 */
          { path: '/system/message', element: guarded(<MessageAdminPage defaultTab="records" />, ['system:message:record:list']) },
          { path: '/message/channel', element: guarded(<MessageAdminPage defaultTab="channels" />, ['system:message:channel:list']) },
          { path: '/message/template', element: guarded(<MessageAdminPage defaultTab="templates" />, ['system:message:template:list']) },
          { path: '/message/record', element: guarded(<MessageAdminPage defaultTab="records" />, ['system:message:record:list']) },
          { path: '/system/job', element: guarded(<JobSchedulePage defaultViewMode="schedule" />, ['system:job:list']) },
          { path: '/system/job/log', element: guarded(<JobSchedulePage defaultViewMode="table" />, ['system:job:log:list']) },
          { path: '/system/holiday', element: guarded(<HolidayCalendarPage />, ['system:holiday:list']) },
          { path: '/holiday/calendar', element: guarded(<HolidayCalendarPage />, ['system:holiday:list']) },
          { path: '/holiday/date', element: guarded(<HolidayCalendarPage />, ['system:holiday:list']) },
          { path: '/system/file', element: guarded(<FileManagePage defaultTab="files" />, ['system:file:list']) },
          { path: '/system/file/config', element: guarded(<FileManagePage defaultTab="configs" />, ['system:file:config:list']) },
          { path: '/system/import', element: guarded(<ImportCenterPage />, ['system:import:list']) },
          { path: '/system/print/template', element: guarded(<PrintTemplatePage />, ['system:print:template:list']) },

          /* BI 与代码生成 */
          { path: '/system/bi', element: guarded(<BiDashboardPage />, ['system:report:dashboard:list']) },
          { path: '/report/dashboard', element: guarded(<BiDashboardPage />, ['system:report:dashboard:list']) },
          { path: '/report/chart', element: guarded(<BiDashboardPage />, ['system:report:chart:list']) },
          { path: '/system/codegen', element: guarded(<CodegenPage />, ['system:codegen:list']) },

          /* IM、OAuth2、门户 */
          { path: '/system/im', element: guarded(<ImIntegrationPage defaultTab="config" />, ['system:im:config:list']) },
          { path: '/system/im/config', element: guarded(<ImIntegrationPage defaultTab="config" />, ['system:im:config:list']) },
          { path: '/system/im/sync', element: guarded(<ImIntegrationPage defaultTab="sync" />, ['system:im:sync:list']) },
          { path: '/system/im/bindings', element: guarded(<ImIntegrationPage defaultTab="bindings" />, ['system:im:binding:list']) },
          { path: '/system/oauth2-clients', element: guarded(<OauthClientPage />, ['system:oauth2:client:list']) },
          { path: '/system/portal-users', element: guarded(<PortalAccountPage />, ['system:portal:user:list']) },
          { path: '/system/automation', element: guarded(<AutomationCenterPage />, ['system:automation:list']) },
          { path: '/system/webhooks', element: guarded(<WebhookCenterPage />, ['system:webhook:list']) },
          { path: '/system/client-releases', element: guarded(<ClientReleaseManagePage />, ['system:desktop-release:list']) },

          /* 审计日志、访问控制与可观测性 */
          { path: '/system/logs', element: guarded(<LogAuditCenterPage defaultTab="operations" />, ['system:log:list']) },
          { path: '/system/log/operation', element: guarded(<LogAuditCenterPage defaultTab="operations" />, ['system:log:list']) },
          { path: '/system/log/login', element: guarded(<LogAuditCenterPage defaultTab="logins" />, ['system:login-log:list']) },
          { path: '/system/log/audit', element: guarded(<LogAuditCenterPage defaultTab="audits" />, ['system:audit:list']) },
          { path: '/system/security', element: guarded(<AccessControlPage defaultTab="online" />, ['system:online:list']) },
          { path: '/system/online', element: guarded(<AccessControlPage defaultTab="online" />, ['system:online:list']) },
          { path: '/system/ip-acl', element: guarded(<AccessControlPage defaultTab="ip" />, ['system:ipAcl:list']) },
          { path: '/system/api-ratelimit', element: guarded(<AccessControlPage defaultTab="ratelimit" />, ['system:ratelimit:list']) },
          { path: '/system/user-blacklist', element: guarded(<AccessControlPage defaultTab="blacklist" />, ['system:blacklist:list']) },
          { path: '/system/observability', element: guarded(<ObservabilityPage defaultTab="errors" />, ['system:observability:list']) },
          { path: '/system/cache', element: guarded(<ObservabilityPage defaultTab="cache" />, ['system:cache:list']) },

          /* 协同办公 OA 高密度工作台（含旧路由兼容别名） */
          { path: '/schedule', element: guarded(<ScheduleCalendarPage />, ['oa:schedule:list']) },
          { path: '/meeting-room', element: guarded(<MeetingCenterPage defaultTab="rooms" />, ['oa:meeting-room:list']) },
          { path: '/office/meeting-minutes', element: guarded(<MeetingCenterPage defaultTab="minutes" />, ['oa:meeting:list']) },
          { path: '/office/my-meetings', element: guarded(<MeetingCenterPage defaultTab="mine" />, ['oa:meeting:mine']) },
          { path: '/admin/meeting-board', element: guarded(<MeetingCenterPage defaultTab="board" />, ['oa:meeting:board']) },
          { path: '/admin/meeting-usage', element: guarded(<MeetingCenterPage defaultTab="rooms" />, ['oa:meeting:usage']) },
          { path: '/office/contact', element: guarded(<EmployeeDirectoryPage />, ['oa:contact:list']) },
          { path: '/office/knowledge', element: guarded(<KnowledgeBasePage />, ['oa:knowledge:list']) },
          { path: '/admin/visitor', element: guarded(<VisitorManagePage />, ['oa:visitor:list']) },
          { path: '/admin/duty-schedule', element: guarded(<DutyRosterPage />, ['oa:duty:list']) },
          { path: '/admin/risk-alerts', element: guarded(<RiskAlertCenterPage />, ['oa:risk:list']) },
          { path: '/admin/seal', element: guarded(<SealLicenseCenterPage defaultTab="seals" />, ['oa:seal:list']) },
          { path: '/admin/license', element: guarded(<SealLicenseCenterPage defaultTab="licenses" />, ['oa:license:list']) },
          { path: '/admin/borrow-management', element: guarded(<SealLicenseCenterPage defaultTab="overview" />, ['oa:borrow:list']) },
          { path: '/office/seal-application', element: guarded(<SealLicenseCenterPage defaultTab="sealApps" />, ['oa:seal:list']) },
          { path: '/office/license-borrow', element: guarded(<SealLicenseCenterPage defaultTab="licenseBorrows" />, ['oa:license:list']) },
          { path: '/admin/vehicle/list', element: guarded(<VehicleCenterPage defaultTab="vehicles" />, ['oa:vehicle:list']) },
          { path: '/admin/vehicle/booking', element: guarded(<VehicleCenterPage defaultTab="usage" />, ['oa:vehicle:booking']) },
          { path: '/admin/vehicle/usage', element: guarded(<VehicleCenterPage defaultTab="usage" />, ['oa:vehicle:usage']) },
          { path: '/admin/consumable', element: guarded(<ConsumableCenterPage defaultTab="materials" defaultMaterialSubView="master" />, ['oa:consumable:list']) },
          { path: '/admin/consumable-ledger', element: guarded(<ConsumableCenterPage defaultTab="inventory" />, ['oa:consumable-ledger:list']) },
          { path: '/admin/consumable-reports', element: guarded(<ConsumableCenterPage defaultTab="materials" defaultMaterialSubView="stockReport" />, ['oa:consumable-report:list']) },
          { path: '/admin/consumable-request', element: guarded(<ConsumableCenterPage defaultTab="requests" />, ['oa:consumable-request:list']) },
          { path: '/admin/asset', element: guarded(<AssetWorkspacePage defaultTab="assets" />, ['oa:asset:list']) },
          { path: '/admin/operations/asset-categories', element: guarded(<AssetWorkspacePage defaultTab="assets" />, ['oa:asset:list']) },
          { path: '/admin/reports/assets', element: guarded(<AssetWorkspacePage defaultTab="depreciation" />, ['oa:asset:report']) },
          { path: '/admin/supplier', element: guarded(<SupplierWorkspacePage />, ['oa:supplier:list']) },
          { path: '/admin/operations/supplier-categories', element: guarded(<SupplierWorkspacePage />, ['oa:supplier:list']) },
          { path: '/admin/reports/suppliers', element: guarded(<SupplierWorkspacePage />, ['oa:supplier:report']) },
          { path: '/office/purchase-request', element: guarded(<ProcurementRfqPage defaultTab="purchase" />, ['oa:purchase:list']) },
          { path: '/office/rfqs', element: guarded(<ProcurementRfqPage defaultTab="rfq" />, ['oa:rfq:list']) },
          { path: '/admin/reports/rfqs', element: guarded(<ProcurementRfqPage defaultTab="rfq" />, ['oa:rfq:report']) },
          { path: '/office/project', element: guarded(<ProjectWorkspacePage defaultTab="projects" />, ['oa:project:list']) },
          { path: '/admin/project-wbs', element: guarded(<ProjectWorkspacePage defaultTab="board" />, ['oa:project:wbs']) },
          { path: '/office/project/templates', element: guarded(<ProjectWorkspacePage defaultTab="templates" />, ['oa:project-template:list']) },
          { path: '/admin/reports/projects', element: guarded(<ProjectWorkspacePage defaultTab="projects" />, ['oa:project:report']) },
          { path: '/office/project/timesheets', element: guarded(<TimesheetCenterPage defaultTab="timesheet" />, ['oa:timesheet:list']) },
          { path: '/admin/operations/activity-catalog', element: guarded(<TimesheetCenterPage defaultTab="catalog" />, ['oa:activity-cost:list']) },
          { path: '/office/contracts', element: guarded(<ContractCenterPage defaultTab="contracts" />, ['oa:contract:list']) },
          { path: '/oa/contract-threshold', element: guarded(<ContractCenterPage defaultTab="thresholds" />, ['oa:contract:threshold:list']) },
          { path: '/office/contracts/term-templates', element: guarded(<ContractCenterPage defaultTab="templates" />, ['oa:contract-template:list']) },
          { path: '/admin/reports/contracts', element: guarded(<ContractCenterPage defaultTab="contracts" />, ['oa:contract:report']) },
          { path: '/office/budget', element: guarded(<BudgetCenterPage />, ['oa:budget:list']) },
          { path: '/expense/claim', element: guarded(<ExpensePaymentCenterPage defaultTab="expenses" />, ['oa:expense:list']) },
          { path: '/payment/request', element: guarded(<ExpensePaymentCenterPage defaultTab="payments" />, ['oa:payment:list']) },
          { path: '/office/business-trip', element: guarded(<ExpensePaymentCenterPage defaultTab="trips" />, ['oa:trip:list']) },
          { path: '/office/invoice', element: guarded(<InvoiceCenterPage />, ['oa:invoice:list']) },
          { path: '/office/accounting', element: guarded(<FinanceAccountingPage />, ['oa:payment:list']) },
          { path: '/v2/workspace', element: <V2DepthWorkspacePage /> },
          { path: '/mobile/field-ops', element: <V2DepthWorkspacePage defaultTab="field" /> },

          /* 客户关系 CRM 高密度工作台（7 大闭环工作台 + 既有路由兼容别名） */
          { path: '/crm/dashboard', element: guarded(<CrmDashboardPage />, ['crm:customer:list']) },
          { path: '/office/crm/dashboard', element: guarded(<CrmDashboardPage />, ['crm:customer:list']) },
          { path: '/office/crm/reports', element: guarded(<CrmDashboardPage />, ['crm:customer:list']) },
          { path: '/crm/leads', element: guarded(<CrmMarketingLeadPage defaultTab="leads" />, ['crm:lead:list']) },
          { path: '/office/crm/leads', element: guarded(<CrmMarketingLeadPage defaultTab="leads" />, ['crm:lead:list']) },
          { path: '/office/crm/campaigns', element: guarded(<CrmMarketingLeadPage defaultTab="campaigns" />, ['crm:campaign:list']) },
          { path: '/office/crm/assignment-rules', element: guarded(<CrmMarketingLeadPage defaultTab="rules" />, ['crm:assignment:list']) },
          { path: '/crm/customers', element: guarded(<CrmCustomerWorkspacePage defaultFilterView="ALL" />, ['crm:customer:list']) },
          { path: '/crm/customers/:customerId', element: guarded(<CrmCustomerWorkspacePage defaultFilterView="ALL" />, ['crm:customer:list']) },
          { path: '/office/crm', element: guarded(<CrmDashboardPage />, ['crm:customer:list']) },
          { path: '/office/crm/customers', element: guarded(<CrmCustomerWorkspacePage defaultFilterView="ALL" />, ['crm:customer:list']) },
          { path: '/office/crm/customer/:customerId', element: guarded(<CrmCustomerWorkspacePage defaultFilterView="ALL" />, ['crm:customer:list']) },
          { path: '/office/crm/pool', element: guarded(<CrmCustomerWorkspacePage defaultFilterView="POOL" />, ['crm:customer:list']) },
          { path: '/crm/opportunities', element: guarded(<CrmOpportunityQuotePage defaultTab="board" />, ['crm:opportunity:list']) },
          { path: '/office/crm/opportunities', element: guarded(<CrmOpportunityQuotePage defaultTab="board" />, ['crm:opportunity:list']) },
          { path: '/office/crm/quotes', element: guarded(<CrmOpportunityQuotePage defaultTab="quotes" />, ['crm:quote:list']) },
          { path: '/office/crm/sales-stages', element: guarded(<CrmOpportunityQuotePage defaultTab="stages" />, ['crm:opportunity:list']) },
          { path: '/crm/products', element: guarded(<CrmProductPricePage defaultTab="products" />, ['crm:product:list']) },
          { path: '/office/crm/products', element: guarded(<CrmProductPricePage defaultTab="products" />, ['crm:product:list']) },
          { path: '/office/crm/price-books', element: guarded(<CrmProductPricePage defaultTab="price-books" />, ['crm:price-book:list']) },
          { path: '/crm/receivables', element: guarded(<CrmReceivablePerformancePage defaultTab="receivables" />, ['crm:receivable:list']) },
          { path: '/office/crm/receivables', element: guarded(<CrmReceivablePerformancePage defaultTab="receivables" />, ['crm:receivable:list']) },
          { path: '/office/crm/renewals', element: guarded(<CrmReceivablePerformancePage defaultTab="renewals" />, ['crm:renewal:list']) },
          { path: '/office/crm/sales-targets', element: guarded(<CrmReceivablePerformancePage defaultTab="targets" />, ['crm:sales-target:list']) },
          { path: '/office/crm/commissions', element: guarded(<CrmReceivablePerformancePage defaultTab="commissions" />, ['crm:commission:list']) },
          { path: '/crm/service', element: guarded(<CrmActivityTicketPage defaultTab="activities" />, ['crm:activity:list']) },
          { path: '/office/crm/activity', element: guarded(<CrmActivityTicketPage defaultTab="activities" />, ['crm:activity:list']) },
          { path: '/office/crm/activities', element: guarded(<CrmActivityTicketPage defaultTab="activities" />, ['crm:activity:list']) },
          { path: '/office/crm/emails', element: guarded(<CrmActivityTicketPage defaultTab="emails" />, ['crm:email:list']) },
          { path: '/office/crm/tickets', element: guarded(<CrmActivityTicketPage defaultTab="tickets" />, ['crm:ticket:list']) },
          { path: '/workflow/tasks', element: guarded(<ApprovalCenterPage defaultTab="TODO" />) },
          { path: '/workflow/drafts', element: guarded(<ApprovalCenterPage defaultTab="DRAFTS" />) },
          { path: '/tasks', element: guarded(<ApprovalCenterPage defaultTab="TODO" />) },
          { path: '/my-apps', element: guarded(<ApprovalCenterPage defaultTab="INITIATED" />) },
          { path: '/workflow/launch', element: guarded(<LaunchCatalogPage />, ['workflow:process:start']) },
          { path: '/workplace', element: guarded(<LaunchCatalogPage />, ['workflow:process:start']) },
          { path: '/workflow/definitions', element: guarded(<ProcessManagePage />, ['workflow:definition:list']) },
          { path: '/workflow/designer', element: guarded(<ProcessDesignerPage />, ['workflow:definition:list']) },
          { path: '/workflow/design', element: guarded(<ProcessDesignerPage />, ['workflow:definition:list']) },
          { path: '/workflow/create', element: guarded(<ProcessDesignerPage />, ['workflow:definition:list']) },
          { path: '/workflow/forms', element: guarded(<FormManagePage />, ['workflow:form:list']) },
          { path: '/workflow/templates', element: guarded(<TemplateMarketPage />, ['workflow:template:list']) },
          { path: '/templates/manage', element: guarded(<TemplateMarketPage />, ['workflow:template:list']) },
          { path: '/workflow/monitor', element: guarded(<WorkflowMonitorPage />, ['workflow:monitor:list']) },
          { path: '/workflow/search-instance/:instanceId', element: guarded(<WorkflowMonitorPage />, ['workflow:process:view']) },
          { path: '/workflow/versions/:workflowId', element: guarded(<ProcessManagePage />, ['workflow:definition:view']) },
          { path: '/workflow/my-agents', element: guarded(<ApprovalCenterPage defaultOpenAgents />) },
          /* 人力资源 HR 高密度工作台（9 个标准入口 + 旧路由兼容别名） */
          { path: '/hr/overview', element: guarded(<HrOverviewPage />, ['hr:dashboard:view']) },
          { path: '/hr/dashboard', element: guarded(<HrOverviewPage />, ['hr:dashboard:view']) },
          { path: '/hr/people', element: guarded(<HrPeopleOrgPage defaultTab="roster" />, ['hr:employee:list']) },
          { path: '/hr/employees', element: guarded(<HrPeopleOrgPage defaultTab="roster" />, ['hr:employee:list']) },
          { path: '/hr/organization', element: guarded(<HrPeopleOrgPage defaultTab="org" />, ['hr:organization:list']) },
          { path: '/hr/skills', element: guarded(<HrPeopleOrgPage defaultTab="skills" />, ['hr:skill:list']) },
          { path: '/hr/skill-gap', element: guarded(<HrPeopleOrgPage defaultTab="skills" />, ['hr:skill:list']) },
          { path: '/hr/lifecycle', element: guarded(<HrLifecycleSettlementPage defaultTab="applications" />, ['hr:lifecycle:list']) },
          { path: '/hr/final-settlements', element: guarded(<HrLifecycleSettlementPage defaultTab="settlements" />, ['hr:settlement:list']) },
          { path: '/hr/severance-rules', element: guarded(<HrLifecycleSettlementPage defaultTab="rules" />, ['hr:severance:manage']) },
          { path: '/hr/exit-interviews', element: guarded(<HrLifecycleSettlementPage defaultTab="interviews" />, ['hr:exit-interview:manage']) },
          { path: '/hr/recruitment', element: guarded(<HrRecruitmentPage defaultTab="requisitions" />, ['hr:recruitment:list']) },
          { path: '/hr/referrals', element: guarded(<HrRecruitmentPage defaultTab="referrals" />, ['hr:referral:list']) },
          { path: '/hr/attendance', element: guarded(<HrAttendanceLeavePage defaultTab="records" />, ['hr:attendance:list']) },
          { path: '/hr/overtime', element: guarded(<HrAttendanceLeavePage defaultTab="overtime" />, ['hr:overtime:list']) },
          { path: '/hr/shift-requests', element: guarded(<HrAttendanceLeavePage defaultTab="shift-requests" />, ['hr:shift-request:list']) },
          { path: '/hr/attendance-appeals', element: guarded(<HrAttendanceLeavePage defaultTab="appeals" />, ['hr:attendance:appeal:list']) },
          { path: '/leave/apply', element: guarded(<HrAttendanceLeavePage defaultTab="leave" />, ['hr:attendance:list']) },
          { path: '/hr/payroll', element: guarded(<HrPayrollAdvancePage defaultTab="batches" />, ['hr:compensation:list']) },
          { path: '/hr/compensation', element: guarded(<HrPayrollAdvancePage defaultTab="batches" />, ['hr:compensation:list']) },
          { path: '/hr/salary', element: guarded(<HrPayrollAdvancePage defaultTab="batches" />, ['hr:compensation:list']) },
          { path: '/hr/advances', element: guarded(<HrPayrollAdvancePage defaultTab="advances" />, ['hr:advance:list']) },
          { path: '/hr/benefits', element: guarded(<HrPayrollAdvancePage defaultTab="benefits" />, ['hr:benefit:list']) },
          { path: '/hr/mall', element: guarded(<HrPayrollAdvancePage defaultTab="mall" />, ['hr:benefit:list']) },
          { path: '/hr/performance', element: guarded(<HrPerformanceTalentPage defaultTab="appraisal" />, ['hr:performance:list']) },
          { path: '/hr/appraisal-cycles', element: guarded(<HrPerformanceTalentPage defaultTab="appraisal" />, ['hr:appraisal:list']) },
          { path: '/hr/training', element: guarded(<HrPerformanceTalentPage defaultTab="training" />, ['hr:training:list']) },
          { path: '/hr/training-recoveries', element: guarded(<HrPerformanceTalentPage defaultTab="recoveries" />, ['hr:training-recovery:manage']) },
          { path: '/hr/talent', element: guarded(<HrPerformanceTalentPage defaultTab="talent" />, ['hr:talent:list']) },
          { path: '/hr/relations', element: guarded(<HrEmployeeRelationPage defaultTab="grievances" />, ['hr:grievance:list']) },
          { path: '/hr/grievances', element: guarded(<HrEmployeeRelationPage defaultTab="grievances" />, ['hr:grievance:list']) },
          { path: '/hr/labor-disputes', element: guarded(<HrEmployeeRelationPage defaultTab="disputes" />, ['hr:dispute:list']) },
          { path: '/hr/work-injuries', element: guarded(<HrEmployeeRelationPage defaultTab="work-injuries" />, ['hr:work-injury:list']) },
          { path: '/hr/ess', element: guarded(<HrEssCenterPage />, ['hr:ess:view']) },
          { path: '/hr/ess-portal', element: guarded(<HrEssCenterPage />, ['hr:ess:view']) },
          { path: '/hr/mobile-checkin', element: guarded(<HrMobileCheckinPage />, ['hr:ess:view']) },
          { path: '/hr/my/leave', element: guarded(<HrAttendanceLeavePage defaultTab="leave" />, ['hr:attendance:list']) },
          { path: '/hr/my/overtime', element: guarded(<HrAttendanceLeavePage defaultTab="overtime" />, ['hr:overtime:list']) },
          { path: '/hr/my/shift-requests', element: guarded(<HrAttendanceLeavePage defaultTab="shift-requests" />, ['hr:shift-request:list']) },
          { path: '/hr/my/advances', element: guarded(<HrPayrollAdvancePage defaultTab="advances" />, ['hr:advance:list']) },
          { path: '/hr/my/benefits', element: guarded(<HrPayrollAdvancePage defaultTab="benefits" />, ['hr:benefit:list']) },
          { path: '/hr/my/mall', element: guarded(<HrPayrollAdvancePage defaultTab="mall" />, ['hr:benefit:list']) },
          { path: '/hr/my/referrals', element: guarded(<HrRecruitmentPage defaultTab="referrals" />, ['hr:referral:list']) },
          { path: '*', element: <DynamicMenuRoute /> },
        ],
      },
    ],
  },
  {
    path: '*',
    element: <Navigate to="/" replace />,
  },
]);
