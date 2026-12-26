# Repository instructions

## UI design

All new and modified UI must follow [docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md). Read it before designing or implementing UI, and apply its colors, typography, spacing, shapes, accessibility, and content guidance consistently. When its referenced component sticker sheets are unavailable, use the documented tokens and guidance.

## Commit messages

After every task that changes repository files, review the resulting changes and include a ready-to-copy commit message in the final handoff. Cover the task's changes, including related edits across multiple files, and leave unrelated working-tree changes out of the message.

Use Conventional Commits with `type(scope): summary`. Omit the scope when no single area fits. Choose a type that matches the work, such as `feat`, `fix`, `refactor`, `docs`, `test`, `build`, or `chore`.

Put the suggested commit message in its own fenced code block so it is ready to copy. Keep it compact: use a single short subject in the imperative mood, omit the trailing period, and do not add a body.

Example: `fix(widget): align market watch colors with Folio tokens`

Stage or commit changes only when the user asks.
