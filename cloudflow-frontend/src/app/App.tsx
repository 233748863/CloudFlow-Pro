import React, { useEffect } from 'react';
import { RouterProvider } from 'react-router-dom';
import { QueryClientProvider } from '@tanstack/react-query';
import { Toasts } from '@/components/ui/toast';
import { ErrorBoundary } from '@/components/ErrorBoundary';
import { TooltipLayer } from '@/components/common/Tooltip';
import { NavigationProgress } from '@/components/common/NavigationProgress';
import { PwaUpdatePrompt } from '@/components/common/PwaUpdatePrompt';
import { CustomTitleBar } from '@/components/layout/CustomTitleBar';
import { DesktopRuntimeCoordinator } from '@/components/desktop';
import { AuthProvider, useAuth } from '@/context/AuthContext';
import { ThemeProvider } from '@/context/ThemeContext';
import { router } from './router';
import { restoreUnlockedBodyScroll } from '@/utils/bodyScrollLock';
import { queryClient, queryKeys } from '@/lib/queryClient';
import { subscribeWsTopic, unsubscribeWsTopic } from '@/hooks/useWebSocket';
import { setNavigator } from '@/utils/navigation';
import { preloadConfigs } from '@/hooks/useSystemConfig';
import { SYS_PAGE_DEFAULT_PAGE_SIZE } from '@/constants/sysConfig';
import { dictDataApi } from '@/services/system/config';
import { transformDictData } from '@/utils/dictMapper';
import { isMobileTauriRuntime, isTauriRuntime } from '@/services/desktopConfig';

setNavigator((to, opts) => {
  void router.navigate(to, { replace: opts?.replace });
});

function AppInner() {
  const { user, hasPermission } = useAuth();
  const canReadLookups = hasPermission('system:lookup:read');

  useEffect(() => {
    restoreUnlockedBodyScroll();
  }, []);

  useEffect(() => {
    if (!user || !canReadLookups) {
      return;
    }

    void preloadConfigs([SYS_PAGE_DEFAULT_PAGE_SIZE]);

    const commonDicts = [
      'employee_status',
      'employee_type',
      'request_status',
      'contract_status',
      'invoice_status',
      'salary_slip_status',
      'crm_lead_status',
      'sys_currency',
      'severity_level',
      'announcement_status',
      'announcement_type',
      'announcement_priority',
      'workflow_status',
      'workflow_definition_status',
    ];

    commonDicts.forEach((dictType) => {
      queryClient.prefetchQuery({
        queryKey: queryKeys.dict(dictType),
        queryFn: async () => {
          const rawData = await dictDataApi.getByType(dictType);
          return transformDictData(rawData);
        },
        staleTime: 10 * 60 * 1000,
      });
    });
  }, [user, canReadLookups]);

  useEffect(() => {
    const invalidateWorkflow = (payload: { businessType?: string; businessId?: string | number }) => {
      if (payload?.businessType) {
        queryClient.invalidateQueries({ queryKey: ['business', payload.businessType, payload.businessId] });
      }
      queryClient.invalidateQueries({ queryKey: ['workflow'] });
      queryClient.invalidateQueries({ queryKey: ['stage0', 'workplace-overview'] });
      queryClient.invalidateQueries({ queryKey: ['stage0', 'approval-tasks'] });
      window.dispatchEvent(new CustomEvent('workflow-task-completed', { detail: payload }));
    };
    subscribeWsTopic('workflow.task.completed', invalidateWorkflow);
    subscribeWsTopic('WORKFLOW_TASK_CHANGED', invalidateWorkflow);
    return () => {
      unsubscribeWsTopic('workflow.task.completed');
      unsubscribeWsTopic('WORKFLOW_TASK_CHANGED');
    };
  }, []);

  return (
    <>
      <NavigationProgress router={router} />
      <RouterProvider router={router} />
    </>
  );
}

function App() {
  const showDesktopTitleBar = isTauriRuntime() && !isMobileTauriRuntime();
  const content = (
    <AuthProvider desktopCoordinator={showDesktopTitleBar ? <DesktopRuntimeCoordinator /> : null}>
      <AppInner />
      <Toasts position="top-center" />
      <PwaUpdatePrompt />
      <TooltipLayer />
    </AuthProvider>
  );

  return (
    <ErrorBoundary>
      <QueryClientProvider client={queryClient}>
        <ThemeProvider>
          {showDesktopTitleBar ? (
            <div className="cf-desktop-shell">
              <CustomTitleBar />
              <div className="cf-desktop-content">{content}</div>
            </div>
          ) : (
            content
          )}
        </ThemeProvider>
      </QueryClientProvider>
    </ErrorBoundary>
  );
}

export default App;
