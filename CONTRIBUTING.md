# Contributing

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
docs/                                    where the rules come from, companion skills
evidence/                                what the README claims, in runnable form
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

## Plugins that live in their own repositories

A skill that belongs to one library lives in that library's repository, next to the code it
describes and the tools it runs, and changes in the same pull request as that code. The marketplace
lists it by the repository's `https://` address (a `url` source), so an install needs no SSH set up
for GitHub; its version and its checks are kept there, not here. Today that is
[`kompot`](https://github.com/youndie/kompot).

## Working from a clone

To try a change before it is released, link each skill into your personal skills directory instead
of installing the plugin:

```bash
for s in plugins/kotlin-fullstack/skills/*; do ln -s "$(pwd)/$s" ~/.claude/skills/; done
```

If you already have personal skills with the same names, the plugin namespace keeps them apart, but
Claude picks between two matching descriptions by description alone; retire or rename the older one.
