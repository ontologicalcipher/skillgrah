import React, { useMemo, useState } from 'react';
import { Briefcase, Calendar, Compass, GraduationCap, Home, User } from 'lucide-react';
import { InlineStatusNotice, SkillgrahEmblemBadge } from './components/BrandComponents';
import { ServerSettingsModal } from './components/ServerSettingsModal';
import { SkillgrahProvider, useSkillgrah } from './context/SkillgrahContext';
import { AdminConsoleScreen } from './screens/AdminConsoleScreen';
import { BookingsScreen } from './screens/BookingsScreen';
import { ExploreScreen } from './screens/ExploreScreen';
import { HomeScreen } from './screens/HomeScreen';
import { MentorScreen } from './screens/MentorScreen';
import { ProfileAndAuthScreen } from './screens/ProfileAndAuthScreen';
import { SkillDetailScreen } from './screens/SkillDetailScreen';
import { WorkspaceScreen } from './screens/WorkspaceScreen';

type Route =
  | { name: 'home' }
  | { name: 'explore' }
  | { name: 'skill'; skillId: string }
  | { name: 'mentor' }
  | { name: 'bookings' }
  | { name: 'workspace' }
  | { name: 'profile'; reportTarget?: string }
  | { name: 'admin' };

const MAIN_TABS: Array<{ id: 'home' | 'explore' | 'mentor' | 'bookings' | 'workspace' | 'profile'; label: string; Icon: React.FC<{ className?: string }> }> = [
  { id: 'home', label: 'Home', Icon: Home },
  { id: 'explore', label: 'Explore', Icon: Compass },
  { id: 'mentor', label: 'Mentor', Icon: GraduationCap },
  { id: 'bookings', label: 'Bookings', Icon: Calendar },
  { id: 'workspace', label: 'Workspace', Icon: Briefcase },
  { id: 'profile', label: 'Account', Icon: User },
];

const SkillgrahShell: React.FC = () => {
  const vm = useSkillgrah();
  const [route, setRoute] = useState<Route>({ name: 'home' });
  const [showServerSettings, setShowServerSettings] = useState(false);

  const savedMentorIds = useMemo(
    () => new Set(vm.savedMentors.map((m) => m.mentorId)),
    [vm.savedMentors]
  );

  const activeTab =
    route.name === 'skill' ? 'explore' : route.name === 'admin' ? 'profile' : route.name;

  const navigate = (next: Route) => {
    setRoute(next);
    window.scrollTo({ top: 0, behavior: 'instant' as ScrollBehavior });
  };

  return (
    <div className="min-h-screen bg-warm-paper text-deep-navy flex flex-col md:flex-row">
      {/* Desktop / Tablet Sidebar Navigation Rail */}
      <aside className="hidden md:flex md:flex-col md:w-20 lg:w-56 shrink-0 bg-soft-surface border-r border-border-line sticky top-0 h-screen">
        <div className="p-4 flex items-center justify-center lg:justify-start gap-2.5 border-b border-border-line">
          <button
            type="button"
            onClick={() => navigate({ name: 'home' })}
            className="flex items-center gap-2.5 cursor-pointer"
            aria-label="SKILLGRAH Home"
          >
            <SkillgrahEmblemBadge sizeClass="w-9 h-9" />
            <span className="hidden lg:inline font-editorial font-semibold text-lg tracking-tight text-deep-navy">
              SKILLGRAH
            </span>
          </button>
        </div>

        <nav className="flex-1 p-2.5 space-y-1" aria-label="Primary navigation">
          {MAIN_TABS.map(({ id, label, Icon }) => {
            const selected = activeTab === id;
            return (
              <button
                key={id}
                type="button"
                onClick={() => navigate({ name: id })}
                className={`w-full flex flex-col lg:flex-row items-center justify-center lg:justify-start gap-1 lg:gap-3 px-2.5 py-2.5 rounded text-xs lg:text-sm font-medium transition-colors cursor-pointer whitespace-nowrap ${
                  selected
                    ? 'bg-brand-purple-soft text-brand-purple font-semibold'
                    : 'text-muted-ink hover:bg-subtle-surface hover:text-deep-navy'
                }`}
              >
                <Icon className="w-5 h-5 shrink-0" />
                <span>{label}</span>
              </button>
            );
          })}
        </nav>
      </aside>

      {/* Main Content */}
      <div className="flex-1 min-w-0 flex flex-col pb-20 md:pb-0">
        {vm.statusBanner && (
          <div className="sticky top-0 z-30 bg-warm-paper/95 backdrop-blur-xs px-3 md:px-6 pt-2.5 pb-1">
            <InlineStatusNotice message={vm.statusBanner} onDismiss={vm.dismissBanner} />
          </div>
        )}

        <main className="flex-1">
          {route.name === 'home' && (
            <HomeScreen
              categories={vm.categories}
              skills={vm.skills}
              connectionMode={vm.connectionMode}
              pendingOutboxCount={vm.pendingOutbox.length}
              onExploreAll={() => {
                vm.clearFilters();
                navigate({ name: 'explore' });
              }}
              onSelectCategory={(slug) => {
                vm.clearFilters();
                vm.updateFilter({ categorySlug: slug });
                navigate({ name: 'explore' });
              }}
              onOpenMentor={() => navigate({ name: 'mentor' })}
              onOpenSettings={() => setShowServerSettings(true)}
            />
          )}

          {route.name === 'explore' && (
            <ExploreScreen
              categories={vm.categories}
              skills={vm.filteredSkills}
              filter={vm.filter}
              connectionMode={vm.connectionMode}
              pendingOutboxCount={vm.pendingOutbox.length}
              onUpdateFilter={vm.updateFilter}
              onClearFilters={vm.clearFilters}
              onSelectSkill={(skill) => navigate({ name: 'skill', skillId: skill.id })}
              onOpenSettings={() => setShowServerSettings(true)}
            />
          )}

          {route.name === 'skill' && (() => {
            const skill = vm.skills.find((s) => s.id === route.skillId);
            if (!skill) {
              return (
                <div className="max-w-3xl mx-auto p-6">
                  <p className="text-base text-deep-navy">Skill not found in current catalogue.</p>
                </div>
              );
            }
            return (
              <SkillDetailScreen
                skill={skill}
                publicMentors={vm.publicMentors}
                savedMentorIds={savedMentorIds}
                currentUser={vm.currentUser}
                connectionMode={vm.connectionMode}
                isBusy={vm.isBusy}
                onBack={() => navigate({ name: 'explore' })}
                onToggleSaveMentor={vm.toggleSaveMentor}
                onSubmitEnquiry={(n, c, f, l, m) => vm.submitEnquiry(skill.id, n, c, f, l, m)}
                onCreateBooking={(mentorId, fmt, slot, note) =>
                  vm.createBooking(mentorId, skill.id, skill.level, fmt, slot, note)
                }
                onReportTarget={(label) => navigate({ name: 'profile', reportTarget: label })}
              />
            );
          })()}

          {route.name === 'mentor' && (
            <MentorScreen
              currentUser={vm.currentUser}
              categories={vm.categories}
              myApplications={vm.myApplications}
              myGrants={vm.myGrants}
              myAvailability={vm.myAvailability}
              connectionMode={vm.connectionMode}
              pendingOutboxCount={vm.pendingOutbox.length}
              isBusy={vm.isBusy}
              onSubmitApplication={vm.submitMentorApplication}
              onAddAvailability={vm.addAvailability}
              onOpenSettings={() => setShowServerSettings(true)}
            />
          )}

          {route.name === 'bookings' && (
            <BookingsScreen
              currentUser={vm.currentUser}
              bookings={vm.bookings}
              enquiryStatusResult={vm.enquiryStatusResult}
              connectionMode={vm.connectionMode}
              pendingOutboxCount={vm.pendingOutbox.length}
              isBusy={vm.isBusy}
              onLookupEnquiryStatus={vm.lookupEnquiryStatus}
              onTransitionBooking={vm.transitionBooking}
              onOpenSettings={() => setShowServerSettings(true)}
            />
          )}

          {route.name === 'workspace' && <WorkspaceScreen skills={vm.skills} />}

          {route.name === 'profile' && (
            <ProfileAndAuthScreen
              currentUser={vm.currentUser}
              connectionMode={vm.connectionMode}
              pendingOutbox={vm.pendingOutbox}
              savedMentors={vm.savedMentors}
              notifications={vm.notifications}
              isBusy={vm.isBusy}
              onLogin={vm.login}
              onRegister={vm.register}
              onLogout={vm.logout}
              onRequestPasswordReset={vm.requestPasswordReset}
              onRequestEmailVerification={vm.requestEmailVerification}
              onSubmitGuardianConsent={vm.submitGuardianConsent}
              onSubmitContact={vm.submitContact}
              onSubmitSafetyReport={vm.submitSafetyReport}
              onFlushOutbox={vm.flushOutbox}
              onDiscardOutbox={vm.discardOutboxItem}
              onOpenAdminConsole={() => {
                void vm.loadAdminData();
                navigate({ name: 'admin' });
              }}
              onOpenSettings={() => setShowServerSettings(true)}
              initialReportTarget={route.reportTarget}
            />
          )}

          {route.name === 'admin' && (
            <AdminConsoleScreen
              currentUser={vm.currentUser}
              connectionMode={vm.connectionMode}
              overview={vm.adminOverview}
              applications={vm.adminApplications}
              grants={vm.adminGrants}
              enquiries={vm.adminEnquiries}
              safetyReports={vm.adminSafetyReports}
              auditLogs={vm.auditLogs}
              isBusy={vm.isBusy}
              onBack={() => navigate({ name: 'profile' })}
              onRefresh={vm.loadAdminData}
              onScheduleInterview={vm.scheduleInterview}
              onEvaluateInterview={vm.evaluateInterview}
              onUpdateGrantDecision={vm.updateGrantDecision}
              onUpdateEnquiryStatus={vm.updateEnquiryStatus}
            />
          )}
        </main>
      </div>

      {/* Mobile Bottom Navigation Bar */}
      <nav
        aria-label="Mobile navigation"
        className="md:hidden fixed bottom-0 inset-x-0 z-40 bg-soft-surface border-t border-border-line grid grid-cols-6"
      >
        {MAIN_TABS.map(({ id, label, Icon }) => {
          const selected = activeTab === id;
          return (
            <button
              key={id}
              type="button"
              onClick={() => navigate({ name: id })}
              className={`flex flex-col items-center justify-center gap-0.5 py-2 text-[10px] font-medium cursor-pointer ${
                selected ? 'text-brand-purple font-semibold' : 'text-muted-ink'
              }`}
            >
              <span
                className={`px-2 py-1 rounded-full ${
                  selected ? 'bg-brand-purple-soft' : 'bg-transparent'
                }`}
              >
                <Icon className="w-4 h-4" />
              </span>
              <span className="truncate max-w-full px-0.5">{label}</span>
            </button>
          );
        })}
      </nav>

      <ServerSettingsModal
        open={showServerSettings}
        currentUrl={vm.serverUrlInput}
        connectionMode={vm.connectionMode}
        lastSyncMs={vm.lastSyncMs}
        onSaveAndConnect={(url) => void vm.saveServerUrlAndSync(url)}
        onSwitchToDemoPreview={() => void vm.saveServerUrlAndSync('')}
        onClose={() => setShowServerSettings(false)}
      />
    </div>
  );
};

export function App() {
  return (
    <SkillgrahProvider>
      <SkillgrahShell />
    </SkillgrahProvider>
  );
}

export default App;
