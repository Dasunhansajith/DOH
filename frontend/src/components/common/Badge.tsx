import type { ReactNode } from 'react';
import { cn } from '@/utils/cn';

type BadgeTone = 'crimson' | 'neutral' | 'outline';

const badgeTones: Record<BadgeTone, string> = {
  crimson: 'bg-crimson-soft text-crimson-deep border border-crimson/15',
  neutral: 'bg-ivory-warm text-ink-muted border border-border',
  outline: 'bg-transparent text-ink-muted border border-border',
};

interface BadgeProps {
  tone?: BadgeTone;
  className?: string;
  children: ReactNode;
}

export function Badge({ tone = 'neutral', className, children }: BadgeProps) {
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full px-3 py-1 text-xs font-semibold tracking-wide',
        badgeTones[tone],
        className,
      )}
    >
      {children}
    </span>
  );
}

