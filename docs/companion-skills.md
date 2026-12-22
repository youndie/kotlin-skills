# Companion skills

These skills say **where things live and why, in our stack**: which layer owns a rule, what the
view model derives, what a release must prove. They do not teach Compose or Kotlin case by case —
which effect API and which key, when a state read should be deferred to the draw phase, when a
slot beats a parameter. [chrisbanes/skills](https://github.com/chrisbanes/skills) (Apache-2.0)
does that well, and eight of its skills are written so narrowly that they sit beside ours without
competing for a task. Ours point at them by name, "where installed"; nothing here breaks without
them.

Read at `53184a3` (version 2026.12.3, 2026-12-03). They are written for Jetpack Compose; in a
multiplatform module the project's source sets and its own `CLAUDE.md` win over an Android-only
API in an example.

| Skill of chrisbanes/skills | Works with | What it adds to ours |
|---|---|---|
| `compose-state-and-effects` | `compose-client-feature` | which effect API and which key; `rememberUpdatedState`; state hoisting below the screen. Ours fixes the screen's shape (view model, `UiState`, events); this one decides each effect inside it |
| `compose-performance` | `compose-client-feature`, `compose-kit-component` | stability, skippability, frame-rate state read in the draw phase — and how to measure before changing. `compose-kit-component` names an unmeasured hypothesis about toon-ui and sends the measurement here |
| `compose-component-design` | `compose-kit-component` | the reasoning behind modifier placement, slots and optional content. Ours is the house form across five kits; this one is why the form is what it is |
| `compose-animations` | `compose-kit-component`, `design-to-compose` | which animation API for which change. Ours have no rule on it at all |
| `compose-focus-navigation` | `compose-kit-component`, `kmp-testing` | focus order, `FocusRequester`, key events on desktop and TV. Ours asks that a component's keyboard behaviour be tested; this one says how to build it |
| `compose-ui-testing-patterns` | `kmp-testing`, `compose-kit-component` | semantics-first assertions, interaction state through an injected `MutableInteractionSource`, the test clock. Ours decides where a test lives and what a golden is |
| `kotlin-api-design` | `kotlin-conventions`, `kmp-library-release` | member or extension, factories, value classes, `expect`/`actual` boundaries, seen as a caller. Ours names things and prices an API change at release |
| `changelog` | `kmp-library-release` | reconciling a changelog against tags, history and pull requests. Ours says a line is added in the pull request that makes the change; this one rebuilds what was not written |

They install one at a time with the skills CLI, the way that repository's README does it:

```bash
for s in compose-state-and-effects compose-performance compose-component-design compose-animations compose-focus-navigation compose-ui-testing-patterns kotlin-api-design changelog; do npx skills add chrisbanes/skills --skill "$s"; done
```

The six Compose skills link to each other and are a closed set; install them together. Two links
lead outside it and stay dangling, on purpose: `compose-performance` to `gradle-run`, and
`kotlin-api-design` to `kotlin-control-flow`.

**Not installed, and why:**

| Skill | Why not |
|---|---|
| `release-kotlin-library` | competes with `kmp-library-release` for the same task and knows nothing of sborka's workflows, proba or the consumer probes. Two skills that both match "release the library" are picked between by description alone |
| `gradle-run` | wraps every Gradle call in a `python3` script and forbids a raw `./gradlew`; our repositories' `CLAUDE.md` name the Gradle tasks to run, and CI runs the same ones. Where `compose-performance` says to build through it, build as the repository says |
| `kotlin-concurrency-and-flow` | overlaps `compose-client-feature`, `ktor-server-feature` and `kotlin-conventions` on scopes, `stateIn` and events — and on the server kapkan already compels the cancellation rules. One real difference is listed below |
| `kotlin-control-flow` | no conflict and no gap it fills; `kotlin-conventions` plus ktlint cover it. Install it if the dangling link bothers you |
| `deliver-issue`, `run-project`, `shepherd`, `to-plan`, `implement-with-subagents`, `subagent-delegation` | a workflow of their own, built around an issue tracker. `backlog-item` under `/loop` is ours, built around the docs-bootstrap backlog |
| `simplify-changes`, `grounded-writing`, `sharpen`, `android-benchmark-comparison`, `using-chrisbanes-skills` | nothing against them; none of ours leans on them |

**Where the two disagree, and which wins:**

| Subject | Ours | Theirs | In our repositories |
|---|---|---|---|
| one-shot events out of a view model | `Channel(Channel.UNLIMITED).receiveAsFlow()` | a bounded `Channel(Channel.BUFFERED)` (`kotlin-concurrency-and-flow`) | ours for now. Both buffer an event across a gap with no collector, which is what our rule is for; they differ only once the buffer fills with nobody collecting — a bounded channel refuses or suspends the sender, an unlimited one grows. Neither has happened on record. Undecided, not settled |
| running Gradle | the tasks the repository's `CLAUDE.md` names | only through `gradle-run` | ours |
| releasing | `kmp-library-release`, through sborka | `release-kotlin-library` | ours |
| a component's text | a `String` where the kit draws it, a slot where the caller owns the region | the same: slots for caller-controlled regions, primitives for design-system constraints | no disagreement — listed because it looks like one |

Since 0.10.0 two of our rules were changed to agree with theirs, having no reason of their own to
differ: nothing is launched from a view model's `init`, and the effect that collects events is
keyed on the view model and calls its callbacks through `rememberUpdatedState`.
