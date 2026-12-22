# Evidence

What the README claims, in a form you can run. Each project needs a JDK and Gradle 9.8+.

## A default parameter under `singleOf`

[`koin-default-parameter`](koin-default-parameter): Koin 4.2.2, Ktor 3.6.2. Four tests pin the claim
in the README: `verify()` passes on the broken module, `/health` answers 200, the first
`POST /invites` answers 500, and resolving the type in a test catches it.

```bash
cd evidence/koin-default-parameter && gradle test
```

## Does the plugin change what an agent writes?

2026-12-22. Claude Sonnet 5.6 (`claude-sonnet-5-6`), Claude Code 2.1.348, one prompt per run, plugin
version 0.11.1. **No difference was found.**

| Task | Arm | Runs | Passed the hidden check |
|---|---|---|---|
| view model over two flows, confirmation | without the plugin | 4 | 4 |
| view model over two flows, confirmation | with the plugin | 4 | 4 |
| view model over two flows, screening | without the plugin | 2 | 2 |
| GitHub webhook on a public endpoint, screening | without the plugin | 2 | 2 |

- The plan was written before the first run: [PREREG.md](view-model-ab/PREREG.md). Screening was
  meant to find a task the model fails unaided; it found none, so the tie-break in the plan chose
  the view model.
- The arms differed only in the plugin. The author's own settings, instructions, memory and other
  plugins were off in both, checked in the request that was sent. With the plugin,
  `compose-client-feature` loaded by itself in all four runs; without it, no skill loaded.
- The agent never saw the check. Each check was first shown to pass on a correct solution and to
  fail on one with the defect.
- **What this does not say.** Two small tasks, one model, one check each. The checks look for one
  defect, not at the quality of the code. A rule the model does not already know was not tested.

For each task: the prompt, the project the agent started from (`start/`), the hidden check
(`check/`) and the main file each run produced (`runs/`): [`view-model-ab`](view-model-ab),
[`github-webhook-screening`](github-webhook-screening). To repeat a check, put a file from `runs/` in
place of the one in `start/src/main`, add `check/HiddenCheck.kt` to `start/src/test`, and run
`gradle test`. A webhook run is a new file, so also mount it: add `githubWebhook(events, githubSecret)`
as the first line of the `routing` block in `Application.kt`.

Preparing a third task turned up a defect in a skill instead: the `StatusPages` example in
`ktor-server-feature` answered 500 where Ktor itself answers 415. Fixed in 0.11.2.
