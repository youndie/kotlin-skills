# The changelog: what a consumer reads before moving

Referenced from [SKILL.md](../SKILL.md), step 5.

Read on 2026-12-03: ten of our libraries publish to Maven Central (`sborka.central=true` —
appframe, bochka, booblik, chronik, kompot, petich, plakat-ui, toon-ui, viddik, vojak) and one of
them, appframe, keeps a `CHANGELOG.md`; kvadrant-ui keeps one without being on Central. The others
say what changed in the GitHub release alone, where they have one.
**No defect is on record for this rule**; it is here because of what step 6 does. A consumer is
moved by a pull request — ours or Renovate's — and the notes of the versions it crosses are the
only account of the change that reaches that pull request. Notes written at release time can
only be as complete as a reading of `git log` then; a line added by the pull request that made
the change is written by the one who knows what a caller will see.

## The rule, as appframe wrote it

appframe's `CHANGELOG.md` opens with it, and it is the form to copy:

* the shape is [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), with `## [Unreleased]`
  on top;
* **a pull request that changes what a caller sees adds its line under `Unreleased` in the same
  pull request**: a public declaration, a default, a behaviour, the coordinates, the requirements
  (a JVM floor, a target added or dropped). What a caller cannot see — a refactoring, a test, CI —
  gets no line;
* **a change that renames or reorders anything public has an `Upgrading` part**, with the call
  before and after, and it speaks of bytecode as well as source: a value class in a signature
  (`Dp`, an id) changes the JVM name of the method, so a call that still compiles can fail to link
  against the old jar. The ABI dump of step 1 is where that shows; the changelog is where it is
  said in words;
* an entry names the backlog item or the pull request it came from, as a link.

kvadrant-ui's entries show the other half worth copying: each breaking change says what it does
**by default** ("neither moves a pixel by default: every golden but one is byte-identical"), which
is the first thing a consumer deciding whether to move wants to know.

## Where it sits in a release

Derived from step 5, not learned from a release: no library has yet been tagged with a changelog
in its tree.

1. **Before the tag**, the last change renames `Unreleased` to the version and its date and opens
   an empty `Unreleased` above it. The tag then names a tree that carries its own entry, by the
   same reasoning that makes the tag name the commit that was built.
2. **An empty `Unreleased` at that point is a finding, not a formality.** Either nothing a caller
   sees changed — and then ask what the release is for — or lines are missing: read
   `git log <previous tag>..HEAD` against the ABI dump's diff and add them before the tag.
3. **The GitHub release's body is that entry**, plus what step 5 already asks of it (the version,
   the tag, the sborka run, the order among our libraries). One text in two places, copied, so
   that the file and the release cannot say different things about one version.
4. A snapshot has no entry of its own: its changes are the lines under `Unreleased`.

## What it is not

* Not a commit log. Conventional Commits already give that, and `git log` prints it.
* Not a place for a claim nobody checked. A line that says a call "compiles unchanged" is a
  consumer probe's result ([consumer-probes.md](consumer-probes.md)), or it is not written.
* Not retroactive by default. A library adopting the file starts at `Unreleased`; rebuilding the
  history of released versions is a task of its own, and where the `changelog` skill of
  [chrisbanes/skills](https://github.com/chrisbanes/skills) is installed, it is that skill's task:
  it reconciles notes against tags, history and pull requests and reports what it could not verify.
