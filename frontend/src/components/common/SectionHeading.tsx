import { cn } from '@/utils/cn';

interface SectionHeadingProps {
  eyebrow: string;
  title: string;
  description?: string;
  align?: 'left' | 'center';
  className?: string;
}

export function SectionHeading({
  eyebrow,
  title,
  description,
  align = 'left',
  className,
}: SectionHeadingProps) {
  return (
    <div
      className={cn(
        'max-w-2xl',
        align === 'center' && 'mx-auto text-center',
        className,
      )}
    >
      <p className="text-xs font-bold uppercase tracking-[0.2em] text-crimson">{eyebrow}</p>
      <h2 className="mt-2.5 font-display text-2xl font-semibold tracking-tight text-ink sm:text-3xl lg:text-4xl">
        {title}
      </h2>
      {description ? (
        <p className="mt-3 text-sm leading-relaxed text-ink-muted sm:text-base">{description}</p>
      ) : null}
    </div>
  );
}

