import React from 'react';
import { Search, X } from 'lucide-react';
import {
  type Category,
  ConnectionMode,
  type ExploreFilterState,
  formatSkillDuration,
  type Skill,
  SyncState,
} from '../types/models';
import {
  ConnectionStatusBar,
  NoteCallout,
  SkillgrahCard,
  SkillgrahSecondaryButton,
  StatusLabel,
} from '../components/BrandComponents';

interface ExploreScreenProps {
  categories: Category[];
  skills: Skill[];
  filter: ExploreFilterState;
  connectionMode: ConnectionMode;
  pendingOutboxCount: number;
  onUpdateFilter: (patch: Partial<ExploreFilterState>) => void;
  onClearFilters: () => void;
  onSelectSkill: (skill: Skill) => void;
  onOpenSettings: () => void;
}

const FilterButton: React.FC<{
  selected: boolean;
  label: string;
  onClick: () => void;
}> = ({ selected, label, onClick }) => (
  <button
    type="button"
    onClick={onClick}
    className={`px-3 py-1.5 text-xs font-medium rounded border whitespace-nowrap shrink-0 transition-colors cursor-pointer ${
      selected
        ? 'bg-brand-purple-soft text-brand-purple border-brand-purple/40 font-semibold'
        : 'bg-soft-surface text-deep-navy border-border-line hover:border-strong-line'
    }`}
  >
    {label}
  </button>
);

export const ExploreScreen: React.FC<ExploreScreenProps> = ({
  categories,
  skills,
  filter,
  connectionMode,
  pendingOutboxCount,
  onUpdateFilter,
  onClearFilters,
  onSelectSkill,
  onOpenSettings,
}) => {
  const hasAnyFilter =
    Boolean(filter.query.trim()) ||
    Boolean(filter.categorySlug) ||
    Boolean(filter.level) ||
    Boolean(filter.format) ||
    Boolean(filter.duration);

  return (
    <div className="max-w-5xl mx-auto px-4 md:px-8 py-5 space-y-4">
      <div>
        <h1 className="text-3xl font-semibold text-deep-navy">Explore skills</h1>
        <div className="mt-3">
          <ConnectionStatusBar
            mode={connectionMode}
            pendingOutboxCount={pendingOutboxCount}
            onOpenSettings={onOpenSettings}
          />
        </div>
      </div>

      {/* Search */}
      <div className="relative">
        <Search className="w-4 h-4 text-muted-ink absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
        <input
          type="search"
          value={filter.query}
          onChange={(e) => onUpdateFilter({ query: e.target.value })}
          placeholder="Search skills (e.g. Python, cooking)"
          aria-label="Search skills"
          className="w-full pl-10 pr-10 py-2.5 text-sm bg-soft-surface border border-strong-line rounded text-deep-navy placeholder:text-muted-ink/70 focus:outline-2 focus:outline-brand-purple"
        />
        {filter.query && (
          <button
            type="button"
            onClick={() => onUpdateFilter({ query: '' })}
            aria-label="Clear search"
            className="p-1.5 text-muted-ink hover:text-deep-navy absolute right-2 top-1/2 -translate-y-1/2 cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        )}
      </div>

      {/* Filter bars */}
      <div className="space-y-3">
        <div>
          <div className="text-xs font-semibold text-muted-ink mb-1.5">Category</div>
          <div className="flex items-center gap-2 overflow-x-auto no-scrollbar pb-1">
            <FilterButton
              selected={!filter.categorySlug}
              label="All"
              onClick={() => onUpdateFilter({ categorySlug: '' })}
            />
            {categories.map((cat) => (
              <FilterButton
                key={cat.slug}
                selected={filter.categorySlug === cat.slug}
                label={cat.name}
                onClick={() =>
                  onUpdateFilter({ categorySlug: filter.categorySlug === cat.slug ? '' : cat.slug })
                }
              />
            ))}
          </div>
        </div>

        <div className="flex flex-wrap items-start gap-x-6 gap-y-3">
          <div>
            <div className="text-xs font-semibold text-muted-ink mb-1.5">Level & Format</div>
            <div className="flex flex-wrap items-center gap-2">
              {['Beginner', 'Intermediate', 'Advanced'].map((lvl) => (
                <FilterButton
                  key={lvl}
                  selected={filter.level === lvl}
                  label={lvl}
                  onClick={() => onUpdateFilter({ level: filter.level === lvl ? '' : lvl })}
                />
              ))}
              {['Home', 'Online'].map((fmt) => (
                <FilterButton
                  key={fmt}
                  selected={filter.format === fmt}
                  label={fmt}
                  onClick={() => onUpdateFilter({ format: filter.format === fmt ? '' : fmt })}
                />
              ))}
            </div>
          </div>

          <div>
            <div className="text-xs font-semibold text-muted-ink mb-1.5">Duration</div>
            <div className="flex flex-wrap items-center gap-2">
              {(
                [
                  ['under-5', 'Under 5 hrs'],
                  ['5-20', '5–20 hrs'],
                  ['over-20', 'Over 20 hrs'],
                ] as const
              ).map(([key, label]) => (
                <FilterButton
                  key={key}
                  selected={filter.duration === key}
                  label={label}
                  onClick={() =>
                    onUpdateFilter({ duration: filter.duration === key ? '' : key })
                  }
                />
              ))}
            </div>
          </div>
        </div>
      </div>

      {/* Count + clear filters */}
      <div className="flex items-center justify-between gap-4 pt-1">
        <div className="text-sm font-semibold text-deep-navy tabular-nums">
          {skills.length} skill{skills.length === 1 ? '' : 's'} {hasAnyFilter ? 'found' : 'in catalogue'}
        </div>
        {hasAnyFilter && (
          <SkillgrahSecondaryButton onClick={onClearFilters} className="!py-1.5 !px-3 !text-xs">
            Clear filters
          </SkillgrahSecondaryButton>
        )}
      </div>

      {/* Skill cards */}
      {skills.length === 0 ? (
        <NoteCallout text="No skills match these filters. Skills with unspecified durations remain visible when no duration filter is active." />
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-3.5">
          {skills.map((skill) => {
            const syncLabel =
              skill.syncState === SyncState.SYNCED
                ? 'LIVE'
                : skill.syncState === SyncState.CACHED
                  ? 'CACHED'
                  : skill.syncState === SyncState.DEMO_ONLY
                    ? 'DEMO'
                    : 'PENDING';
            return (
              <SkillgrahCard key={skill.id} onClick={() => onSelectSkill(skill)}>
                <div className="flex items-start justify-between gap-3">
                  <h2 className="font-editorial text-lg font-semibold text-deep-navy leading-snug">
                    {skill.title}
                  </h2>
                  <StatusLabel
                    label={syncLabel}
                    tone={skill.syncState === SyncState.SYNCED ? 'success' : 'gold'}
                  />
                </div>
                <p className="text-sm text-muted-ink mt-1.5 leading-relaxed">{skill.summary}</p>
                <div className="mt-3 flex flex-wrap items-center gap-1.5">
                  <StatusLabel label={skill.level} tone="purple" />
                  {skill.formats.map((fmt) => (
                    <StatusLabel key={fmt} label={fmt} tone="neutral" />
                  ))}
                </div>
                <div className="mt-2.5 text-xs text-muted-ink">{formatSkillDuration(skill)}</div>
              </SkillgrahCard>
            );
          })}
        </div>
      )}
    </div>
  );
};
