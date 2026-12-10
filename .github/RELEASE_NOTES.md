## BuildBox Desktop v2.2.0 — Native AI Agent Harness

### What's New
- **Native Multi-Agent CLI Harness (ACP):** Run **Antigravity CLI (`agy`)**, **OpenAI Codex CLI (`codex`)**, and **OpenCode CLI (`opencode`)** directly on your local Windows workspace using the bidirectional **Agent Client Protocol (ACP)** over `JSON-RPC 2.0`, with automatic headless `NDJSON` fallback.
- **Interactive Approvals & Sandboxed I/O:** Review and approve or reject sensitive file edits and shell commands (`Safe`, `Ask / Auto`, and `Turbo` permission presets) right inside the timeline, with file access scoped to your selected project folder.
- **Auto-Heal CI Loop:** Push agent changes straight to GitHub, monitor the triggered GitHub Actions workflow run, and automatically feed failed build logs back into the active agent session to patch and re-push.
- **Persistent Sessions, Slash Commands & Git Inspector:** Sessions are saved locally with quick switching in the sidebar, `/` command shortcuts (`/fix`, `/review`, `/workflow`, `/tests`, `/new`), `@file` context attachment, and a live `git status` changes drawer.
- **Refined English Installer:** Updated the Obsidian WPF Windows installer to English (`LeftToRight`) with refreshed v2.2.0 release highlights.

### Notes
- Configure custom CLI paths or inspect detected installations anytime under **Settings → CLI Agents (Harness)**.
- To run **Codex CLI** over full bidirectional ACP, install `@agentclientprotocol/codex-acp` (`npm i -g @agentclientprotocol/codex-acp`); otherwise BuildBox automatically falls back to `codex exec --json`.