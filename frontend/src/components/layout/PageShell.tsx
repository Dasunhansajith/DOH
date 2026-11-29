import { useEffect, type ReactNode } from 'react';
import { useLocation } from 'react-router-dom';
import { Navbar } from '@/components/layout/Navbar';
import { Footer } from '@/components/layout/Footer';

interface PageShellProps {
  children: ReactNode;
}

export function PageShell({ children }: PageShellProps) {
  const { pathname, hash } = useLocation();
  const isStandaloneTicketPass =
    pathname === '/ticket/verify' || pathname === '/ticket/redeem';
  const isAdminWorkspace = pathname.startsWith('/admin');

  // Ensure route transitions without a section hash land at top of the page
  useEffect(() => {
    if (!hash) {
      window.scrollTo({ top: 0, behavior: 'auto' });
    }
  }, [pathname, hash]);

  if (isStandaloneTicketPass) {
    return (
      <div className="min-h-screen bg-[#061A14] text-[#FAF9F7]">
        <main id="main-content" tabIndex={-1} className="focus:outline-none">
          {children}
        </main>
      </div>
    );
  }

  if (isAdminWorkspace) {
    return (
      <div className="min-h-screen bg-[#FAF9F7] text-[#171717]">
        <main id="main-content" tabIndex={-1} className="focus:outline-none">
          {children}
        </main>
      </div>
    );
  }

  return (
    <div className="flex min-h-screen flex-col bg-ivory text-ink">
      <Navbar />
      <main id="main-content" tabIndex={-1} className="flex-1 focus:outline-none">
        {children}
      </main>
      <Footer />
    </div>
  );
}

