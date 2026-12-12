Fixtures for the about-header checker (`scripts/AboutHeaders.java`), read by its `--expect <dir>` mode.
Each file is a small Java source with a `.txt` extension on purpose, so javac and other tools never treat it as Java.
Names: `pass-<case>.txt` must produce no problem; `fail-<reason>-<case>.txt` must report that reason first.
Reasons: no-header, header-not-first, no-end, no-desc, long-line, unknown-key, planning-id, orphan.
