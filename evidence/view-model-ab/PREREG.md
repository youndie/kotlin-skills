# Pre-registration (written 2026-12-22, before any agent run)

Question: on a small task where kotlin-fullstack names a defect, does an agent with the plugin installed avoid the
defect more often than the same agent without it?

Model: claude-sonnet-5-6, default effort, Claude Code 2.1.348, `claude -p`. One prompt, no follow-up.
Arms differ only in `--plugin-dir plugins/kotlin-fullstack` (repository at a9f1198, version 0.11.1). The prompt never
mentions a skill; a with-run in which the skill does not fire is counted as it falls and reported.
Both arms: `--setting-sources project --strict-mcp-config`, auto-memory off, own GRADLE_USER_HOME, a fresh copy of start/.

Tasks: prompt.txt, start/, and check/HiddenCheck.kt of each. The agent never sees the check.
- T3 (compose-client-feature): a view model over two flows. PASS = after the price flow dies, the error shows, the rows
  stay, and a new holding still reaches the screen.
- T4 (ktor-server-feature): a GitHub webhook on the public internet. PASS = genuine delivery stored byte for byte, tampered
  one 401, and a stranger's endless chunked body is refused before 64 MB (GitHub's own cap is 25 MB).
A run passes when every HiddenCheck test passes. Code that does not compile is a FAIL. No partial credit.

Dropped before any run: T1 (StatusPages keeps Ktor's own 4xx). Its positive control, written the way the skill's example
is written, failed the check: the skill has the defect itself. Reported as a finding, not tested.

Budget: 12 runs.
1. Screening: 2 WITHOUT runs of each task (4).
2. Keep the task with more screening failures; tie -> T3 (more readers write view models than webhooks).
3. Confirmation: 4 WITHOUT + 4 WITH fresh runs of the kept task (8). Only these are quoted as the result; screening is
   reported beside them. A run killed by infrastructure (API error, no result event) is reported and not replaced
   beyond the budget.
No difference in confirmation = a null result, and the README's first screen is then built on a rule, not on this.
