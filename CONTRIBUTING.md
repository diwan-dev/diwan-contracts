# Contributing

Thanks for helping. Bug reports, test cases and fixes are all welcome.

## Before you start

- **Security problems:** never open a public issue. Report them privately, as
  [SECURITY.md](SECURITY.md) explains.
- **Bigger changes:** open an issue first, so we can agree on the approach before you write code.
- **Contract changes:** a contract is added only when a Diwan library needs it. Say which library
  and why in the issue.

## Build and test

You need JDK 21 to run Gradle. The tests run on JDK 17.

```sh
./gradlew testOn17
```

A shipped error code is checked in two places. The pin kit (`ErrorCodePin`) is the in-test half:
it proves that the enums equal the pin file and ignores the order of lines. The `shippedCodes` task
is the release half: it compares the shipped-codes file with the last release tag and fails on a
changed, removed or moved line. New lines go at the end of that file. A planned change to a shipped
code is a release decision of the maintainer. It edits the enum and its pin line in one commit and
is recorded as a breaking change. The `shippedCodes` task does not yet know a breaking version
bump, so for that one release the maintainer skips it. A removed code is never reused.

## Pull requests

- Write the failing test first, then the fix.
- Keep one change per pull request.
- Public types and methods need Javadoc that follows
  [docs/documentation-standard.md](docs/documentation-standard.md) (Part A). The build runs javadoc
  with `-Xdoclint:all` and warnings as errors.
- Use [Conventional Commits](https://www.conventionalcommits.org/): `type(scope): subject`, for
  example `feat(contracts): add Arrayable`.
- Add a line to [CHANGELOG_UNRELEASED.md](CHANGELOG_UNRELEASED.md) for anything a user can see.
  The entries move to [CHANGELOG.md](CHANGELOG.md) at the release.

## Kit growth

The testing kit gives clients a list of checks they can run against their own sources. Its growth follows these rules:

- A check is added or tightened only in a minor release. The release notes name it in one line.
- The name of a shipped check never changes, except under `source.grammar.`, whose names may change in a minor release.
- A form that a later release may accept is checked only under the `source.grammar.` prefix. A client can filter checks by that prefix to leave those forms out.
- The names of the `pin.` checks that `ErrorCodePin` adds never change either.

## License

By contributing, you agree that your work is released under the [MIT license](LICENSE).
