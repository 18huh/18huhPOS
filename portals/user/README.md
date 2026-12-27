# PowerOS User Portal Contract (`18huh/18huhPOS`)

- **Repository**: `https://github.com/18huh/18huhPOS` (`main`)
- **Raw Base**: `https://raw.githubusercontent.com/18huh/18huhPOS/main/`
- **Releases Base**: `https://github.com/18huh/18huhPOS/releases/`

## Access Boundary
- **Default Mode**: **READ & DOWNLOAD ONLY**
- Permitted reads: `registry/index.json`, `devices/`, `policies/rollout-rules.json`, `releases/`, `channels/channel-states.json`, and legacy `updater.json`.
- Permitted downloads: verified HTTPS binary assets hosted on GitHub Releases (`https://github.com/18huh/18huhPOS/releases/download/...`).
- **Disallowed**: repository writes, manifest editing, policy edits, channel lifecycle toggles, or admin mutations.
- **Controlled Submissions Only**: consent-checked, client-side PII-redacted Canary Application Form submissions and Support/Upgrade Query tickets routed to the Developer Mode intake contract.
