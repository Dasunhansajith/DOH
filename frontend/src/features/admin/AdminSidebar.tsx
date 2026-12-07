import { useEffect } from 'react';
import { Link, useLocation } from 'react-router-dom';
import {
  CalendarClock,
  ExternalLink,
  History,
  LayoutDashboard,
  QrCode,
  Settings,
  Users,
  X,
} from 'lucide-react';
import { isLeadAdminRole } from '@/features/admin/adminApi';
import { useAdminAuth } from '@/features/admin/AdminAuthContext';
import { cn } from '@/utils/cn';

interface AdminSidebarProps {
  mobileOpen: boolean;
  onCloseMobile: () => void;
}

interface NavItem {
  label: string;
  to?: string;
  icon: typeof LayoutDashboard;
  comingSoon?: boolean;
  leadAdminOnly?: boolean;
}

const NAV_ITEMS: NavItem[] = [
  { label: 'Overview', to: '/admin/dashboard', icon: LayoutDashboard, leadAdminOnly: true },
  { label: 'Donor Management', to: '/admin/donors', icon: Users, leadAdminOnly: true },
  { label: 'Time Slots', to: '/admin/slots', icon: CalendarClock, leadAdminOnly: true },
  { label: 'QR Scanner', to: '/admin/scanner', icon: QrCode },
  { label: 'Check-in History', to: '/admin/check-ins', icon: History },
  { label: 'Settings', to: '/admin/settings', icon: Settings, leadAdminOnly: true },
];

export function AdminSidebar({ mobileOpen, onCloseMobile }: AdminSidebarProps) {
  const { pathname } = useLocation();
  const { admin } = useAdminAuth();
  const leadAdmin = isLeadAdminRole(admin);
  const visibleItems = NAV_ITEMS.filter((item) => !item.leadAdminOnly || leadAdmin);
  useEffect(() => {
    if (!mobileOpen) return;
    const prevOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        onCloseMobile();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      document.body.style.overflow = prevOverflow;
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [mobileOpen, onCloseMobile]);

  const navContent = (
    <div className="flex h-full flex-col justify-between overflow-y-auto bg-[#171717] px-4 py-6 pt-[max(1.5rem,env(safe-area-inset-top))] pb-[max(1.5rem,env(safe-area-inset-bottom))] text-white">
      <div>
        <div className="flex items-center justify-between gap-3 px-2 pb-6">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-white p-1.5">
              <img
                src="/assets/logos/drops-of-hope.png"
                alt="Drops of Hope"
                className="h-full w-full object-contain"
              />
            </div>
            <div>
              <p className="font-display text-sm font-extrabold tracking-tight text-white">
                Drops of Hope
              </p>
              <p className="text-[10px] font-bold tracking-[0.18em] text-[#FCA5A5] uppercase">
                2027 Admin
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onCloseMobile}
            aria-label="Close navigation menu"
            className="inline-flex h-10 w-10 items-center justify-center rounded-xl text-neutral-400 transition hover:bg-white/10 hover:text-white lg:hidden"
          >
            <X className="h-5 w-5" aria-hidden="true" />
          </button>
        </div>

        <nav aria-label="Admin navigation" className="mt-2 space-y-1.5">
          {visibleItems.map((item) => {
            const Icon = item.icon;
            if (item.to) {
              const isActive = pathname === item.to;
              return (
                <Link
                  key={item.label}
                  to={item.to}
                  onClick={onCloseMobile}
                  aria-current={isActive ? 'page' : undefined}
                  className={cn(
                    'flex min-h-11 items-center justify-between gap-3 rounded-xl px-3.5 py-2.5 text-sm font-semibold transition',
                    isActive
                      ? 'bg-[#C8102E] font-bold text-white shadow-sm'
                      : 'text-neutral-300 hover:bg-white/10 hover:text-white',
                  )}
                >
                  <span className="flex items-center gap-3">
                    <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                    <span>{item.label}</span>
                  </span>
                </Link>
              );
            }

            return (
              <button
                key={item.label}
                type="button"
                disabled
                aria-disabled="true"
                className="flex min-h-11 w-full cursor-not-allowed items-center justify-between gap-2 rounded-xl px-3.5 py-2.5 text-left text-sm font-medium text-neutral-400 opacity-75"
              >
                <span className="flex items-center gap-3">
                  <Icon className="h-4 w-4 shrink-0 text-neutral-500" aria-hidden="true" />
                  <span>{item.label}</span>
                </span>
                <span className="rounded-full border border-white/10 bg-white/5 px-2 py-0.5 text-[10px] font-semibold tracking-wide text-neutral-300 uppercase">
                  Soon
                </span>
              </button>
            );
          })}
        </nav>
      </div>

      <div className="space-y-3 border-t border-white/10 pt-4">
        <div className="rounded-2xl border border-white/10 bg-white/5 p-3.5 text-xs text-neutral-300">
          <p className="font-semibold text-white">FCSC &mdash; SLIIT Operations</p>
          <p className="mt-1 leading-relaxed text-neutral-400">
            {leadAdmin
              ? 'Campaign schedule, donor oversight, QR check-ins, and system controls.'
              : 'Scanner station access: QR Ticket Scanner and Check-in History.'}
          </p>
        </div>

        <Link
          to="/"
          className="flex min-h-11 items-center justify-between rounded-xl border border-white/10 px-3.5 py-2.5 text-xs font-semibold text-neutral-200 transition hover:border-white/25 hover:bg-white/5"
        >
          <span>View Public Website</span>
          <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
        </Link>
      </div>
    </div>
  );

  return (
    <>
      {/* Desktop Sidebar */}
      <aside className="hidden w-68 shrink-0 lg:block">{navContent}</aside>

      {/* Mobile Drawer */}
      <div
        className={cn(
          'fixed inset-0 z-50 lg:hidden',
          mobileOpen ? 'pointer-events-auto' : 'pointer-events-none',
        )}
        aria-hidden={!mobileOpen}
      >
        <div
          onClick={onCloseMobile}
          className={cn(
            'absolute inset-0 bg-black/55 backdrop-blur-xs transition-opacity duration-200',
            mobileOpen ? 'opacity-100' : 'opacity-0',
          )}
        />
        <aside
          role="dialog"
          aria-modal="true"
          aria-label="Admin navigation drawer"
          className={cn(
            'relative h-full w-72 max-w-[85vw] shadow-2xl transition-transform duration-200',
            mobileOpen ? 'translate-x-0' : '-translate-x-full',
          )}
        >
          {navContent}
        </aside>
      </div>
    </>
  );
}
