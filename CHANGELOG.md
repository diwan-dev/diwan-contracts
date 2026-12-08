# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.1.0] - Unreleased

### Added
- `Arrayable<K, V>` in package `org.aristonis.diwan.contracts.support`: an object that turns itself
  into a `Map<K, V>` through `toMap()`. It never returns `null`, keys are never `null`, and nested
  `Arrayable` values are returned as they are.
- `ai/` folder: an `AGENTS.md` rules file and skills for coding agents.
- JPMS module `org.aristonis.diwan.contracts` with zero runtime dependencies, built for Java 17.
