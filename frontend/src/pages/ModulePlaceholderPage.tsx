import { Link } from 'react-router-dom';
import { ArrowLeft, Compass } from 'lucide-react';
import { Badge } from '@/components/common/Badge';
import { buttonBaseClass, buttonSizes, buttonVariants } from '@/components/common/Button';
import { Card } from '@/components/common/Card';
import { Container } from '@/components/common/Container';
import { PlaceholderNotice } from '@/components/common/PlaceholderNotice';
import { cn } from '@/utils/cn';

interface ModulePlaceholderPageProps {
  eyebrow: string;
  title: string;
  description: string;
  readinessNote: string;
}

/**
 * Clean placeholder shell for upcoming feature routes initialized in Step 01.
 */
export function ModulePlaceholderPage({
  eyebrow,
  title,
  description,
  readinessNote,
}: ModulePlaceholderPageProps) {
  return (
    <section className="py-16 sm:py-24">
      <Container className="max-w-3xl">
        <Card className="p-8 sm:p-10">
          <Badge tone="crimson">
            <Compass className="h-3.5 w-3.5" aria-hidden="true" />
            {eyebrow}
          </Badge>

          <h1 className="mt-5 font-display text-3xl font-bold tracking-tight text-ink sm:text-4xl">
            {title}
          </h1>
          <p className="mt-3 text-base leading-relaxed text-ink-muted">{description}</p>

          <PlaceholderNotice
            className="mt-6"
            label="Step 01 Route Shell"
            message={readinessNote}
          />

          <div className="mt-8">
            <Link
              to="/"
              className={cn(buttonBaseClass, buttonVariants.secondary, buttonSizes.md)}
            >
              <ArrowLeft className="h-4 w-4" aria-hidden="true" />
              Back to Foundation Overview
            </Link>
          </div>
        </Card>
      </Container>
    </section>
  );
}

