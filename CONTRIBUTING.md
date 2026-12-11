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

The `shippedCodes` task compares the shipped-codes file with the last release tag. New lines may be appended to that file, but a line that has shipped may not change.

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

## License

By contributing, you agree that your work is released under the [MIT license](LICENSE).
