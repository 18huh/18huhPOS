# PowerOS-Updater (`18huh/18huhPOS`) — Clean Folder & Mobile Upload Guide

Authoritative Repository: `https://github.com/18huh/18huhPOS` (`main`)
Raw Base: `https://raw.githubusercontent.com/18huh/18huhPOS/main/`
Releases Base: `https://github.com/18huh/18huhPOS/releases/`

## Clean Directory Layout
- `registry/` — master `index.json` endpoint map (`schemaVersion: 4.0`)
- `devices/` — `index.json` and `templates/` (dynamic developer-defined profiles)
- `policies/` — `rollout-rules.json` and `templates/`
- `releases/` — modular release JSON payloads and `templates/` (NO `.apk`/`.zip` files here)
- `channels/` — `channel-states.json` & `canary-applications.json`
- `queries/` — `index.json` and `templates/`
- `workspaces/` — `workspaces.json` (multi-team/ROM isolation)
- `governance/` — `approval-gates.json` (release train & Go/No-Go records)
- `portals/user/` — User Portal read/download contract
- `portals/developer/` — Developer Portal operations contract
- `.github/workflows/` — `validate_repo.yml` and `build_apk.yml`

Never create folders named `developer.apk/` or store binaries inside JSON folders. Upload `.apk`/`.zip` binaries via **GitHub Releases**.

## Mobile Browser Upload Order (to `main`)
1. `updater.json` (root manifest)
2. `registry/index.json`
3. `policies/rollout-rules.json`
4. `channels/channel-states.json` & `channels/canary-applications.json`
5. `devices/index.json` (and any custom device JSONs)
6. `queries/index.json`, `workspaces/workspaces.json`, `governance/approval-gates.json`
7. `portals/user/README.md`, `portals/developer/README.md`
8. `.github/workflows/validate_repo.yml` & `.github/workflows/build_apk.yml`
9. Upload APK/OTA binaries to `https://github.com/18huh/18huhPOS/releases/new`

## Raw URL Verification Checklist
- `https://raw.githubusercontent.com/18huh/18huhPOS/main/updater.json`
- `https://raw.githubusercontent.com/18huh/18huhPOS/main/registry/index.json`
- `https://raw.githubusercontent.com/18huh/18huhPOS/main/policies/rollout-rules.json`
- `https://raw.githubusercontent.com/18huh/18huhPOS/main/channels/channel-states.json`
- `https://raw.githubusercontent.com/18huh/18huhPOS/main/devices/index.json`
- `https://raw.githubusercontent.com/18huh/18huhPOS/main/queries/index.json`
