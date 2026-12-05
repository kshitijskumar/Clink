# Agent guidelines

## Code conventions

- Icons come from Compose resources. Add a vector drawable under
  `shared/src/commonMain/composeResources/drawable/` and load it with
  `vectorResource(Res.drawable.<name>)` (or `painterResource`). Do not draw
  icons in Kotlin: no `ImageVector.Builder` or path code.
- Top-level `private` functions in a file are only for small, generic helpers.
  Logic that belongs to a component (a ViewModel, store or screen) goes inside
  that component, or into a use case if it is large or shared. A screen's
  private sub-composables stay in the screen's file.
- Navigation (screens, sheets, back) goes through the view model: the screen
  sends an intent, the view model sends an effect, and the screen passes the
  effect to a host callback that `AppNavHost` wires to the navigator. Screens
  do not call navigation callbacks directly from clicks. Why: view-model tests
  then cover navigation, including the guard that ignores taps while the
  screen is not resumed.
- A `when` whose subject is a sealed type or an enum lists every case and has
  no `else` branch. Cases that share a body go on one branch, separated by
  commas. Why: adding a new case then fails to compile at every `when` that
  has to handle it, instead of silently falling into `else`. (A `when`
  without a subject, over plain conditions, still ends in `else`.)
