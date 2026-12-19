import React from 'react';
import {
  Briefcase,
  Brush,
  Clock,
  Cloud,
  CloudOff,
  FlaskConical,
  Info,
  MessageSquare,
  Monitor,
  Settings,
  Wallet,
  X,
} from 'lucide-react';
import {
  APP_STRINGS,
  ConnectionMode,
  GrantStatus,
  grantStatusLabel,
  type StatusMessage,
} from '../types/models';

export const SkillgrahHorizontalLogo: React.FC<{
  heightClass?: string;
  onLightTile?: boolean;
  className?: string;
}> = ({ heightClass = 'h-8', onLightTile = false, className = '' }) => {
  const img = (
    <img
      src="/assets/aistudio/SKILLGRAH_OFFICIAL_LOGO_3c513715.png"
      alt={APP_STRINGS.logoAlt}
      referrerPolicy="no-referrer"
      className={`${heightClass} w-auto object-contain block`}
    />
  );

  if (onLightTile) {
    return (
      <div className={`inline-flex items-center bg-soft-surface rounded px-2.5 py-1.5 ${className}`}>
        {img}
      </div>
    );
  }
  return <div className={`inline-flex items-center ${className}`}>{img}</div>;
};

export const SkillgrahEmblemBadge: React.FC<{
  sizeClass?: string;
  className?: string;
}> = ({ sizeClass = 'w-10 h-10', className = '' }) => (
  <img
    src="/assets/aistudio/SKILLGRAH_OFFICIAL_EMBLEM_7fdd2a68.webp"
    alt={APP_STRINGS.emblemAlt}
    referrerPolicy="no-referrer"
    className={`${sizeClass} rounded-full object-cover shrink-0 ${className}`}
  />
);

export const ConnectionStatusBar: React.FC<{
  mode: ConnectionMode;
  pendingOutboxCount: number;
  onOpenSettings: () => void;
  className?: string;
}> = ({ mode, pendingOutboxCount, onOpenSettings, className = '' }) => {
  let bgClass = 'bg-brand-gold-soft border-deep-navy/20 text-deep-navy';
  let Icon = Info;
  let label = 'Demo Preview — connect Flask URL for live data';

  if (mode === ConnectionMode.CONNECTED_LIVE) {
    bgClass = 'bg-status-success-bg border-status-success/25 text-status-success';
    Icon = Cloud;
    label =
      pendingOutboxCount > 0
        ? `Connected to Flask · ${pendingOutboxCount} pending sync`
        : 'Connected to live Flask backend';
  } else if (mode === ConnectionMode.OFFLINE_CACHED) {
    bgClass = 'bg-status-warning-bg border-status-warning/25 text-status-warning';
    Icon = CloudOff;
    label =
      pendingOutboxCount > 0
        ? `Offline cached · ${pendingOutboxCount} queued`
        : 'Offline — showing cached data';
  }

  return (
    <button
      type="button"
      onClick={onOpenSettings}
      aria-label={`${label}. Click to configure Flask server URL.`}
      className={`w-full flex items-center justify-between gap-3 px-3.5 py-2.5 rounded border text-left transition-opacity hover:opacity-90 cursor-pointer ${bgClass} ${className}`}
    >
      <span className="flex items-center gap-2 min-w-0">
        <Icon className="w-4 h-4 shrink-0" />
        <span className="text-xs font-semibold truncate">{label}</span>
      </span>
      <Settings className="w-4 h-4 shrink-0 opacity-85" />
    </button>
  );
};

export const InlineStatusNotice: React.FC<{
  message: StatusMessage;
  onDismiss: () => void;
  className?: string;
}> = ({ message, onDismiss, className = '' }) => {
  const styles = message.isError
    ? 'bg-status-danger-bg border-status-danger/30 text-status-danger'
    : message.isWarning
      ? 'bg-status-warning-bg border-status-warning/30 text-status-warning'
      : 'bg-status-success-bg border-status-success/30 text-status-success';

  return (
    <div
      role="status"
      className={`flex items-center justify-between gap-3 pl-3.5 pr-2 py-2 rounded border ${styles} ${className}`}
    >
      <p className="text-sm leading-snug flex-1">{message.text}</p>
      <button
        type="button"
        onClick={onDismiss}
        aria-label="Dismiss message"
        className="p-1.5 rounded hover:bg-black/5 transition-colors cursor-pointer shrink-0"
      >
        <X className="w-4 h-4" />
      </button>
    </div>
  );
};

export const SkillgrahCard: React.FC<{
  children: React.ReactNode;
  onClick?: () => void;
  className?: string;
  padded?: boolean;
}> = ({ children, onClick, className = '', padded = true }) => {
  const base = `bg-soft-surface border border-border-line rounded-md ${padded ? 'p-4 md:p-5' : ''} ${className}`;
  if (onClick) {
    return (
      <div
        role="button"
        tabIndex={0}
        onClick={onClick}
        onKeyDown={(e) => {
          if (e.key === 'Enter' || e.key === ' ') {
            e.preventDefault();
            onClick();
          }
        }}
        className={`${base} cursor-pointer transition-colors hover:border-strong-line focus-visible:outline-2 focus-visible:outline-brand-purple`}
      >
        {children}
      </div>
    );
  }
  return <div className={base}>{children}</div>;
};

export const StatusLabel: React.FC<{
  label: string;
  tone?: 'purple' | 'gold' | 'success' | 'warning' | 'danger' | 'neutral';
  className?: string;
}> = ({ label, tone = 'neutral', className = '' }) => {
  const map: Record<string, string> = {
    purple: 'bg-brand-purple-soft text-brand-purple border-brand-purple/25',
    gold: 'bg-brand-gold-soft text-deep-navy border-deep-navy/20',
    success: 'bg-status-success-bg text-status-success border-status-success/25',
    warning: 'bg-status-warning-bg text-status-warning border-status-warning/25',
    danger: 'bg-status-danger-bg text-status-danger border-status-danger/25',
    neutral: 'bg-warm-paper text-deep-navy border-border-line',
  };
  return (
    <span
      className={`inline-flex items-center px-2 py-0.5 text-[11px] font-semibold rounded-[3px] border whitespace-nowrap shrink-0 ${map[tone]} ${className}`}
    >
      {label}
    </span>
  );
};

export const GrantStatusBadge: React.FC<{ status: GrantStatus }> = ({ status }) => {
  let tone: 'success' | 'danger' | 'purple' | 'warning' = 'warning';
  if (status === GrantStatus.APPROVED) tone = 'success';
  else if (
    status === GrantStatus.REJECTED ||
    status === GrantStatus.SUSPENDED ||
    status === GrantStatus.REVOKED
  ) {
    tone = 'danger';
  } else if (status === GrantStatus.INTERVIEW_SCHEDULED) {
    tone = 'purple';
  }
  return <StatusLabel label={grantStatusLabel(status)} tone={tone} />;
};

export const SkillgrahPrimaryButton: React.FC<
  React.ButtonHTMLAttributes<HTMLButtonElement> & { useGold?: boolean }
> = ({ useGold = false, className = '', children, ...props }) => (
  <button
    type={props.type ?? 'button'}
    {...props}
    className={`inline-flex items-center justify-center gap-2 px-4 py-2.5 text-sm font-semibold rounded whitespace-nowrap transition-opacity disabled:opacity-45 disabled:cursor-not-allowed cursor-pointer ${
      useGold
        ? 'bg-brand-gold text-deep-navy hover:opacity-92'
        : 'bg-deep-navy text-soft-surface hover:bg-deep-navy-soft'
    } ${className}`}
  >
    {children}
  </button>
);

export const SkillgrahSecondaryButton: React.FC<React.ButtonHTMLAttributes<HTMLButtonElement>> = ({
  className = '',
  children,
  ...props
}) => (
  <button
    type={props.type ?? 'button'}
    {...props}
    className={`inline-flex items-center justify-center gap-2 px-4 py-2.5 text-sm font-semibold rounded border border-deep-navy text-deep-navy bg-transparent hover:bg-subtle-surface/70 whitespace-nowrap transition-colors disabled:opacity-45 disabled:border-border-line disabled:text-muted-ink disabled:cursor-not-allowed cursor-pointer ${className}`}
  >
    {children}
  </button>
);

export const NoteCallout: React.FC<{
  text: string;
  accent?: 'gold' | 'purple' | 'warning';
  className?: string;
}> = ({ text, accent = 'gold', className = '' }) => {
  const accentColor =
    accent === 'purple'
      ? 'bg-brand-purple-soft/50 border-brand-purple/20 text-deep-navy'
      : accent === 'warning'
        ? 'bg-status-warning-bg/70 border-status-warning/25 text-status-warning'
        : 'bg-warm-paper border-border-line text-muted-ink';

  return (
    <div className={`px-3.5 py-3 rounded border text-xs leading-relaxed ${accentColor} ${className}`}>
      {text}
    </div>
  );
};

export const CategoryIcon: React.FC<{ slug: string; className?: string }> = ({
  slug,
  className = 'w-6 h-6 text-brand-purple shrink-0',
}) => {
  switch (slug) {
    case 'technology':
      return <Monitor className={className} />;
    case 'creative':
      return <Brush className={className} />;
    case 'life-skills':
      return <Clock className={className} />;
    case 'communication':
      return <MessageSquare className={className} />;
    case 'business':
      return <Briefcase className={className} />;
    case 'science':
      return <FlaskConical className={className} />;
    case 'finance':
      return <Wallet className={className} />;
    default:
      return <Monitor className={className} />;
  }
};
