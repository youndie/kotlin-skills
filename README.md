# kotlin-skills

Claude Code skills for Kotlin full-stack work: Kotlin Multiplatform project structure, the
shared wire contract, Ktor servers compiled to the JVM and to Kotlin/Native, Compose Multiplatform
clients, the testing that holds all of it together, and the naming and abstraction conventions
underneath.

Two sources, plus one tool. The public source is [mani](https://github.com/youndie/mani): a
budget planner with a Compose client for Android, iOS, desktop and the browser, one server
compiled twice, and one contract module shared by all of them; its code is the reference for the
two-build mechanics, the contract and the platform plumbing. The larger patterns (use cases with
typed errors, tenancy and role tiers, derived view-model state) come from production services
and apps that are not public; they are described generically, with the defect that motivated
each rule named next to it. Where a rule is specific to one product, the skill says so.
Three more public services are built on this stack and are cited where a rule came from one of
them: [shashki](https://github.com/youndie/shashki) and [konekt](https://github.com/youndie/konekt)
(use cases, `@Resource` paths and typed errors on a JVM server over PostgreSQL) and
[haul](https://github.com/youndie/haul) (every screen a server-driven tree). What they paid for
on a JVM service over PostgreSQL — the pool under an outage, migrations a rolling deploy
survives, workers on two replicas — is a reference of `ktor-server-feature`; shashki's screens
are where `compose-client-feature` learned its second view-model shape.
The tool is [viddik](https://github.com/youndie/viddik), the screenshot-testing toolkit the
testing and design skills lean on; `design-to-compose` needs its `viddikDesignParity` task
(viddik 0.5.0 and later).
`product-brief` writes for [docs-bootstrap](https://github.com/youndie/docs-bootstrap), the
documentation format and checks the briefs are shaped for.
`backlog-item` works that format's file-per-item backlog; the reference project keeps no backlog
of its own, so the pick rule is exercised on the docs-bootstrap example, not on mani.
`native-service-bootstrap` has its own sources, all of them public: the services it was written from
([katcher](https://github.com/youndie/katcher), [metrik](https://github.com/youndie/metrik),
[tracy](https://github.com/youndie/tracy), [shildik](https://github.com/youndie/shildik)) and the two
libraries that now carry most of what it used to spell out — the Gradle conventions in
[sborka](https://github.com/youndie/sborka) and the process lifecycle in
[kore](https://github.com/youndie/kore). That split is deliberate and the skill says so: **a
convention compels, a skill describes**, and where the two disagree the convention is right.

## Skills

| Skill | Use it when |
|---|---|
| [`product-brief`](plugins/kotlin-fullstack/skills/product-brief/SKILL.md) | turning an idea or a feature request into a technical brief for docs-bootstrap and a designer brief that agree on every screen and state |
| [`backlog-item`](plugins/kotlin-fullstack/skills/backlog-item/SKILL.md) | advancing a docs-bootstrap backlog one item per run, under `/loop`: pick by rule, implement with the matching skill, docs and status in the same PR |
| [`kmp-project-structure`](plugins/kotlin-fullstack/skills/kmp-project-structure/SKILL.md) | starting a KMP project, adding a module or target, deciding where a class belongs, shaping packages |
| [`kmp-shared-contract`](plugins/kotlin-fullstack/skills/kmp-shared-contract/SKILL.md) | adding or changing an endpoint or a DTO; anything about how the client and the server talk |
| [`ktor-server-feature`](plugins/kotlin-fullstack/skills/ktor-server-feature/SKILL.md) | a route, a validation rule, a storage port and its per-build implementations, DI, auth, errors |
| [`native-service-bootstrap`](plugins/kotlin-fullstack/skills/native-service-bootstrap/SKILL.md) | standing up a **new** Kotlin/Native service: targets, config, migrations and the SQLite pool, ordered shutdown and probes, the runtime image, the chart, CI — and the two allocators that decide whether it survives its container limit |
| [`compose-client-feature`](plugins/kotlin-fullstack/skills/compose-client-feature/SKILL.md) | a screen or feature on the client: repository, use case, view model, Component / Content, navigation, session |
| [`compose-kit-component`](plugins/kotlin-fullstack/skills/compose-kit-component/SKILL.md) | adding or reviewing a reusable component in a UI kit: parameter order and names, size through `modifier`, `interactionSource`, slots or drawn text, `XxxDefaults`, the tests a component owes |
| [`design-to-compose`](plugins/kotlin-fullstack/skills/design-to-compose/SKILL.md) | implementing a screen from a Claude Design canvas or design PNGs and proving it matches: reference PNGs, tokens, fixtures, `viddikDesignParity`, the diff loop |
| [`kmp-testing`](plugins/kotlin-fullstack/skills/kmp-testing/SKILL.md) | writing or placing any test; why a green build missed a bug; whether a test catches its code (`mutationTest`, kaputt) |
| [`kmp-library-release`](plugins/kotlin-fullstack/skills/kmp-library-release/SKILL.md) | releasing a KMP library or a Gradle plugin: snapshot or release, the pre-flight before the first upload, publishing through sborka's workflows, waiting for every module, verifying as a consumer with proba and the probes it cannot replace, the tag, moving the consumers |
| [`kotlin-native-cinterop`](plugins/kotlin-fullstack/skills/kotlin-native-cinterop/SKILL.md) | binding a C (or C-ABI Rust) library into Kotlin/Native: whether to bind at all, static archive or system library, building against the sysroot, where each `.def` flag must live so a consumer links, ownership and threads across the boundary, testing and publishing the klib, the runtime image |
| [`kotlin-conventions`](plugins/kotlin-fullstack/skills/kotlin-conventions/SKILL.md) | naming, abstractions, comments, code review |

A second plugin, `research-method`, holds what is not about Kotlin:

| Skill | Use it when |
|---|---|
| [`measurement-study`](plugins/research-method/skills/measurement-study/SKILL.md) | running a time-boxed study, spike or measurement campaign — or one measurement inside a product backlog item — so that its verdicts survive review: a pre-registered brief frozen by script, a pinned stand, positive controls, a ruler, interleaved arms, a verdict per question with every number traceable to its log |

### Plugins that live in their own repositories

A skill that belongs to one library lives in that library's repository, next to the code it
describes and the tools it runs, and changes in the same pull request as that code. The marketplace
lists it by the repository's `https://` address (a `url` source), so an install needs no SSH set up
for GitHub; its version and its checks are kept there, not here.

| Plugin | Skill | Use it when |
|---|---|---|
| [`kompot`](https://github.com/youndie/kompot) | [`kompot-layout`](https://github.com/youndie/kompot/blob/main/skills/kompot-layout/SKILL.md) | laying out or restyling a screen on kompot's server-driven UI: the component tree on the server, a new wire type and its renderer, a design canvas matched against the frame, a change priced as a server deploy or a client release |

How they relate:

```
product-brief  ──▶  docs-bootstrap (documentation tree, backlog)  ──▶  backlog-item, under /loop
      └──▶  design brief  ──▶  Claude Design canvas  ──▶  design-to-compose      (one item → one PR, with the skills below)

kmp-project-structure  ──▶  kmp-shared-contract  ──▶  ktor-server-feature  ──▶  kmp-testing
        (modules)               (the wire)                      ▲
                                                                │
                            native-service-bootstrap  ──────────┘
                            (a NEW standalone Kotlin/Native service, up to the first /health
                             from the image; the second endpoint is already a feature)

kmp-shared-contract  ──▶  compose-client-feature  ◀──  design-to-compose  ──▶  kmp-testing
                                   ▲                   (canvas → reference PNGs → parity loop)
                                   │
                          compose-kit-component  ──▶  kmp-library-release
                          (the components a screen is built from, as a published API)

              kotlin-conventions  (names, abstractions, comments — across all of the above)
```

Each skill starts with a "Step 0": read the project, and let the project's own conventions win
over the skill. The skills are for repositories that have no convention yet, or that are about
to grow a second platform and want to know which rules pay off before that.

## Companion skills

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

## Install

As a plugin, from GitHub:

```bash
claude plugin marketplace add youndie/kotlin-skills
```

```bash
claude plugin install kotlin-fullstack@kotlin-skills
```

```bash
claude plugin install research-method@kotlin-skills
```

```bash
claude plugin install kompot@kotlin-skills
```

The skills then appear as `/kotlin-fullstack:<skill>` and trigger on their own when a task
matches. If you already have personal skills with the same names, the plugin namespace keeps
them apart, but Claude picks between two matching descriptions by description alone; retire or
rename the older one.

Or without the plugin machinery, by linking each skill into your personal skills directory:

```bash
for s in plugins/kotlin-fullstack/skills/*; do ln -s "$(pwd)/$s" ~/.claude/skills/; done
```

## Layout

```
.claude-plugin/marketplace.json          the marketplace: two plugins here, one fetched from its own repository
plugins/kotlin-fullstack/
  .claude-plugin/plugin.json
  skills/<name>/SKILL.md                 the skill (400 lines at most)
  skills/<name>/examples/*.md            longer code, lifted from the reference project
  skills/<name>/references/*.md          build-file skeletons, grep checklists
  skills/<name>/scripts/*                small dependency-free tools a skill runs (node, python)
  skills/<name>/templates/*.md           documents a skill fills in
  skills/<name>/evals/evals.json         test prompts with checkable expectations (skill-creator shape)
  skills/<name>/evals/files/             fixtures those prompts run against
scripts/check_plugin.py                  what CI holds every change to
```

## Conventions of this repository

- English throughout.
- **Every change to a plugin raises its version** in `plugin.json`, because `claude plugin update`
  compares versions and nothing else: a fix merged under the old number reaches no install. CI
  (`scripts/check_plugin.py --base`) refuses the pull request otherwise; only `evals/` is exempt.
  The same script holds the 400-line budget, the description limit, the frontmatter name and every
  relative link inside a skill — `python3 scripts/check_plugin.py --base origin/main` runs it locally.
  A plugin listed from its own repository is skipped: its repository holds it to the same rule.
- A rule without a reason is not written down. Where the reason is a defect, the defect is
  described.
- Nothing here describes a particular machine. A quirk that does not reproduce in CI is not a
  rule.
- Code in `examples/` is either trimmed from the reference project with comments translated, or
  written for this repository in a fictional domain; each file says which. It is illustrative,
  not a library, and assumes Kotlin 2.2+, Ktor 3.x, Koin 4.x.

## License

MIT.
