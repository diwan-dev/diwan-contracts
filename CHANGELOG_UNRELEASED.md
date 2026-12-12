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
- `ConfigValues`: the public value helper every repository calls. It offers `copyForSet`,
  `checkElement` and `nativeText`.
- `ConfigException`: the error for a configuration that cannot be read or used as asked.
- Package `org.aristonis.diwan.contracts.error`: `DiwanContractsErrorCode`, the error-code enum of
  the module with ten codes in the namespace `diwan.contracts`, and `DiwanContractsException`,
  the root of the errors the module throws on purpose.
- Error code `CONFIG_ENUM_UNAVAILABLE`, for an enum whose constants are not available, for example
  when R8 removes them.
- The separate artifact `org.aristonis:diwan-contracts-testing` (package
  `org.aristonis.diwan.contracts.testing`) with `ConfigSourceContract`, `ConfigRepositoryContract` and
  `ContractCheck`. It adds no third-party dependency (it depends only on diwan-contracts) and does not use JUnit,
  so a test suite can run the contract checks with any test framework.
- Contract check `source.shape.valueAndChildren`: a source built from flat keys keeps both `a` and `a.b`.
- A pinned list of the stable contract check names.
- Gradle task `shippedCodes`, part of `check`, which compares the shipped-codes pin with the last
  release tag. Gradle task `shippedCodesRelease` is the strict form, for the release step.
- `ErrorCodePin` in `diwan-contracts-testing` checks a package's error-code enums against its pin
  file with the named checks `pin.file.present`, `pin.file.notEmpty`, `pin.file.wellFormed`,
  `pin.file.noDuplicateCodes`, `pin.enum.noUnpinnedCode`, `pin.enum.noRemovedCode`, `pin.enum.kind`,
  `pin.enum.contextKeys` and, after `withColumn`, `pin.enum.extraColumns`. Check names never change
  once shipped.

### Changed
- The typed grammar rules of the contract checks are split. Rejections that a later release may
  accept are the `source.grammar.*` checks (`intForms`, `longForms`, `doubleForms`, `booleanForms`,
  `durationForms`, `storedDecimalIsNotInteger`), which can be filtered by the `source.grammar.`
  prefix. Check names outside `source.grammar.` never change once shipped.
- A contract check failure keeps only the class name and stack trace of an implementation
  exception, not its message, cause or suppressed exceptions.
- The repository concurrency check waits until every reader is reading, and each reader reads at
  least 50 times.
- The rule for a shipped error code is reworded: it changes or is removed only on purpose, as a
  BREAKING change, and a removed code is never reused.

### Fixed
- The contract checks reject a negative `Duration` on push and prepend.
- The contract checks cover more stored double forms and `Duration` overflow.
- An enum with no available constants no longer reports the caller's type as unsupported.
- The client skill samples: Kotlin `MapSource` null values and the repository kit factory.

### Notes
- A stored `null` reads as empty.
- The dot is the only key separator.
- The accepted value forms may grow in later releases, but they never shrink.
