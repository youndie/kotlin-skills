# kotlin-skills

Agent skills for Kotlin: Ktor servers, Compose Multiplatform clients, KMP project structure, and
the tests that hold them together. Each rule comes with its reason, usually the defect that put it
there.

## The kind of bug they are about

This compiles. The service starts, `/health` answers 200, and Koin's own `verify()` passes:

```kotlin
class CreateInvite(
    private val invites: InviteRepository,
    private val now: () -> Long = System::currentTimeMillis,
)

val inviteModule = module {
    single<InviteRepository> { InMemoryInvites() }
    singleOf(::CreateInvite)
}
```

The first `POST /invites` answers **500**. `singleOf` ignores the default value and asks the
container for a `Function0`, and it does so on first use. `verify()` skips parameters that have a
default. The skill `ktor-server-feature` carries the rule, the fix, and the test that does catch it:

```diff
-    singleOf(::CreateInvite)
+    single { CreateInvite(get()) }
```

```kotlin
@Test fun `the graph really builds it`() {
    assertNotNull(koinApplication { modules(inviteModule) }.koin.get<CreateInvite>())
}
```

[Run it yourself](evidence/koin-default-parameter) (Koin 4.2.2, Ktor 3.6.2).

## Install

In Claude Code:

```bash
claude plugin marketplace add youndie/kotlin-skills
```

```bash
claude plugin install kotlin-fullstack@kotlin-skills
```

Start a new session and ask for the work as you normally would: "add an endpoint that creates an
invite". A skill loads by itself when the task fits it; `/kotlin-fullstack:<skill>` calls one by name.

By Claude Code's own estimate the plugin adds about 2,300 tokens to every session, and a skill
costs 3,000 to 8,000 more when it loads.

Or copy the skills into a project with the [skills CLI](https://github.com/vercel-labs/skills). Take
them all: some link to files in another skill.

```bash
npx skills add youndie/kotlin-skills --skill '*'
```

The skills are written for and tried in Claude Code only. Other agents that read `SKILL.md` files
can load them, but nobody has checked how well that works.

## Skills

Every skill starts by reading your project, and **your project's conventions win over the skill**.
The examples assume Kotlin 2.2+, Ktor 3.x and Koin 4.x.

**For any Kotlin project**

| Skill | Use it when you |
|---|---|
| [`ktor-server-feature`](plugins/kotlin-fullstack/skills/ktor-server-feature/SKILL.md) | add or change a route, use case, repository, worker or DI binding; receive a webhook; chase a 500 |
| [`compose-client-feature`](plugins/kotlin-fullstack/skills/compose-client-feature/SKILL.md) | add a screen: repository, use case, view model, Screen / Content, navigation, session |
| [`kmp-testing`](plugins/kotlin-fullstack/skills/kmp-testing/SKILL.md) | write or place a test, check that a test catches anything, or ask why a green build missed a bug |
| [`kmp-project-structure`](plugins/kotlin-fullstack/skills/kmp-project-structure/SKILL.md) | start a KMP project, add a module or target, decide where a class belongs |
| [`kmp-shared-contract`](plugins/kotlin-fullstack/skills/kmp-shared-contract/SKILL.md) | add or change an endpoint's path or DTO shared by the client and the server |
| [`kotlin-conventions`](plugins/kotlin-fullstack/skills/kotlin-conventions/SKILL.md) | name things, decide whether an interface or a base class is earned, review Kotlin code |
| [`compose-kit-component`](plugins/kotlin-fullstack/skills/compose-kit-component/SKILL.md) | design or review the API of a reusable component in a UI kit |
| [`kotlin-native-cinterop`](plugins/kotlin-fullstack/skills/kotlin-native-cinterop/SKILL.md) | bind a C library (or Rust with a C ABI) so that a consumer can link it |

**Built around a particular tool.** These name the author's open-source tools in their steps, so
they help most if you use the tool or are ready to adopt it.

| Skill | Use it when you | Expects |
|---|---|---|
| [`design-to-compose`](plugins/kotlin-fullstack/skills/design-to-compose/SKILL.md) | build a screen from design PNGs or a Claude Design canvas and measure how far it is from them | [viddik](https://github.com/youndie/viddik) 0.5.0+ |
| [`native-service-bootstrap`](plugins/kotlin-fullstack/skills/native-service-bootstrap/SKILL.md) | stand up a new Kotlin/Native service, from an empty directory to a deployed image | [keel](https://github.com/youndie/keel), [kore](https://github.com/youndie/kore), [sborka](https://github.com/youndie/sborka) |
| [`kmp-library-release`](plugins/kotlin-fullstack/skills/kmp-library-release/SKILL.md) | release a KMP library or a Gradle plugin and check it the way a consumer gets it | [sborka](https://github.com/youndie/sborka), [proba](https://github.com/youndie/proba) |
| [`product-brief`](plugins/kotlin-fullstack/skills/product-brief/SKILL.md) | turn an idea into a technical brief and a designer brief that agree on every screen state | [docs-bootstrap](https://github.com/youndie/docs-bootstrap) |
| [`backlog-item`](plugins/kotlin-fullstack/skills/backlog-item/SKILL.md) | work a backlog one item, one pull request at a time, under `/loop` | [docs-bootstrap](https://github.com/youndie/docs-bootstrap) |

**Separate plugins** in the same marketplace:

| Plugin | Use it when you | Install |
|---|---|---|
| [`research-method`](plugins/research-method/skills/measurement-study/SKILL.md) | run a benchmark, spike or study whose verdict has to survive review; not about Kotlin | `claude plugin install research-method@kotlin-skills` |
| [`kompot`](https://github.com/youndie/kompot/blob/main/skills/kompot-layout/SKILL.md) | lay out a screen on [kompot](https://github.com/youndie/kompot), a server-driven UI toolkit; lives in that repository | `claude plugin install kompot@kotlin-skills` |

How they hand work to each other:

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

## Does it make a difference?

Not shown yet. In the one comparison run so far, Claude Sonnet 5.6 wrote a view model over two
flows, where one dead source must not freeze the other. It passed a hidden test in 4 of 4 runs
with the plugin and in 4 of 4 without it. A current model already knows that trap. The other
skills have not been compared this way. [Task, check and every result](evidence/README.md).

## Companion skills

These skills say where things live in a full-stack project and why. They do not teach Compose or
Kotlin case by case; [chrisbanes/skills](https://github.com/chrisbanes/skills) does, and eight of
its skills sit beside these without competing for a task. Nothing here needs them. Which eight,
what each adds, and where the two disagree: [docs/companion-skills.md](docs/companion-skills.md).

## Where the rules come from

From public services and libraries you can read, and from production code that is not public,
described generically. The full list: [docs/provenance.md](docs/provenance.md).

## Contributing

Repository layout, the version rule and the checks CI runs: [CONTRIBUTING.md](CONTRIBUTING.md).

## License

[MIT](LICENSE).
