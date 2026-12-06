import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import {
  fetchPublicEventInfo,
  type PublicEventInfo,
} from '@/features/public/publicEventApi';

interface PublicEventContextValue {
  event: PublicEventInfo | null;
  loading: boolean;
  error: string | null;
  refreshEvent: () => Promise<void>;
}

const PublicEventContext = createContext<PublicEventContextValue | null>(null);

export function PublicEventProvider({ children }: { children: ReactNode }) {
  const [event, setEvent] = useState<PublicEventInfo | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadEvent = useCallback(async (signal?: AbortSignal) => {
    try {
      const data = await fetchPublicEventInfo(signal);
      setEvent(data);
      setError(null);
    } catch (err) {
      if (err instanceof DOMException && err.name === 'AbortError') return;
      setError(err instanceof Error ? err.message : 'Unable to load campaign schedule.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    void loadEvent(controller.signal);

    const handleVisibilityOrFocus = () => {
      if (document.visibilityState === 'visible') {
        void loadEvent();
      }
    };

    window.addEventListener('focus', handleVisibilityOrFocus);
    document.addEventListener('visibilitychange', handleVisibilityOrFocus);
    return () => {
      controller.abort();
      window.removeEventListener('focus', handleVisibilityOrFocus);
      document.removeEventListener('visibilitychange', handleVisibilityOrFocus);
    };
  }, [loadEvent]);

  const refreshEvent = useCallback(async () => {
    await loadEvent();
  }, [loadEvent]);

  const value = useMemo<PublicEventContextValue>(
    () => ({
      event,
      loading,
      error,
      refreshEvent,
    }),
    [event, loading, error, refreshEvent],
  );

  return <PublicEventContext.Provider value={value}>{children}</PublicEventContext.Provider>;
}

export function usePublicEvent(): PublicEventContextValue {
  const ctx = useContext(PublicEventContext);
  if (!ctx) {
    throw new Error('usePublicEvent must be used inside PublicEventProvider.');
  }
  return ctx;
}
