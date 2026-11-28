import { useRef } from 'react';
import gsap from 'gsap';
import { ScrollTrigger } from 'gsap/ScrollTrigger';
import { Container } from '@/components/common/Container';
import {
  ABOUT_CONTENT,
  IMPACT_SECTION_EYEBROW,
  IMPACT_STATS,
  formatImpactNumber,
} from '@/data/aboutConfig';
import { useGsapContext } from '@/hooks/useGsapContext';
import { useIsIntroActive } from '@/hooks/useIntroState';

gsap.registerPlugin(ScrollTrigger);

/**
 * Step 04 Editorial About Section & Scroll-Triggered Impact Statistics.
 */
export function AboutSection() {
  const sectionRef = useRef<HTMLElement>(null);
  const aboutGridRef = useRef<HTMLDivElement>(null);
  const statsStripRef = useRef<HTMLDivElement>(null);
  const numberRefs = useRef<Array<HTMLSpanElement | null>>([]);
  const isIntroActive = useIsIntroActive();

  useGsapContext(
    sectionRef,
    () => {
      if (isIntroActive) return;

      // Initialize counters at zero before the statistics strip enters the viewport
      IMPACT_STATS.forEach((stat, idx) => {
        const el = numberRefs.current[idx];
        if (el) {
          el.textContent = formatImpactNumber(0, stat.padDigits);
        }
      });

      // Editorial About reveal timeline
      if (aboutGridRef.current) {
        const aboutTl = gsap.timeline({
          scrollTrigger: {
            trigger: aboutGridRef.current,
            start: 'top 82%',
            once: true,
          },
        });

        aboutTl
          .from('.about-eyebrow', {
            y: 14,
            opacity: 0,
            duration: 0.6,
            ease: 'power2.out',
            clearProps: 'transform,opacity',
          })
          .from(
            '.about-heading',
            {
              y: 22,
              opacity: 0,
              duration: 0.75,
              ease: 'power3.out',
              clearProps: 'transform,opacity',
            },
            '-=0.4',
          )
          .from(
            '.about-accent-line',
            {
              scaleX: 0,
              transformOrigin: 'left center',
              duration: 0.65,
              ease: 'power3.out',
              clearProps: 'transform',
            },
            '-=0.45',
          )
          .from(
            '.about-paragraph',
            {
              y: 18,
              opacity: 0,
              duration: 0.7,
              stagger: 0.12,
              ease: 'power2.out',
              clearProps: 'transform,opacity',
            },
            '-=0.5',
          );
      }

      // Impact statistics entrance + count-up timeline (triggers once on scroll)
      if (statsStripRef.current) {
        const statsTl = gsap.timeline({
          scrollTrigger: {
            trigger: statsStripRef.current,
            start: 'top 86%',
            once: true,
          },
        });

        statsTl
          .from('.stats-eyebrow', {
            y: 12,
            opacity: 0,
            duration: 0.55,
            ease: 'power2.out',
            clearProps: 'transform,opacity',
          })
          .from(
            '.stat-item',
            {
              y: 20,
              opacity: 0,
              duration: 0.7,
              stagger: 0.1,
              ease: 'power3.out',
              clearProps: 'transform,opacity',
            },
            '-=0.35',
          );

        IMPACT_STATS.forEach((stat, idx) => {
          const el = numberRefs.current[idx];
          if (!el) return;

          const counterProxy = { value: 0 };
          statsTl.to(
            counterProxy,
            {
              value: stat.targetValue,
              duration: 2.0,
              ease: 'power2.out',
              onUpdate: () => {
                el.textContent = formatImpactNumber(counterProxy.value, stat.padDigits);
              },
              onComplete: () => {
                el.textContent = formatImpactNumber(stat.targetValue, stat.padDigits);
              },
            },
            idx * 0.15,
          );
        });
      }

      ScrollTrigger.refresh();
    },
    [isIntroActive],
  );

  return (
    <section
      ref={sectionRef}
      id="about"
      aria-labelledby="about-heading"
      className="scroll-mt-14 bg-ivory py-10 sm:scroll-mt-16 sm:py-12 lg:flex lg:min-h-[calc(100svh-4rem)] lg:items-center lg:py-8"
    >
      <Container>
        {/* Two-Column Editorial About Layout */}
        <div ref={aboutGridRef} className="grid items-start gap-7 lg:grid-cols-12 lg:gap-12">
          {/* Left Column: Eyebrow + Cinematic Heading + Crimson Accent Line */}
          <div className="lg:col-span-5">
            <p className="about-eyebrow text-xs font-bold tracking-[0.22em] text-crimson uppercase">
              {ABOUT_CONTENT.eyebrow}
            </p>

            <h2
              id="about-heading"
              className="about-heading mt-3 font-display text-2xl leading-[1.08] font-bold tracking-[-0.025em] text-[#171717] uppercase sm:text-3xl lg:text-[2.25rem] xl:text-[2.5rem]"
            >
              <span className="block">{ABOUT_CONTENT.headingLine1}</span>
              <span className="mt-1 block">
                {ABOUT_CONTENT.headingLine2Prefix}
                <span className="text-crimson">{ABOUT_CONTENT.headingLine2Accent}</span>
              </span>
            </h2>

            <div
              aria-hidden="true"
              className="about-accent-line mt-4 h-[2px] w-14 bg-crimson sm:mt-5"
            />
          </div>

          {/* Right Column: Three Spaced Storytelling Paragraphs */}
          <div className="space-y-4 lg:col-span-7">
            {ABOUT_CONTENT.paragraphs.map((paragraph, index) => (
              <p
                key={index}
                className="about-paragraph text-sm leading-[1.7] text-[#666666] sm:text-[15px]"
              >
                {paragraph}
              </p>
            ))}
          </div>
        </div>

        {/* Impact Statistics Strip */}
        <div
          ref={statsStripRef}
          className="mt-8 border-t border-border pt-7 sm:mt-10 sm:pt-8 lg:mt-9 lg:pt-7"
        >
          <p className="stats-eyebrow text-xs font-bold tracking-[0.22em] text-crimson uppercase">
            {IMPACT_SECTION_EYEBROW}
          </p>

          <dl className="mt-5 grid grid-cols-1 divide-y divide-border sm:mt-6 sm:grid-cols-3 sm:divide-x sm:divide-y-0">
            {IMPACT_STATS.map((stat, index) => (
              <div
                key={stat.id}
                className="stat-item py-5 first:pt-0 last:pb-0 sm:px-8 sm:py-1 sm:first:pl-0 sm:last:pr-0 lg:px-10"
              >
                <dd className="font-display text-4xl leading-none font-extrabold tracking-[-0.03em] text-[#171717] tabular-nums sm:text-5xl lg:text-[3.35rem]">
                  <span
                    ref={(el) => {
                      numberRefs.current[index] = el;
                    }}
                    data-stat-id={stat.id}
                  >
                    {formatImpactNumber(stat.targetValue, stat.padDigits)}
                  </span>
                  {stat.suffix ? (
                    <span className="text-crimson">{stat.suffix}</span>
                  ) : null}
                </dd>

                <dt className="mt-2.5 text-xs font-bold tracking-[0.18em] text-[#171717] uppercase sm:text-[13px]">
                  {stat.label}
                </dt>

                {stat.supportingPeriod ? (
                  <dd className="mt-1 text-xs font-medium tracking-[0.14em] text-[#666666]">
                    {stat.supportingPeriod}
                  </dd>
                ) : null}
              </div>
            ))}
          </dl>
        </div>
      </Container>
    </section>
  );
}
