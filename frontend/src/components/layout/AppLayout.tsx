import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import clsx from 'clsx';
import {
  BarChart3,
  Megaphone,
  Bell,
  Building2,
  CalendarClock,
  ChevronDown,
  ClipboardList,
  FlaskConical,
  KanbanSquare,
  LayoutDashboard,
  LogOut,
  Menu,
  PanelLeftClose,
  PanelLeftOpen,
  Search,
  Settings,
  Users,
  X,
} from 'lucide-react';
import { useAuth } from '../../lib/auth';
import { api } from '../../lib/api';
import { useDashboard, useNotifications } from '../../lib/queries';
import { ROLES, fmtRelative, labelOf } from '../../lib/format';
import { Avatar } from '../ui/Misc';
import { ErrorBoundary } from '../ui/ErrorBoundary';

const NAV = [
  { to: '/', label: 'Dashboard', icon: LayoutDashboard, end: true },
  { to: '/candidates', label: 'Candidates', icon: Users },
  { to: '/pipeline', label: 'Pipeline', icon: KanbanSquare },
  { to: '/requirements', label: 'Requirements', icon: ClipboardList },
  { to: '/interviews', label: 'Interview Schedule', icon: CalendarClock },
  { to: '/departments', label: 'Departments', icon: Building2 },
  { to: '/source-analytics', label: 'Source Analytics', icon: Megaphone },
  { to: '/reports', label: 'Reports', icon: BarChart3 },
  { to: '/settings', label: 'Settings', icon: Settings },
];

/** Interviewers only work with their own assigned interviews. */
const INTERVIEWER_NAV = [
  { to: '/', label: 'My Interviews', icon: CalendarClock, end: true },
  { to: '/settings', label: 'Settings', icon: Settings },
];

const TITLES: Record<string, string> = {
  candidates: 'Candidates',
  pipeline: 'Recruitment Pipeline',
  requirements: 'Requirements',
  interviews: 'Interview Schedule',
  departments: 'Departments',
  'source-analytics': 'Source Analytics',
  reports: 'Reports',
  settings: 'Settings',
};

/** Text that fades and folds away when the desktop sidebar is closed, instead of vanishing at once. */
const FOLD = 'overflow-hidden whitespace-nowrap transition-[max-width,opacity] duration-300 ease-out max-w-[200px]';
const FOLDED = 'lg:max-w-0 lg:opacity-0';

export function Logo({ compact = false }: { compact?: boolean }) {
  return (
    <div className="flex items-center gap-3">
      <img src="/sidebar-logo.png" alt="" width={44} height={44} className="h-11 w-11 shrink-0 object-contain" />
      <div className={clsx('leading-tight', FOLD, compact && FOLDED)}>
        <div className="text-[15px] font-bold tracking-[0.02em]">JPM HR PORTAL</div>
        <div className="text-[11px] text-ink-3">Recruitment</div>
      </div>
    </div>
  );
}

const COLLAPSED_KEY = 'hrms.sidebarCollapsed';

/** Desktop only: whether the sidebar is folded down to icons. Remembered in this browser. */
function useCollapsed() {
  const [collapsed, setCollapsed] = useState(() => {
    try {
      return localStorage.getItem(COLLAPSED_KEY) === '1';
    } catch {
      return false;
    }
  });
  const toggle = () =>
    setCollapsed((c) => {
      try {
        localStorage.setItem(COLLAPSED_KEY, c ? '0' : '1');
      } catch {
        /* storage unavailable: still toggles for this visit */
      }
      return !c;
    });
  return [collapsed, toggle] as const;
}

function Sidebar({ open, collapsed, onClose }: { open: boolean; collapsed: boolean; onClose: () => void }) {
  const { user, logout, isInterviewer } = useAuth();
  const [menu, setMenu] = useState(false);
  const [hover, setHover] = useState<number | null>(null);
  const nav = isInterviewer ? INTERVIEWER_NAV : NAV;
  const { pathname } = useLocation();
  // Collapsing only applies on large screens; the phone drawer always shows the full menu.
  const fold = clsx(FOLD, collapsed && FOLDED);
  // The green highlight slides to the open page's item: every item is 44px high with a 4px gap.
  const active = nav.findIndex(({ to, end }) => (end ? pathname === to : pathname === to || pathname.startsWith(`${to}/`)));
  return (
    <>
      <div className={clsx('fixed inset-0 z-30 bg-black/60 transition-opacity duration-300 lg:hidden', open ? 'opacity-100' : 'pointer-events-none opacity-0')} onClick={onClose} />
      <aside
        className={clsx(
          'fixed inset-y-0 left-0 z-40 flex w-64 shrink-0 flex-col border-r border-line/60 bg-canvas px-3 py-5 transition-[transform,width] duration-300 ease-out lg:sticky lg:top-0 lg:h-screen lg:translate-x-0',
          open ? 'translate-x-0' : '-translate-x-full',
          collapsed && 'lg:w-[77px]',
        )}
      >
        <div className="flex items-center justify-between px-1">
          <Logo compact={collapsed} />
          <button className="icon-btn h-8 w-8 lg:hidden" onClick={onClose} aria-label="Close menu">
            <X size={16} />
          </button>
        </div>
        <nav className="relative mt-8 flex flex-1 flex-col gap-1" aria-label="Main" onMouseLeave={() => setHover(null)}>
          {/* a soft highlight that follows the mouse */}
          <span
            aria-hidden
            className={clsx('absolute inset-x-0 top-0 h-11 rounded-xl bg-raised transition-[transform,opacity] duration-200 ease-out', hover === null || hover === active ? 'opacity-0' : 'opacity-100')}
            style={{ transform: `translateY(${(hover ?? Math.max(active, 0)) * 48}px)` }}
          />
          {active >= 0 && (
            <span
              aria-hidden
              className="absolute inset-x-0 top-0 h-11 rounded-xl bg-gradient-to-r from-[#3aa517]/35 to-[#3aa517]/5 ring-1 ring-inset ring-[#5cc93a]/25 transition-transform duration-500 ease-spring"
              style={{ transform: `translateY(${active * 48}px)` }}
            >
              <span className="absolute left-0 top-1/2 h-6 w-[3px] -translate-y-1/2 rounded-r-full bg-[#6fdc4b] shadow-[0_0_12px_2px_rgba(111,220,75,0.55)]" />
            </span>
          )}
          {nav.map(({ to, label, icon: Icon, end }, i) => (
            <NavLink
              key={to}
              to={to}
              end={end}
              onMouseEnter={() => setHover(i)}
              onClick={() => {
                setMenu(false);
                onClose();
              }}
              title={collapsed ? label : undefined}
              aria-label={collapsed ? label : undefined}
              style={{ animationDelay: `${i * 35}ms` }}
              className={({ isActive }) =>
                clsx(
                  'group relative flex h-11 shrink-0 animate-nav-in items-center gap-3 rounded-xl px-[17px] text-[13px] font-medium uppercase tracking-[0.04em] transition-colors duration-200',
                  'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand/50',
                  isActive ? 'text-white' : 'text-ink-2 hover:text-ink',
                )
              }
            >
              {/* the key restarts the little pop each time this item becomes the open page */}
              <span key={i === active ? 'on' : 'off'} className={clsx('shrink-0', i === active && 'animate-icon-pop text-[#8be86b]')}>
                <Icon size={18} strokeWidth={1.9} className="transition-transform duration-300 ease-spring group-hover:-rotate-6 group-hover:scale-125" />
              </span>
              <span className={fold}>
                <span className="inline-block pr-1.5 transition-transform duration-300 ease-out group-hover:translate-x-1">{label}</span>
              </span>
            </NavLink>
          ))}
        </nav>
        <div className="relative">
          {menu && (
            <div className={clsx('absolute bottom-full left-0 z-10 mb-2 w-full animate-fade-up rounded-xl border border-line bg-raised p-1 shadow-card', collapsed && 'lg:w-56')}>
              <div className="px-3 py-2 text-xs text-ink-3">
                Signed in as <span className="text-ink-2">{user?.username}</span>
              </div>
              <Link to="/settings" onClick={() => setMenu(false)} className="flex items-center gap-2 rounded-lg px-3 py-2 text-sm text-ink-2 hover:bg-line hover:text-ink">
                <Settings size={15} /> Profile & settings
              </Link>
              <button onClick={logout} className="flex w-full items-center gap-2 rounded-lg px-3 py-2 text-sm text-ink-2 hover:bg-line hover:text-bad">
                <LogOut size={15} /> Log out
              </button>
            </div>
          )}
          <button
            onClick={() => setMenu((m) => !m)}
            className="flex w-full items-center gap-3 overflow-hidden rounded-xl border border-line bg-card px-[9px] py-2 text-ink transition-colors duration-200 hover:border-[#5cc93a]/40 hover:bg-raised"
            aria-expanded={menu}
            title={collapsed ? user?.fullName : undefined}
          >
            <Avatar name={user?.fullName ?? '?'} size="sm" />
            <span className={clsx('min-w-0 flex-1 text-left', fold)}>
              <span className="block truncate text-sm font-semibold">{user?.fullName}</span>
              <span className="block text-[11px] text-ink-3">{labelOf(ROLES, user?.role)}</span>
            </span>
            <ChevronDown size={16} className={clsx('shrink-0 transition duration-300', menu && 'rotate-180', collapsed && 'lg:opacity-0')} />
          </button>
        </div>
      </aside>
    </>
  );
}

function NotificationsMenu() {
  const { data } = useNotifications();
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);
  const qc = useQueryClient();
  const navigate = useNavigate();
  const markRead = useMutation({
    mutationFn: () => api.post('/notifications/read'),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['notifications'] }),
  });
  useEffect(() => {
    const onDoc = (e: MouseEvent) => ref.current && !ref.current.contains(e.target as Node) && setOpen(false);
    document.addEventListener('mousedown', onDoc);
    return () => document.removeEventListener('mousedown', onDoc);
  }, []);
  const unread = data?.unreadCount ?? 0;
  return (
    <div className="relative" ref={ref}>
      <button className="icon-btn relative" onClick={() => setOpen((o) => !o)} aria-label={`Notifications (${unread} unread)`}>
        <Bell size={18} />
        {unread > 0 && (
          <span className="absolute -right-0.5 -top-0.5 flex h-[18px] min-w-[18px] items-center justify-center rounded-full bg-bad px-1 text-[10px] font-bold text-white">
            {unread > 9 ? '9+' : unread}
          </span>
        )}
      </button>
      {open && (
        <div className="absolute right-0 z-40 mt-2 w-[min(22rem,calc(100vw-2rem))] rounded-2xl border border-line bg-raised shadow-card animate-fade-up">
          <div className="flex items-center justify-between border-b border-line px-4 py-3">
            <span className="text-sm font-semibold">Notifications</span>
            <button className="text-xs text-brand hover:underline disabled:opacity-40" disabled={unread === 0 || markRead.isPending} onClick={() => markRead.mutate()}>
              Mark all as read
            </button>
          </div>
          <ul className="max-h-96 overflow-y-auto py-1">
            {!data?.items.length && <li className="px-4 py-8 text-center text-sm text-ink-3">You're all caught up.</li>}
            {data?.items.map((n) => (
              <li key={n.id}>
                <button
                  onClick={() => {
                    setOpen(false);
                    navigate(n.link);
                  }}
                  className="flex w-full gap-3 px-4 py-2.5 text-left hover:bg-line/60"
                >
                  <span className={clsx('mt-1.5 h-2 w-2 shrink-0 rounded-full', n.unread ? (n.type === 'SYNC_FAILED' ? 'bg-bad' : 'bg-brand') : 'bg-transparent')} />
                  <span className="min-w-0">
                    <span className="block text-sm font-medium text-ink">{n.title}</span>
                    <span className="block whitespace-normal break-words text-xs leading-relaxed text-ink-2">{n.message}</span>
                    <span className="block text-[11px] text-ink-3">{fmtRelative(n.at)}</span>
                  </span>
                </button>
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}

function Header({ onMenu, collapsed, onToggleSidebar }: { onMenu: () => void; collapsed: boolean; onToggleSidebar: () => void }) {
  const { user, logout, isInterviewer } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [q, setQ] = useState('');
  useEffect(() => setQ(''), [location.pathname]);
  const section = location.pathname.split('/')[1];
  const isHome = section === '';
  const title = isHome && isInterviewer ? 'My Interviews' : isHome ? `Hello, ${user?.fullName.split(' ')[0] ?? ''}` : section === 'candidates' && location.pathname.split('/')[2] ? 'Candidate Profile' : TITLES[section] ?? 'JPM HR PORTAL';

  const submit = (e: React.FormEvent) => {
    e.preventDefault();
    navigate(`/candidates${q.trim() ? `?q=${encodeURIComponent(q.trim())}` : ''}`);
  };

  return (
    <header className="sticky top-0 z-20 flex flex-wrap items-center gap-3 bg-canvas/85 px-4 py-4 backdrop-blur sm:px-6 lg:px-8">
      <button className="icon-btn lg:hidden" onClick={onMenu} aria-label="Open menu">
        <Menu size={18} />
      </button>
      <button
        className="icon-btn hidden lg:inline-flex"
        onClick={onToggleSidebar}
        aria-label={collapsed ? 'Open sidebar' : 'Close sidebar'}
        title={collapsed ? 'Open sidebar' : 'Close sidebar'}
      >
        {collapsed ? <PanelLeftOpen size={18} /> : <PanelLeftClose size={18} />}
      </button>
      <div className="min-w-0 flex-1">
        <h1 className="truncate text-[15px] font-semibold tracking-[0.02em] sm:text-2xl sm:tracking-[0.05em]">
          {title} {isHome && <span aria-hidden>👋</span>}
        </h1>
        {isHome && !isInterviewer && <p className="hidden text-sm text-ink-3 sm:block">Here's what's happening in recruitment today.</p>}
      </div>
      {!isInterviewer && (
      <form onSubmit={submit} className="order-last w-full sm:order-none sm:w-64 lg:w-72" role="search">
        <label className="relative block">
          <span className="sr-only">Search candidates by name or ID</span>
          <Search size={16} className="pointer-events-none absolute left-3.5 top-1/2 -translate-y-1/2 text-ink-3" />
          <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Search name or candidate ID" className="input rounded-full py-2.5 pl-10" />
        </label>
      </form>
      )}
      {!isInterviewer && <NotificationsMenu />}
      <Link to="/settings" className="icon-btn hidden sm:inline-flex" aria-label="Settings">
        <Settings size={18} />
      </Link>
      <button className="icon-btn" onClick={logout} aria-label="Log out" title="Log out">
        <LogOut size={18} />
      </button>
    </header>
  );
}

function DemoBanner() {
  const { data } = useDashboard();
  if (!data?.demoMode && !data?.demoCandidates) return null;
  return (
    <div className="mx-4 mb-2 flex items-start gap-3 rounded-xl border border-warn/40 bg-warn/10 px-4 py-2.5 text-sm text-[#f3c08a] sm:mx-6 lg:mx-8">
      <FlaskConical size={18} className="mt-0.5 shrink-0" />
      <p>
        <strong>Demo mode</strong> — {data.demoCandidates} sample candidate records are shown (tagged <em>DEMO</em>). They are not real applicants.
        {!data.demoMode && ' Demo mode is off; an administrator can remove them under Settings → Demo data.'}
      </p>
    </div>
  );
}

export function AppLayout() {
  const [open, setOpen] = useState(false);
  const [collapsed, toggleCollapsed] = useCollapsed();
  const { isInterviewer } = useAuth();
  const { pathname } = useLocation();
  // each page opens at its top and starts fresh; the sidebar and header stay in place
  useLayoutEffect(() => {
    window.scrollTo(0, 0);
  }, [pathname]);
  return (
    <div className="flex min-h-full">
      <Sidebar open={open} collapsed={collapsed} onClose={() => setOpen(false)} />
      <div className="flex min-w-0 flex-1 flex-col">
        <Header onMenu={() => setOpen(true)} collapsed={collapsed} onToggleSidebar={toggleCollapsed} />
        {!isInterviewer && <DemoBanner />}
        <main key={pathname} className="flex-1 animate-page-in px-4 pb-10 pt-2 sm:px-6 lg:px-8">
          <ErrorBoundary>
            <Outlet />
          </ErrorBoundary>
        </main>
      </div>
    </div>
  );
}
