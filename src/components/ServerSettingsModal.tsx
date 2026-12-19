import React, { useEffect, useState } from 'react';
import { X } from 'lucide-react';
import { ConnectionMode } from '../types/models';
import {
  NoteCallout,
  SkillgrahPrimaryButton,
  SkillgrahSecondaryButton,
} from './BrandComponents';

interface ServerSettingsModalProps {
  open: boolean;
  currentUrl: string;
  connectionMode: ConnectionMode;
  lastSyncMs: number;
  onSaveAndConnect: (url: string) => void;
  onSwitchToDemoPreview: () => void;
  onClose: () => void;
}

export const ServerSettingsModal: React.FC<ServerSettingsModalProps> = ({
  open,
  currentUrl,
  connectionMode,
  lastSyncMs,
  onSaveAndConnect,
  onSwitchToDemoPreview,
  onClose,
}) => {
  const [draftUrl, setDraftUrl] = useState(currentUrl);

  useEffect(() => {
    setDraftUrl(currentUrl);
  }, [currentUrl, open]);

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-deep-navy/45 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="server-settings-title"
      onClick={onClose}
    >
      <div
        className="w-full max-w-md bg-soft-surface border border-border-line rounded-md p-5 md:p-6 shadow-lg"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-4 mb-3">
          <h2 id="server-settings-title" className="text-xl font-semibold text-deep-navy">
            Flask Backend Connection
          </h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close server settings"
            className="p-1 rounded hover:bg-subtle-surface text-muted-ink cursor-pointer"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <p className="text-xs leading-relaxed text-muted-ink mb-4">
          The existing SKILLGRAH Flask server is the single authoritative backend. Browser local storage is used strictly for caching and queued drafts.
        </p>

        <label htmlFor="flask-base-url" className="block text-xs font-semibold text-deep-navy mb-1.5">
          Flask BASE_URL
        </label>
        <input
          id="flask-base-url"
          type="url"
          value={draftUrl}
          onChange={(e) => setDraftUrl(e.target.value)}
          placeholder="https://api.skillgrah.example"
          className="w-full px-3 py-2.5 text-sm bg-soft-surface border border-strong-line rounded text-deep-navy placeholder:text-muted-ink/70 focus:outline-2 focus:outline-brand-purple mb-3"
        />

        <NoteCallout
          accent="purple"
          text="HTTPS is enforced for remote servers. http://10.0.2.2:5000, http://127.0.0.1:5000, or http://localhost:5000 are allowed only for local development."
          className="mb-3"
        />

        <div className="text-xs text-deep-navy mb-1">
          <span className="font-semibold">Current mode:</span>{' '}
          {connectionMode.replace(/_/g, ' ')}
        </div>
        {lastSyncMs > 0 && (
          <div className="text-xs text-muted-ink mb-4">
            Last catalogue sync recorded ({new Date(lastSyncMs).toLocaleString()}).
          </div>
        )}

        <div className="flex items-center gap-2.5 mt-4">
          <SkillgrahSecondaryButton
            className="flex-1"
            onClick={() => {
              onSwitchToDemoPreview();
              onClose();
            }}
          >
            Demo Preview
          </SkillgrahSecondaryButton>
          <SkillgrahPrimaryButton
            className="flex-1"
            onClick={() => {
              onSaveAndConnect(draftUrl);
              onClose();
            }}
          >
            Connect & Sync
          </SkillgrahPrimaryButton>
        </div>

        <div className="flex justify-end mt-3">
          <button
            type="button"
            onClick={onClose}
            className="text-xs font-semibold text-muted-ink hover:text-deep-navy px-2 py-1 cursor-pointer"
          >
            Close
          </button>
        </div>
      </div>
    </div>
  );
};
