# Mutation testing with kaputt

`mutationTest` changes the code one small step at a time (`<` to `<=`, a call dropped, a value
returned early) and runs the tests against each change. A change that no test fails on is a
**survivor**: code the tests execute, or do not even execute, without checking it.

The engine is [kaputt](https://github.com/youndie/kaputt), a Kotlin compiler plugin: the portfolio's
fork of JohannesPtaszyk/kaputt. A repository gets it from sborka's
`io.github.youndie.sborka.mutation`, which also pins its version. All properties are in the fork's
[configuration.md](https://github.com/youndie/kaputt/blob/snapshots/docs/configuration.md); where
this file disagrees with it, that file is right.

kaputt never edits a source file, so unlike a mutation made by hand it needs no commit first and
leaves nothing to restore.

## The loop: test, code, mutate

Write the test, write the code, then ask whether that test catches that code:

```bash
git fetch -q
./gradlew :server:mutationTest -Pmutation.targets=jvm -Pmutation.tests=CartRoutesTest
```

By default only the lines changed since `origin/main` are mutated, uncommitted work and untracked
files included. `-Pmutation.tests` takes class names, without a package if you like, and keeps both
the baseline and every mutant to those tests. On a small module that is seconds: a new function in
kesh's `:resp`, 7 mutants, took 6 s.

Name the module's task: with the filter, `./gradlew mutationTest` over the whole build fails in every
other changed module, which has no such test.

A survivor there means **those** tests miss the line; another test may still catch it. Before the
pull request, run once more without `-Pmutation.tests`.

## Read the output, not the exit code

A run with survivors exits 0. So does a run whose scope is empty. Three lines decide what the run
means:

| line | meaning |
|---|---|
| `Incremental mode: 7 of 430 mutants are on lines changed since 'origin/main'` | what was in scope. `0 of …`, then `No mutations to run`: nothing was checked |
| `Running 7 mutants for :resp against jvm (baseline 281ms…)` | the run happened. Without this line there is no verdict |
| `0 of 7 mutants are never executed by the tests` | how many no test even reaches. They are reported as survived |

Runs that look fine and are not:

- **A misspelt test class, before sborka 0.5.0.162.** `Target 'jvm' has no tests, skipping it`, then
  `BUILD SUCCESSFUL`, and `mutation-report.json` says `"score": 100.0` over zero mutants. From
  0.5.0.162 the run fails and names the filter, and a run that measured nothing has the score `n/a`.
  One wrong name next to a right one still goes unnoticed on any version.
- **A failed build.** It leaves the previous run's report on disk. Check the exit code first, then
  the report.
- **A stale `origin/main`.** The scope is then other people's changes too. A checkout without git,
  or a shallow one without the ref, fails with `mutation.since requires a git checkout`.
- **A deleted line.** There is nothing left to mutate, so removing a guard shows up nowhere. Revert
  that change by hand and watch a test fail.
- **A test that skips itself on this host.** Its mutants survive here and die on CI. Read the test
  before calling the survivor a hole.

`Mutation testing aborted: the baseline run … did not pass` means the suite is red with no mutant in
it. Fix that, or leave out one test this host cannot run with `-Pmutation.excludeTests=Class.method`.

The reports are in `<module>/build/reports/mutation-test/`; `mutation-report.html` shows each
mutant's line before and after.

## What to do with a survivor

Take them one at a time. The percentage is not a goal and not a gate: message strings and default
values are a large part of the mutants and rarely matter.

1. **A hole**: a behaviour somebody relies on, and no test fails. Write the test that fails against
   the mutant, then rerun. If the code is not yours to test now, record it in the backlog with
   `file:line` and what can break.
2. **An equivalent**: no input can tell the mutant from the original. Name it and the reason. Do not
   write a contrived test for it.
3. **Text**: a log or error message nobody parses. Say so in one line for all of them.

A survivor is a hypothesis. Before recording a hole, grep the tests for the behaviour: one in razves
was written down as untested while its test existed and skipped itself on a Mac. If the verdict
looks wrong, make the change by hand and run the test. If the test goes red, the defect is in
kaputt; see [below](#a-defect-in-kaputt-itself).

## Other scopes

| question | how |
|---|---|
| do the tests hold a fix already merged? | `-Pmutation.since=<fix>~1`. It covers every line changed since then, not only the fix's |
| all of the changed files, not only the lines | `-Pmutation.changedLines=false` |
| the whole module | `-Pmutation.since=4b825dc642cb6eb9a060e54bf8d69288fbee4904`, git's empty tree. Not the root commit: lines that still stand from it would be left out |
| one file | `-Pmutation.target='*Cart*'`, combined with `since` |
| a native target | `-Pmutation.targets=macosArm64`: a target the module declares, on a host that runs its tests |
| code tested only from another module | `mutation { verifyingTestTasks.add(":net:test") }` (sborka 0.5.0.159) |
| a Gradle plugin tested through TestKit | works from sborka 0.5.0.160. Leave out tests that apply the plugin by coordinate: they run a published copy |

**Never mutated:** `@Composable` and `inline` functions, `const val` and delegated-property
initializers, compound assignments, `++` and `--`, generated code. A run over a screen whose change
is all in composables has nothing to say; that is what the Content tests and goldens are for.

**What it costs** is the baseline plus the tests behind each mutant. Unit tests: seconds to a couple
of minutes. A suite that starts a build or a database for every test: razves's `gradle-plugin` has a
4-minute baseline, and 23 mutants took 21 minutes. Narrow with `-Pmutation.tests` or `since` first,
and do not run such a suite beside anything that measures time.

If a run was cancelled on sborka older than 0.5.0.161, its forks go on working and slow down
whatever runs next. `pgrep -fl runner-jvm.args` lists them; stop only those of your own run.

## Applying it to a repository

```kotlin
plugins {
    id("io.github.youndie.sborka.mutation")
}
```

- Apply it to each module that holds production logic. Not to benchmarks, samples or a module whose
  code is all composables.
- Where the root build declares the other sborka plugins `apply false`, declare this one there too.
  Otherwise Gradle refuses it: `already on the classpath with an unknown version`.
- **Check the sborka version in every place it is pinned.** Before 0.5.0.146 the same plugin id and
  the same task name ran pitest, which asks for `sborka.mutationPackage`.
- Do not hang the task on `check` or on any other task. kaputt instruments the build only when
  `mutationTest` is named on the command line, and refuses to run as a dependency.
- Prove it on the repository: replay the last few `fix:` commits and put the survivors in the
  backlog. Add the command to the repository's docs.

## A defect in kaputt itself

The fork is ours, so a wrong verdict or a crash is fixed there, not worked around for good:

1. an issue in youndie/kaputt with the smallest case;
2. a branch from `snapshots`, which is the working branch, with a test that fails without the fix;
3. the merge publishes snapshot `0.1.0.<run>`;
4. a pull request in sborka moves `kaputt` in `gradle/libs.versions.toml`; its merge publishes the
   next sborka;
5. the repository that found the defect takes that sborka, reruns the case and drops its workaround.
   Only then close the issue.

Nothing goes to the original project without the owner's word.
