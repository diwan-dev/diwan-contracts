# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

Changes since the last release are listed in [CHANGELOG_UNRELEASED.md](CHANGELOG_UNRELEASED.md).

## [0.3.0] - 2026-12-12

### Added
- Package `org.aristonis.diwan.contracts.config`, the third exported package of the module.
- `ConfigSource`: a read-only view of configuration. It reads text, lists child keys, and offers
  `require`, a generic typed read, and the named reads `getString`, `getInt`, `getLong`,
  `getDouble`, `getBoolean`, `getEnum`, `getDuration` and `getStringList`.
- `ConfigRepository`: a mutable configuration store with `has`, `set`, `setAll`, `prepend`, `push`
  and `toMap`.
- `ConfigKeys`: the shared key rules every configuration implementation calls. It checks key and
  prefix syntax (dot-separated, no empty segment), splits a key into segments, and finds the size
  of an indexed list.
- `ConfigValues`: the public value helper every repository calls. It offers `copyForSet`,
  `checkElement` and `nativeText`.
- `ConfigException`: the error for a configuration that cannot be read or used as asked.
- `DiwanContractsErrorCode`, the error-code enum of the module with ten codes in the namespace
  `diwan.contracts`, among them `CONFIG_ENUM_UNAVAILABLE` for an enum whose constants are not
  available (for example when R8 removes them), and `DiwanContractsException`, the root of the
  errors the module throws on purpose.
- The separate artifact `org.aristonis:diwan-contracts-testing` (package
  `org.aristonis.diwan.contracts.testing`). It depends only on diwan-contracts and does not use
  JUnit, so a test suite can run its checks with any test framework.
- `ConfigSourceContract`, `ConfigRepositoryContract` and `ContractCheck` in the test kit: named
  checks for a config source or repository. Check names never change once shipped, except the
  `source.grammar.*` checks (`intForms`, `longForms`, `doubleForms`, `booleanForms`,
  `durationForms`, `storedDecimalIsNotInteger`), which hold rejections a later release may accept
  and can be filtered by the `source.grammar.` prefix. A failure keeps only the class name and
  stack trace of an implementation exception, never its message.
- `ErrorCodePin` in the test kit checks a package's error-code enums against its pin file with the
  named checks `pin.file.present`, `pin.file.notEmpty`, `pin.file.wellFormed`,
  `pin.file.noDuplicateCodes`, `pin.enum.noUnpinnedCode`, `pin.enum.noRemovedCode`,
  `pin.enum.kind`, `pin.enum.contextKeys` and, after `withColumn`, `pin.enum.extraColumns`.
- Gradle task `shippedCodes`, part of `check`, which compares the shipped-codes pin with the last
  release tag. Gradle task `shippedCodesRelease` is the strict form, for the release step.

### Changed
- The rule for a shipped error code is reworded: it changes or is removed only on purpose, as a
  BREAKING change, and a removed code is never reused.

### Notes
- A stored `null` reads as empty.
- The dot is the only key separator.
- The accepted value forms may grow in later releases, but they never shrink.

## [0.2.0] - 2026-12-09

### Added
- Package `org.aristonis.diwan.contracts.error`: the shared error-code base that every Diwan
  package uses for its errors.
- `ErrorCode`: a stable error code. Its `code()` has the form `<namespace>.<NAME>`. Each code has
  a kind and the context keys that every exception with that code carries.
- `ErrorKind`: the kind of an error, which tells the caller what to do. The kinds are `USAGE`,
  `CONFIG`, `DATA`, `TRANSIENT`, `ENVIRONMENT` and `INTERNAL`.
- `DiwanException`: the abstract base of every Diwan package error. It holds the error code and
  checked context, and it offers `rootCause()` and `originalMessage()` for debugging.
- `DiwanCoreErrorCode.UNKNOWN`: the code for a failure that a package has no code for. The cause
  is always kept.
- A `codeSize` Gradle task that lists main Java files over 500 code lines.

## [0.1.0] - 2026-12-08

### Added
- `Arrayable<K, V>` in package `org.aristonis.diwan.contracts.support`: an object that turns itself
  into a `Map<K, V>` through `toMap()`. It never returns `null`, keys are never `null`, and nested
  `Arrayable` values are returned as they are.
- `ai/` folder: an `AGENTS.md` rules file and skills for coding agents.
- JPMS module `org.aristonis.diwan.contracts` with zero runtime dependencies, built for Java 17.
