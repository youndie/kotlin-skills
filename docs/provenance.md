# Where the rules come from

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
