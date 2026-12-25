import React, { Component, ErrorInfo, ReactNode } from 'react';
import { IconHome, IconRefresh } from '@tabler/icons-react';
import { errorReporter } from '@/services/errorReporter';
import { Button } from '@/components/ui/button';
import { Result500 } from './result';

interface ErrorBoundaryProps {
  children: ReactNode;
  fallback?: ReactNode;
  onError?: (error: Error, errorInfo: ErrorInfo) => void;
  showRetry?: boolean;
  showHome?: boolean;
  title?: string;
}

interface ErrorBoundaryState {
  hasError: boolean;
  error: Error | null;
  errorInfo: ErrorInfo | null;
}

export class ErrorBoundary extends Component<ErrorBoundaryProps, ErrorBoundaryState> {
  constructor(props: ErrorBoundaryProps) {
    super(props);
    this.state = { hasError: false, error: null, errorInfo: null };
  }

  static getDerivedStateFromError(error: Error): Partial<ErrorBoundaryState> {
    return { hasError: true, error };
  }

  componentDidCatch(error: Error, errorInfo: ErrorInfo) {
    this.setState({ errorInfo });
    this.props.onError?.(error, errorInfo);
    errorReporter.captureError(error, {
      componentStack: errorInfo.componentStack || undefined,
      context: `ErrorBoundary: ${this.props.title || '未知组件'}`,
    });
  }

  handleRetry = () => {
    window.location.reload();
  };

  handleGoHome = () => {
    window.location.href = '/';
  };

  render() {
    if (this.state.hasError) {
      if (this.props.fallback) {
        return this.props.fallback;
      }

      const { showRetry = true, showHome = true, title } = this.props;

      return (
        <Result500
          title={title}
          error={this.state.error}
          showStack={import.meta.env.DEV}
          extra={
            <>
              {showRetry && (
                <Button onClick={this.handleRetry}>
                  <IconRefresh size={14} />
                  重试
                </Button>
              )}
              {showHome && (
                <Button variant="outline" onClick={this.handleGoHome}>
                  <IconHome size={14} />
                  返回首页
                </Button>
              )}
            </>
          }
        />
      );
    }

    return this.props.children;
  }
}

export const PageErrorBoundary: React.FC<{ children: ReactNode }> = ({ children }) => (
  <ErrorBoundary title="页面加载失败" showRetry={true} showHome={true}>
    {children}
  </ErrorBoundary>
);

export const ComponentErrorBoundary: React.FC<{ children: ReactNode; name?: string }> = ({ children, name }) => (
  <ErrorBoundary
    title={name ? `${name}加载失败` : '组件加载失败'}
    showRetry={true}
    showHome={false}
  >
    {children}
  </ErrorBoundary>
);
