import { cn } from '@/utils/cn';

interface BrandMarkProps {
  className?: string;
}

/**
 * Minimalist geometric blood-drop mark for Drops of Hope.
 */
export function BrandMark({ className }: BrandMarkProps) {
  return (
    <svg
      viewBox="0 0 36 44"
      fill="none"
      aria-hidden="true"
      className={cn('h-8 w-auto', className)}
    >
      <path
        d="M18 2.5C18 2.5 4 17.8 4 27.5C4 35.232 10.268 41.5 18 41.5C25.732 41.5 32 35.232 32 27.5C32 17.8 18 2.5 18 2.5Z"
        fill="#C8102E"
      />
      <path
        d="M13.5 28.5C13.5 31.8 15.6 34.4 18.6 35.1"
        stroke="#FAFAF8"
        strokeWidth="2"
        strokeLinecap="round"
        opacity="0.85"
      />
    </svg>
  );
}

