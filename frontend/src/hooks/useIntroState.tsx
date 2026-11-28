import { createContext, useContext } from 'react';

const IntroActiveContext = createContext(false);

export const IntroActiveProvider = IntroActiveContext.Provider;

/**
 * Reports whether the opening preloader overlay is currently active.
 */
export function useIsIntroActive(): boolean {
  return useContext(IntroActiveContext);
}

