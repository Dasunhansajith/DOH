import { Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import { buttonBaseClass, buttonSizes, buttonVariants } from '@/components/common/Button';
import { Container } from '@/components/common/Container';
import { cn } from '@/utils/cn';

export function NotFoundPage() {
  return (
    <section className="py-24">
      <Container className="max-w-xl text-center">
        <p className="text-xs font-bold uppercase tracking-[0.2em] text-crimson">404</p>
        <h1 className="mt-3 font-display text-3xl font-bold text-ink sm:text-4xl">
          Page Not Found
        </h1>
        <p className="mt-3 text-sm text-ink-muted sm:text-base">
          This route is not part of the Drops of Hope Step 01 frontend foundation.
        </p>
        <div className="mt-8">
          <Link to="/" className={cn(buttonBaseClass, buttonVariants.primary, buttonSizes.md)}>
            <ArrowLeft className="h-4 w-4" aria-hidden="true" />
            Return Home
          </Link>
        </div>
      </Container>
    </section>
  );
}

