---
name: compose-kit-component
description: "Design or review the public API of a reusable Compose Multiplatform component in a UI kit or design-system library (toon-ui, plakat-ui, mutant-ui, kvadrant-ui, oldge-ui and the like): parameter order, one name for the text, modifier and size, enabled and interactionSource, slots versus drawn content, XxxDefaults, hoisted state, frame-clock reads in draw, the tests a component owes. Use for 'add a component to the kit', 'add a button, chip or card variant', 'review this component's signature', 'make the kit's components consistent'. Not for a screen or a feature (compose-client-feature), not for matching a design canvas (design-to-compose), not for publishing the library (kmp-library-release)."
---

# The API of a component in a UI kit

A kit's component is **a public declaration under `explicitApi` and an ABI dump**: a parameter
added, renamed or reordered is a release with an `Upgrading` part, not an edit. A screen's
composable is called from one place and can be reshaped in the pull request that needs it; a
kit's cannot. So the signature is decided once, and decided the same way across the kit, because
a caller learns the kit from its first three components and guesses the rest.

This skill is the house form: what our kits agree on, where they differ, and which side new code
takes. The general reasoning behind component design — why a modifier belongs to the root, when a
slot beats a parameter, what stability buys — is `compose-component-design` and
`compose-performance` of [chrisbanes/skills](https://github.com/chrisbanes/skills), where they
are installed (README, "Companion skills"). Where they and this file disagree about one of our
kits, this file is the one that has read the kit.

## Step 0. Read the kit

1. Its `CLAUDE.md`, and **the component closest to yours**: copy its parameter order, its names
   and its file layout. A kit's own convention wins over this file.
2. **How the kit draws.** Two models are in use, and they decide half of what follows:
   * *drawn* — the component is one `Canvas` whose picture is a pure function of its inputs
     (toon-ui: `toonButtonFrameAt(nowMs, press, hover, …)`), tested as frames, without Compose;
   * *composed* — the component is foundation layouts and text (plakat-ui, mutant-ui, oldge-ui,
     kvadrant-ui), tested through the UI test API and goldens.
3. The ABI dump (`apiCheck`): the signature you are about to add is going into it.

## What the kits do today

Read on 2026-12-03 from the `commonMain` of each kit's core module; public `@Composable`
functions returning `Unit`. **No defect is on record for any row**: nobody has filed a bug that
says "the names differ". The table is why the rules below exist — five kits by one author, and a
caller moving between them relearns each.

| | toon-ui | plakat-ui | mutant-ui | kvadrant-ui | oldge-ui |
|---|---|---|---|---|---|
| components | 46 | 53 | 50 | 45 | 63 |
| `modifier` is the first optional parameter | 45 | 53 | 48 | 42 | 62 |
| take `onClick` without an `interactionSource` | 8 | 1 | 2 | 8 | 0 |
| `XxxDefaults` objects | 0 | 0 | 0 | 2 | 0 |
| a size as a parameter | `width: Dp` on 8 | none | `MutantIcon.size` | none | `OldgeButton.block`, `OldgeIcon.size`, `OldgeSkeleton.width/height` |
| the button's text is called | `label` | `text` | `text` | `text` | `text` |

## The signature

```kotlin
@Composable
public fun PlakatButton(
    text: String,                                        // 1. what it shows
    onClick: () -> Unit,                                 // 2. what it does
    modifier: Modifier = Modifier,                       // 3. the first optional, always
    enabled: Boolean = true,                             // 4. state the caller owns
    loading: Boolean = false,
    interactionSource: MutableInteractionSource? = null, // 5. last before a slot
)
```

* **Required first, then `modifier`, then optionals, then a trailing content slot.** 250 of the
  257 components already hold it; none of the seven that do not is a form to copy.
* **`modifier` goes to the root, once, and first in the chain**: `modifier.size(…).semantics {…}`,
  never `Modifier.size(…).then(modifier)` and never to an inner node. The caller's constraints
  then meet the component's own, and the caller's `testTag` lands on the node a test finds.
* **A new optional parameter goes at the end** (before the slot). Callers pass optionals by name,
  so the position costs them nothing — but any added parameter changes the JVM signature, so it
  is a binary-incompatible change whatever its default. That is `kmp-library-release`'s matter:
  the ABI dump shows it, the changelog says it.

## The rules

### One name for the text

Three kits (plakat-ui, mutant-ui, oldge-ui) hold the same split, and it is the one to follow:

* **`text`** — the string is the component's content: a button, a chip, a badge, a tooltip;
* **`label`** — the string names a control whose content is something else: a checkbox, a switch,
  a slider, a text field, an icon button with a caption;
* **`title`** — the string heads a container: a dialog, a top bar, a card, a list item.

toon-ui calls a button's, a chip's and a FAB's text `label`. **Do not rename it in passing**: it
is a source-breaking change for every caller that names the argument. A new component in toon-ui
follows toon-ui (Step 0); the rename, if it is wanted, is one deliberate change with a deprecated
overload and an `Upgrading` entry.

### Every component that takes a click takes `enabled` and an interaction source

`interactionSource: MutableInteractionSource? = null` — nullable with a `null` default, so
that foundation's `clickable` allocates one only when it needs it and a caller who does not care
pays nothing. Two reasons, both ours:

* **A test has to put the component into its pressed state without racing a gesture.** mutant-ui's
  `TextButtonsPressedTest` and oldge-ui's `ButtonFixtures` do exactly this: the test owns the
  source and emits `PressInteraction.Press`, then reads the frame. A component that builds its
  source inside can only be pressed by a real pointer, held across a frame.
* **A caller sometimes needs the state**: a row that highlights with its button, a tooltip that
  follows hover.

An internal composable that only reads may take the non-null `InteractionSource`.

A *drawn* kit is the exception in form, not in substance. toon-ui's press is its own
`ToonPressState`, built inside each component, and its looks are tested as frames, so nothing is
untested today; what is missing is the caller's side — none of its eight clickable components
lets a caller see or drive the press. The equivalent there is hoisting that state as a parameter
with a `remember…()` default. Not done, not asked for yet; do it when the first caller needs it,
not before.

### Size comes through `modifier`

A `width: Dp` parameter and `modifier.width(…)` are two answers to one question, and which wins
depends on the order inside the component — toon-ui's button applies `modifier.size(w.dp, …)`, so
a caller's `fillMaxWidth()` overrides `width` silently. `block: Boolean` is `fillMaxWidth()`
spelled a second way. New components:

* take their size from the incoming constraints, with the component's own minimum as
  `defaultMinSize` / `sizeIn` after the caller's modifier;
* **draw from the `DrawScope`'s `size`**, not from a parameter — the drawn kits included: a frame
  function takes the width it was measured at;
* keep a size parameter only for what is not the layout's size: an icon's glyph size, a dialog's
  `maxWidth` (and that one is a default — see below).

The existing `width` parameters stay until a breaking release; do not add a ninth.

### A default a caller may need is public, in `XxxDefaults`

kvadrant-ui has the only two, and its comment gives the reason better than a rule could: the
button's padding was a constant, a caller scaled the metric set, and "a scaled-up button came out
with a grown line of text inside an ungrown frame". So:

* a default that is **computed from the theme** is a `@Composable` getter on `XxxDefaults`, not a
  `const` and not a private `val` — `contentPadding: PaddingValues = KvadrantButtonDefaults.contentPadding`;
* a default a caller will want to **start from** (colours with one changed, a minimum size to
  align a neighbour to) is public for the same reason;
* a literal that is nobody's business (`enabled = true`) stays a literal. No empty `Defaults`
  objects for symmetry.

### Drawn text or a slot

* **A kit whose identity is its drawing takes a `String`.** toon-ui sets the label on the canvas
  with its own typesetter; a `content: @Composable () -> Unit` there would be a promise the
  component cannot keep. It then owes the semantics by hand — toon-ui's button sets
  `semantics { text = AnnotatedString(label) }` — because a drawn string is invisible to
  `onNodeWithText` and to a screen reader otherwise.
* **A container takes a slot with its scope, last**: `content: @Composable ColumnScope.() -> Unit`.
* **An optional slot is nullable**, `icon: (@Composable () -> Unit)? = null`, not an empty lambda:
  the component must know the slot is absent to drop its spacing (oldge-ui has 13, plakat-ui 6).
* A `text: String` overload next to a slot overload is fine when the first is one line calling the
  second. Two bodies are two components that will drift.

### State is the caller's

`checked` + `onCheckedChange`, `value` + `onValueChange`, `expanded` + `onDismissRequest`. The
component holds only what no caller could want: the animation's progress, the measured width. State
with several fields that move together (a pager, a sheet) is a `rememberXxxState()` holder passed
as a parameter with that default. Which state lives where on a *screen* is
`compose-client-feature`; this rule is only that a kit component never becomes the owner.

### A frame clock is read in the draw phase — a hypothesis, not a finding

toon-ui's button, checkbox, chip and switch compute their frame in the composable's body from a
`mutableLongStateOf` that `withFrameMillis` advances (`toonButtonFrameAt(nowMs = clock.nowMs, …)`),
and use the result only inside `Canvas`. Read there, the state invalidates the composition every
frame the clock runs; read inside the draw lambda it would invalidate only the draw.

**Nobody has measured this.** The clock runs only while the button loads, breathes or buzzes, the
body is small, and no frame drop is on record. So: new drawn components read frame-rate state
inside `Canvas { }` / `drawBehind { }` (or take a `() -> Long`); existing ones are changed after
a measurement, not before — `compose-performance`, where installed, is how to take one, and
`measurement-study` (the `research-method` plugin) is how to make the number survive review.

## Tests a component owes

Placement and tooling are `kmp-testing`; the list is what a kit component adds to it.

* **A golden per state**, not per component: rest, pressed (through the injected source, or the
  frame function), disabled, focused, loading — in each theme the kit ships.
* **Semantics**: the role, the click action, the text a reader hears — asserted, since for a drawn
  component nothing provides them for free.
* **The keyboard**: focus reaches it, Enter and Space activate it, a disabled one is skipped.
  kvadrant-ui's `KeyboardNavigationTest` and `FocusRingTest` are the form. `compose-focus-navigation`
  and `compose-ui-testing-patterns`, where installed, cover the mechanics.
* **The ABI dump** is regenerated in the same change, and the changelog gets its line.

## Checklist

- [ ] The closest component was read, and the new one matches its order, names and file layout.
- [ ] Required parameters, then `modifier: Modifier = Modifier`, then optionals, then the slot.
- [ ] `modifier` is applied once, to the root, first in the chain.
- [ ] The string is `text`, `label` or `title` by the rule — or by the kit's own, if it has one.
- [ ] It takes a click → it takes `enabled` and `interactionSource: MutableInteractionSource? = null`
      (in a drawn kit: its tests reach the pressed frame some other way, and that way is named).
- [ ] No `width`, `height` or `block` parameter; the picture is drawn from the measured size.
- [ ] A theme-derived default is a `@Composable` getter on `XxxDefaults`.
- [ ] An optional slot is nullable; a container's slot carries its scope.
- [ ] The component owns no state a caller could want.
- [ ] Frame-rate state is read inside the draw lambda.
- [ ] Goldens per state, semantics and keyboard asserted, ABI dump and changelog updated.

## Boundaries

A screen and its view model are `compose-client-feature`. Matching a canvas pixel for pixel is
`design-to-compose`. Module layout, targets and `explicitApi` are `kmp-project-structure` and the
sborka conventions. Publishing, the ABI dump's verdict and the changelog are `kmp-library-release`.
Names in general are `kotlin-conventions`. A component rendered from a server's tree is
`kompot-layout`, in kompot's own repository.
