import { Navigate, useLocation } from 'react-router-dom';
import { Loader2, ShieldCheck } from 'lucide-react';
import type { ReactNode } from 'react';
import { isLeadAdminRole } from '@/features/admin/adminApi';
import { useAdminAuth } from '@/features/admin/AdminAuthContext';

interface ProtectedAdminRouteProps {
  children: ReactNode;
  requiredAccess?: 'ANY' | 'LEAD_ADMIN';
}

export function ProtectedAdminRoute({
  children,
  requiredAccess = 'ANY',
}: ProtectedAdminRouteProps) {
  const { admin, status } = useAdminAuth();
  const location = useLocation();

  if (status === 'checking') {
    return (
      <div className="flex min-h-screen items-center justify-center bg-[#FAF9F7] px-4">
        <div
          role="status"
          aria-live="polite"
          className="flex flex-col items-center gap-3 rounded-3xl border border-[#171717]/10 bg-white px-8 py-7 text-center shadow-[0_18px_50px_-28px_rgba(23,23,23,0.18)]"
        >
          <span className="inline-flex h-12 w-12 items-center justify-center rounded-2xl bg-[#C8102E]/10 text-[#C8102E]">
            <ShieldCheck className="h-6 w-6" aria-hidden="true" />
          </span>
          <div className="flex items-center gap-2 text-sm font-semibold text-[#171717]">
            <Loader2 className="h-4 w-4 animate-spin text-[#C8102E]" aria-hidden="true" />
            <span>Verifying organizer session...</span>
          </div>
        </div>
      </div>
    );
  }

  if (status === 'unauthenticated') {
    return <Navigate to="/admin/login" replace state={{ from: location.pathname }} />;
  }

  if (requiredAccess === 'LEAD_ADMIN' && !isLeadAdminRole(admin)) {
    return <Navigate to="/admin/scanner" replace />;
  }

  return <>{children}</>;
}
