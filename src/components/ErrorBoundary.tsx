import React from 'react';

interface ErrorBoundaryState {
  hasError: boolean;
  message: string;
}

export class ErrorBoundary extends React.Component<
  { children: React.ReactNode },
  ErrorBoundaryState
> {
  constructor(props: { children: React.ReactNode }) {
    super(props);
    this.state = { hasError: false, message: '' };
  }

  static getDerivedStateFromError(error: unknown): ErrorBoundaryState {
    let message = 'Something unexpected happened. Please refresh or try again.';
    if (error instanceof Error) {
      try {
        const parsed = JSON.parse(error.message) as { error?: string; operationType?: string };
        if (parsed?.error) {
          message = parsed.error.includes('permission') || parsed.error.includes('PERMISSION_DENIED')
            ? 'You do not have permission to perform this action. Please sign in with a verified Google account and try again.'
            : parsed.error;
        }
      } catch {
        message = error.message || message;
      }
    }
    return { hasError: true, message };
  }

  render() {
    if (this.state.hasError) {
      return (
        <div className="min-h-screen bg-warm-paper text-deep-navy flex items-center justify-center p-6">
          <div className="max-w-md w-full bg-soft-surface border border-border-line rounded-xl p-6 space-y-4">
            <h1 className="font-editorial text-xl font-semibold text-deep-navy">
              Unable to display this view
            </h1>
            <p className="text-sm text-muted-ink leading-relaxed">{this.state.message}</p>
            <button
              type="button"
              onClick={() => this.setState({ hasError: false, message: '' })}
              className="px-4 py-2 rounded-lg bg-brand-purple text-white text-sm font-medium hover:opacity-95 cursor-pointer"
            >
              Try again
            </button>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}
