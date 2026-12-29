import { Component, type ErrorInfo, type ReactNode } from 'react';
import { useLocation } from 'react-router-dom';

interface Props {
  children: ReactNode;
}

class Boundary extends Component<Props & { pathname: string }, { error: Error | null }> {
  state = { error: null as Error | null };

  static getDerivedStateFromError(error: Error) {
    return { error };
  }

  componentDidUpdate(prev: { pathname: string }) {
    if (this.state.error && prev.pathname !== this.props.pathname) this.setState({ error: null });
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error('Page crashed', error, info.componentStack);
  }

  render() {
    const { error } = this.state;
    if (!error) return this.props.children;
    return (
      <div className="mx-auto mt-24 max-w-md rounded-2xl border border-line bg-card p-6 text-center">
        <h1 className="text-lg font-semibold text-ink">Something went wrong on this page</h1>
        <p className="mt-2 break-words text-sm text-ink-2">{error.message || 'Unknown error'}</p>
        <p className="mt-1 text-xs text-ink-3">Reload the page. If it keeps happening, send this message to the developer.</p>
        <div className="mt-4 flex justify-center gap-2">
          <button className="btn-primary" onClick={() => window.location.reload()}>Reload</button>
          <a className="btn-secondary" href="/">Home</a>
        </div>
      </div>
    );
  }
}

/**
 * Keeps a crash on one page from blanking the whole app; moving to another page tries again. It must not be keyed by
 * the path: that rebuilt everything inside it (sidebar, sign-in check) on every page change.
 */
export function ErrorBoundary({ children }: Props) {
  const { pathname } = useLocation();
  return <Boundary pathname={pathname}>{children}</Boundary>;
}
