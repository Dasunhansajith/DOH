import { Info } from 'lucide-react';
import { cn } from '@/utils/cn';

interface PlaceholderNoticeProps {
  label: string;
  message: string;
  className?: string;
}

/**
 * Surfaces editable placeholder disclaimers so unconfirmed campaign details
 * are clearly distinguished from finalized data.
 */
export function PlaceholderNotice({ label, message, className }: PlaceholderNoticeProps) {
  return (
    <div
      role="note"
      className={cn(
        'flex items-start gap-3 rounded-2xl border border-crimson/20 bg-crimson-tint/70 px-4 py-3 text-xs sm:text-sm text-ink-muted',
        className,
      )}
    >
      <Info className="mt-0.5 h-4 w-4 shrink-0 text-crimson" aria-hidden="true" />
      <div>
        <span className="font-semibold text-ink">{label}: </span>
        <span>{message}</span>
      </div>
    </div>
  );
}

