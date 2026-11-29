import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import { useLocation } from 'react-router-dom';
import {
  fetchCurrentAdminSession,
  loginAdmin,
  logoutAdmin,
  type AdminProfile,
} from '@/features/admin/adminApi';

type AuthStatus = 'checking' | 'authenticated' | 'unauthenticated';

interface AdminAuthContextValue {
  admin: AdminProfile | null;
  status: AuthStatus;
  signIn: (email: string, password: string) => Promise<AdminProfile>;
  signOut: () => Promise<void>;
  refreshSession: () => Promise<void>;
  markUnauthenticated: () => void;
}

const AdminAuthContext = createContext<AdminAuthContextValue | null>(null);

export function AdminAuthProvider({ children }: { children: ReactNode }) {
  const { pathname } = useLocation();
  const isAdminRoute = pathname.startsWith('/admin');
  const [admin, setAdmin] = useState<AdminProfile | null>(null);
  const [status, setStatus] = useState<AuthStatus>(() =>
    isAdminRoute ? 'checking' : 'unauthenticated',
  );

  const refreshSession = useCallback(async () => {
    setStatus('checking');
    try {
      const profile = await fetchCurrentAdminSession();
      if (profile) {
        setAdmin(profile);
        setStatus('authenticated');
      } else {
        setAdmin(null);
        setStatus('unauthenticated');
      }
    } catch {
      setAdmin(null);
      setStatus('unauthenticated');
    }
  }, []);

  useEffect(() => {
    if (!isAdminRoute) {
      return;
    }
    if (admin) {
      setStatus('authenticated');
      return;
    }

    let active = true;
    const controller = new AbortController();
    setStatus('checking');

    fetchCurrentAdminSession(controller.signal)
      .then((profile) => {
        if (!active) return;
        if (profile) {
          setAdmin(profile);
          setStatus('authenticated');
        } else {
          setAdmin(null);
          setStatus('unauthenticated');
        }
      })
      .catch((error: unknown) => {
        if (!active) return;
        if (error instanceof DOMException && error.name === 'AbortError') return;
        setAdmin(null);
        setStatus('unauthenticated');
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, [isAdminRoute, admin]);

  const signIn = useCallback(async (email: string, password: string) => {
    const profile = await loginAdmin(email, password);
    setAdmin(profile);
    setStatus('authenticated');
    return profile;
  }, []);

  const signOut = useCallback(async () => {
    await logoutAdmin();
    setAdmin(null);
    setStatus('unauthenticated');
  }, []);

  const markUnauthenticated = useCallback(() => {
    setAdmin(null);
    setStatus('unauthenticated');
  }, []);

  const value = useMemo<AdminAuthContextValue>(
    () => ({
      admin,
      status,
      signIn,
      signOut,
      refreshSession,
      markUnauthenticated,
    }),
    [admin, status, signIn, signOut, refreshSession, markUnauthenticated],
  );

  return <AdminAuthContext.Provider value={value}>{children}</AdminAuthContext.Provider>;
}

export function useAdminAuth(): AdminAuthContextValue {
  const ctx = useContext(AdminAuthContext);
  if (!ctx) {
    throw new Error('useAdminAuth must be used inside AdminAuthProvider.');
  }
  return ctx;
}
