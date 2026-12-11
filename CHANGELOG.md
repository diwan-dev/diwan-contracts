# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

Changes since the last release are listed in [CHANGELOG_UNRELEASED.md](CHANGELOG_UNRELEASED.md).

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
