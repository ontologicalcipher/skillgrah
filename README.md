# SKILLGRAH (React Web App)

React + TypeScript + Vite + Tailwind CSS rewrite of the imported **SKILLGRAH** Android companion application (`ontologicalcipher/skillgrah`).

## Running Locally

```bash
npm install
npm run dev
```

The app runs on `http://0.0.0.0:3000`.

## Build & Type Check

```bash
npm run lint
npm run build
```

## Architecture Notes

- **Authoritative backend**: Connects to your existing SKILLGRAH Flask server (`BASE_URL` configurable from the connection status banner or Server Settings modal). When no server URL is configured, the app runs in read-only **Demo Preview** mode using the official 7-category, 14-skill seed catalog.
- **Offline cache & pending outbox**: Uses browser `localStorage` in place of Android Room / EncryptedSharedPreferences to cache synced catalogue data, saved mentor bookmarks, and unsent enquiry/contact/safety report drafts.
- **Authentication & RBAC**: No local auth bypass or hardcoded credentials. Public registration strictly permits `learner` or `trainer` (Mentor) roles.
- **Subject + Level Mentor Grants**: Mentor eligibility, availability slots, and booking requests are strictly scoped to exact `(skill_id, level)` grants returned by Flask.
- **Assets**: Preserves the original SKILLGRAH logo, emblem, and bundled `Lora` / `Inter` fonts in `public/`.
- **Payments & Legal**: Payment flows remain in Demo Mode and legal policies remain in placeholder status matching the source project.
