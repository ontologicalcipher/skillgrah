import React, { useState } from 'react';
import { ChevronDown, ChevronUp } from 'lucide-react';
import { APP_STRINGS, type Category, ConnectionMode, type Skill } from '../types/models';
import {
  CategoryIcon,
  ConnectionStatusBar,
  NoteCallout,
  SkillgrahCard,
  SkillgrahHorizontalLogo,
  SkillgrahPrimaryButton,
  StatusLabel,
} from '../components/BrandComponents';

interface HomeScreenProps {
  categories: Category[];
  skills: Skill[];
  connectionMode: ConnectionMode;
  pendingOutboxCount: number;
  onExploreAll: () => void;
  onSelectCategory: (slug: string) => void;
  onOpenMentor: () => void;
  onOpenSettings: () => void;
}

const HOW_IT_WORKS = [
  {
    num: '01',
    title: 'Discover',
    body: 'Browse categories or filter by level, format, and duration.',
  },
  {
    num: '02',
    title: 'Compare',
    body: 'Check clear outcomes, prerequisites, and server-approved mentors.',
  },
  {
    num: '03',
    title: 'Enquire or Request',
    body: 'Submit an enquiry for a reference code, or book an approved slot when connected.',
  },
  {
    num: '04',
    title: 'Human-Verified Teaching',
    body: 'Every mentor passes a manual interview per exact subject and level.',
  },
];

const FAQS = [
  {
    q: 'Does approval for Python Beginner allow teaching Python Intermediate?',
    a: 'No. Mentor grants are strictly scoped to one exact subject and level. Each additional level or subject requires its own application and manual interview.',
  },
  {
    q: 'Are offline Demo Preview records real bookings or approvals?',
    a: 'No. Only the Flask backend is authoritative for accounts, mentor approvals, grants, and bookings. Unconnected Demo Preview is strictly read-only.',
  },
  {
    q: 'How does SKILLGRAH protect minors?',
    a: "Minors require guardian consent before participation, and a minor's phone number, email, or exact location are never exposed publicly.",
  },
];

export const HomeScreen: React.FC<HomeScreenProps> = ({
  categories,
  skills,
  connectionMode,
  pendingOutboxCount,
  onExploreAll,
  onSelectCategory,
  onOpenMentor,
  onOpenSettings,
}) => {
  const [openFaq, setOpenFaq] = useState<number | null>(null);

  return (
    <div className="pb-10">
      {/* Deep Navy editorial hero matching website index.html & HomeScreen */}
      <section className="bg-deep-navy text-soft-surface">
        <div className="max-w-5xl mx-auto px-5 md:px-8 py-7 md:py-10">
          <div className="flex items-center justify-between gap-4">
            <SkillgrahHorizontalLogo heightClass="h-8" onLightTile />
            <StatusLabel
              label={connectionMode === ConnectionMode.CONNECTED_LIVE ? 'LIVE' : 'INDORE'}
              tone="gold"
              className="!bg-deep-navy-soft !text-brand-gold !border-brand-gold/40"
            />
          </div>

          <h1 className="mt-7 text-3xl md:text-5xl font-semibold leading-tight tracking-tight text-soft-surface max-w-2xl">
            {APP_STRINGS.tagline}
          </h1>
          <p className="mt-3 text-base leading-relaxed text-hero-muted max-w-2xl">
            SKILLGRAH connects learners with human-vetted mentors for practical skills—verified separately for each exact subject and level.
          </p>

          <div className="mt-6 flex flex-wrap items-center gap-3">
            <SkillgrahPrimaryButton useGold onClick={onExploreAll}>
              Explore Skills
            </SkillgrahPrimaryButton>
            <button
              type="button"
              onClick={onOpenMentor}
              className="px-4 py-2.5 text-sm font-semibold rounded border border-hero-muted/70 text-soft-surface hover:bg-white/10 transition-colors whitespace-nowrap cursor-pointer"
            >
              Become a Mentor
            </button>
          </div>

          <div className="mt-6 flex items-center gap-2 overflow-x-auto no-scrollbar pb-1">
            {categories.map((cat) => (
              <button
                key={cat.slug}
                type="button"
                onClick={() => onSelectCategory(cat.slug)}
                className="px-3 py-2 text-xs text-soft-surface border border-[#777A72] rounded-[3px] hover:border-brand-gold hover:text-brand-gold transition-colors whitespace-nowrap shrink-0 cursor-pointer"
              >
                {cat.name}
              </button>
            ))}
          </div>
        </div>
      </section>

      <div className="max-w-5xl mx-auto px-4 md:px-8">
        <div className="my-4">
          <ConnectionStatusBar
            mode={connectionMode}
            pendingOutboxCount={pendingOutboxCount}
            onOpenSettings={onOpenSettings}
          />
        </div>

        {/* Seven places to start */}
        <section className="mt-5">
          <h2 className="text-2xl font-semibold text-deep-navy">Seven places to start</h2>
          <p className="text-sm text-muted-ink mt-1">{APP_STRINGS.launchLocation}</p>

          <div className="mt-4 grid grid-cols-1 md:grid-cols-2 gap-3.5">
            {categories.map((cat) => {
              const count = skills.filter((s) => s.categorySlug === cat.slug).length;
              return (
                <SkillgrahCard key={cat.slug} onClick={() => onSelectCategory(cat.slug)}>
                  <div className="flex items-start gap-3.5">
                    <CategoryIcon slug={cat.slug} className="w-7 h-7 text-brand-purple shrink-0 mt-0.5" />
                    <div className="flex-1 min-w-0">
                      <h3 className="font-editorial text-lg font-semibold text-deep-navy">{cat.name}</h3>
                      <p className="text-sm text-muted-ink mt-1 leading-relaxed">{cat.blurb}</p>
                      <span className="inline-block mt-2.5 text-sm font-semibold text-brand-purple">
                        See {count} skill{count === 1 ? '' : 's'} →
                      </span>
                    </div>
                  </div>
                </SkillgrahCard>
              );
            })}
          </div>
        </section>

        {/* How SKILLGRAH works */}
        <section className="mt-7 bg-soft-surface border border-border-line rounded-md p-5 md:p-7">
          <h2 className="text-2xl font-semibold text-deep-navy">How SKILLGRAH works</h2>
          <div className="mt-5 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-5">
            {HOW_IT_WORKS.map((step) => (
              <div key={step.num}>
                <div className="w-9 h-[2px] bg-brand-purple mb-2" />
                <div className="text-xs font-semibold text-brand-purple tabular-nums">{step.num}</div>
                <div className="text-base font-semibold text-deep-navy mt-0.5">{step.title}</div>
                <p className="text-sm text-muted-ink mt-1 leading-relaxed">{step.body}</p>
              </div>
            ))}
          </div>
        </section>

        {/* Trust and safety */}
        <section className="mt-7">
          <h2 className="text-2xl font-semibold text-deep-navy">Trust and safety</h2>
          <p className="text-sm text-deep-navy leading-relaxed mt-2 max-w-3xl">
            Anyone can apply to teach without a mandatory degree. Approval is strictly human-reviewed for each exact subject and level—never automatic and never blanket permission. We do not show invented ratings, reviews, or unverified background-check claims.
          </p>
          <NoteCallout
            className="mt-3"
            text="Payment collection, email/SMS notifications, and legal safeguarding policies remain in Demo / Placeholder state until formally configured and reviewed by legal counsel."
          />
        </section>

        {/* FAQ accordion */}
        <section className="mt-7">
          <h2 className="text-2xl font-semibold text-deep-navy mb-2">Frequently asked questions</h2>
          <div className="divide-y divide-border-line border-t border-b border-border-line">
            {FAQS.map((item, idx) => {
              const expanded = openFaq === idx;
              return (
                <div key={item.q}>
                  <button
                    type="button"
                    onClick={() => setOpenFaq(expanded ? null : idx)}
                    className="w-full py-3.5 flex items-center justify-between gap-4 text-left cursor-pointer"
                    aria-expanded={expanded}
                  >
                    <span className="text-sm font-semibold text-deep-navy">{item.q}</span>
                    {expanded ? (
                      <ChevronUp className="w-4 h-4 text-deep-navy shrink-0" />
                    ) : (
                      <ChevronDown className="w-4 h-4 text-deep-navy shrink-0" />
                    )}
                  </button>
                  {expanded && (
                    <p className="pb-3.5 text-sm text-muted-ink leading-relaxed max-w-3xl">{item.a}</p>
                  )}
                </div>
              );
            })}
          </div>
        </section>
      </div>
    </div>
  );
};
