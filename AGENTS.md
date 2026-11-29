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
