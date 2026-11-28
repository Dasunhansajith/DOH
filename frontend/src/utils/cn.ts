/**
 * Joins truthy class name strings cleanly without external runtime overhead.
 */
export function cn(...classes: Array<string | false | null | undefined>): string {
  return classes.filter(Boolean).join(' ');
}

