import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react';
import { MotionConfig } from 'framer-motion';
import {
  Preloader,
  hasCompletedIntro,
  markIntroCompleted,
  prefersReducedMotion,
} from '@/components/preloader/Preloader';
import { IntroActiveProvider } from '@/hooks/useIntroState';
import { AppRouter } from '@/routes/AppRouter';

export function App() {
  const [showPreloader, setShowPreloader] = useState(
    () => !hasCompletedIntro() && !prefersReducedMotion(),
  );
  const appShellRef = useRef<HTMLDivElement>(null);
  const hadPreloaderRef = useRef(showPreloader);

  useEffect(() => {
    if (!showPreloader && prefersReducedMotion() && !hasCompletedIntro()) {
      markIntroCompleted();
    }
  }, [showPreloader]);

  useLayoutEffect(() => {
    const shell = appShellRef.current;
    if (!shell) return;
    shell.inert = showPreloader;
  }, [showPreloader]);

  const handlePreloaderComplete = useCallback(() => {
    setShowPreloader(false);
  }, []);

  useEffect(() => {
    if (hadPreloaderRef.current && !showPreloader) {
      hadPreloaderRef.current = false;
      requestAnimationFrame(() => {
        document.getElementById('main-content')?.focus({ preventScroll: true });
      });
    }
  }, [showPreloader]);

  return (
    <MotionConfig reducedMotion="user">
      <IntroActiveProvider value={showPreloader}>
        {showPreloader ? <Preloader onComplete={handlePreloaderComplete} /> : null}
        <div ref={appShellRef} aria-hidden={showPreloader || undefined}>
          <AppRouter />
        </div>
      </IntroActiveProvider>
    </MotionConfig>
  );
}

export default App;

