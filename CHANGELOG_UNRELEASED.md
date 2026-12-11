# Unreleased changes

> **Work in progress.** This file lists what has changed since the last release, for features that are
> still being built. An entry here can still change or be removed before the release. At the release,
> the entries move into [CHANGELOG.md](CHANGELOG.md) under the new version and this file is emptied.
> Released versions are listed only in [CHANGELOG.md](CHANGELOG.md).

The entries use the [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) sections.

### Added
- Package `org.aristonis.diwan.contracts.config`, the third exported package of the module.
- `ConfigSource`: a read-only view of configuration. It reads text, lists child keys, and offers
  `require`, a generic typed read, and the named reads `getString`, `getInt`, `getLong`,
  `getDouble`, `getBoolean`, `getEnum`, `getDuration` and `getStringList`.
- `ConfigRepository`: a mutable configuration store with `has`, `set`, `setAll`, `prepend`, `push`
  and `toMap`.
- `ConfigKeys`: the shared key rules every configuration implementation calls. It checks key and prefix syntax (dot-separated, no empty segment), splits a key into segments, and finds the size of an indexed list.
- `ConfigException`: the error for a configuration that cannot be read or used as asked.
- Package `org.aristonis.diwan.contracts.error`: `DiwanContractsErrorCode`, the error-code enum of
  the module with nine codes in the namespace `diwan.contracts`, and `DiwanContractsException`,
  the root of the errors the module throws on purpose.
- The separate artifact `org.aristonis:diwan-contracts-testing` (package
  `org.aristonis.diwan.contracts.testing`) with `ConfigSourceContract`, `ConfigRepositoryContract` and
  `ContractCheck`. It adds no third-party dependency (it depends only on diwan-contracts) and does not use JUnit,
  so a test suite can run the contract checks with any test framework.

### Notes
- A stored `null` reads as empty.
- The dot is the only key separator.
- The accepted value forms may grow in later releases, but they never shrink.
