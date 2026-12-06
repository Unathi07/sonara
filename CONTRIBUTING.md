# Working on Sonara

## One task at a time

1. Read [project status](docs/status.md) and choose an unblocked issue from [tracker #1](https://github.com/Unathi07/sonara/issues/1).
2. Set the issue's planning status to **In progress** and record blockers when needed.
3. Branch from the latest main, for example `fix/2-reproducible-setup`, `feature/5-song-search` or `docs/project-status`.
4. Make one focused change. Use clear commit prefixes such as feat:, fix:, test:, docs: or chore:.
5. Open a PR using the template. Use `Closes #N` only when the issue's full scope is complete; otherwise use `Related to #N`.
6. Review the diff and check results. When working solo, record a self-review; request a collaborator's review when one is available.
7. Merge completed work, close its issue and update the tracker/status/roadmap.

## Standards

- Java 21; keep HTTP handling, business behaviour and persistence separate.
- Validate external input with explicit request contracts.
- Include meaningful coverage for new behaviour and important failure cases.
- Record the checks actually run; clearly state checks that could not run.
- Keep credentials and private data out of commits, examples and screenshots.
- Use synthetic metadata for demos. No audio files are required for the current scope.
- Add migration and API documentation when a change affects schema or behaviour.

## Definition of Done

Acceptance criteria met; relevant checks pass with evidence; changes reviewed and merged; API/setup/schema docs updated where relevant; tracker reflects the result. A dependency or generated test file alone does not make an implementation verified.

## Planning

Sprints are ordering aids with no fixed dates. Story points are relative estimates. Future frontend/account/product choices remain revisable. Close only completed work; leave tracker #1 open while the project develops.
