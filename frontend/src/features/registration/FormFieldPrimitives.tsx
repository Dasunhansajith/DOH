import type { ReactNode, SelectHTMLAttributes } from 'react';
import { ChevronDown } from 'lucide-react';
import { cn } from '@/utils/cn';

export function getFieldControlClasses(hasError: boolean, hasLeadingIcon = false): string {
  return cn(
    'min-h-12 w-full rounded-xl border py-3 pr-4 text-base font-medium text-[#171717] placeholder:font-normal placeholder:text-[#9CA3AF] outline-none transition-all duration-200 sm:min-h-11 sm:text-sm',
    hasLeadingIcon ? 'pl-10' : 'pl-4',
    hasError
      ? 'border-[#C8102E] bg-[#C8102E]/[0.03] focus:bg-white focus:border-[#C8102E] focus:ring-4 focus:ring-[#C8102E]/10'
      : 'border-[#171717]/10 bg-[#FAF9F7]/85 hover:border-[#171717]/25 focus:border-[#C8102E] focus:bg-white focus:ring-4 focus:ring-[#C8102E]/10 focus:shadow-[0_6px_20px_-10px_rgba(200,16,46,0.25)]',
  );
}

interface FormFieldShellProps {
  id: string;
  label: string;
  required?: boolean;
  optionalTag?: string;
  hint?: string;
  error?: string;
  children: ReactNode;
}

/**
 * Consistent accessible field wrapper with label, optional hint, and validation error slot.
 */
export function FormFieldShell({
  id,
  label,
  required,
  optionalTag,
  hint,
  error,
  children,
}: FormFieldShellProps) {
  return (
    <div className="space-y-1.5">
      <div className="flex items-center justify-between gap-2">
        <label htmlFor={id} className="block text-xs font-semibold tracking-[0.04em] text-[#171717]">
          {label}
          {required ? (
            <span aria-hidden="true" className="ml-1 text-[#C8102E]">
              *
            </span>
          ) : null}
        </label>
        {optionalTag ? (
          <span className="rounded-full bg-[#FAF9F7] px-2 py-0.5 text-[10px] font-semibold tracking-wide text-[#666666] uppercase">
            {optionalTag}
          </span>
        ) : null}
      </div>

      {children}

      {error ? (
        <p id={`${id}-error`} role="alert" className="text-xs font-medium text-[#C8102E]">
          {error}
        </p>
      ) : hint ? (
        <p id={`${id}-hint`} className="text-[11px] leading-relaxed text-[#666666]">
          {hint}
        </p>
      ) : null}
    </div>
  );
}

interface LeadingIconBoxProps {
  icon: ReactNode;
  children: ReactNode;
}

/**
 * Wraps an input or select control with a subtle left-aligned leading icon.
 */
export function LeadingIconBox({ icon, children }: LeadingIconBoxProps) {
  return (
    <div className="group/field relative">
      <span
        aria-hidden="true"
        className="pointer-events-none absolute top-1/2 left-3.5 z-10 -translate-y-1/2 text-[#666666] transition-colors duration-200 group-focus-within/field:text-[#C8102E]"
      >
        {icon}
      </span>
      {children}
    </div>
  );
}

interface RegistrationSelectProps extends SelectHTMLAttributes<HTMLSelectElement> {
  id: string;
  placeholder: string;
  options: readonly string[];
  hasError?: boolean;
  leadingIcon?: ReactNode;
}

/**
 * Custom-styled accessible native `<select>` control for consistent cross-device usability.
 */
export function RegistrationSelect({
  id,
  placeholder,
  options,
  hasError = false,
  leadingIcon,
  className,
  value,
  ...props
}: RegistrationSelectProps) {
  const selectNode = (
    <div className="relative">
      <select
        id={id}
        value={value}
        className={cn(
          getFieldControlClasses(hasError, Boolean(leadingIcon)),
          'cursor-pointer appearance-none pr-10',
          !value && 'font-normal text-[#9CA3AF]',
          className,
        )}
        {...props}
      >
        <option value="">{placeholder}</option>
        {options.map((opt) => (
          <option key={opt} value={opt} className="font-medium text-[#171717]">
            {opt}
          </option>
        ))}
      </select>
      <ChevronDown
        aria-hidden="true"
        className="pointer-events-none absolute top-1/2 right-3.5 h-4 w-4 -translate-y-1/2 text-[#666666]"
      />
    </div>
  );

  return leadingIcon ? <LeadingIconBox icon={leadingIcon}>{selectNode}</LeadingIconBox> : selectNode;
}
