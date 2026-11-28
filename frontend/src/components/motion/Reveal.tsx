import { useRef, type ReactNode } from 'react';
import gsap from 'gsap';
import { useGsapContext } from '@/hooks/useGsapContext';
import { cn } from '@/utils/cn';

interface RevealProps {
  children: ReactNode;
  className?: string;
  delay?: number;
  y?: number;
}

/**
 * GSAP + ScrollTrigger reveal container for subtle editorial scroll choreography.
 */
export function Reveal({ children, className, delay = 0, y = 24 }: RevealProps) {
  const containerRef = useRef<HTMLDivElement>(null);

  useGsapContext(
    containerRef,
    () => {
      if (!containerRef.current) return;
      gsap.from(containerRef.current, {
        y,
        opacity: 0,
        duration: 0.75,
        delay,
        ease: 'power3.out',
        clearProps: 'transform,opacity',
        scrollTrigger: {
          trigger: containerRef.current,
          start: 'top 88%',
          once: true,
        },
      });
    },
    [delay, y],
  );

  return (
    <div ref={containerRef} className={cn(className)}>
      {children}
    </div>
  );
}

