Fixtures for the shipped-codes checker (`scripts/ShippedCodes.java`), read by its `--expect <dir>` mode.
Each file is a `.txt` with a `--- tag ---` block (the file as it was at the release tag) and a `--- working ---` block; `--- no tag ---` stands for a repository without a release tag, and no tag block means the file did not exist at the tag.
Names: `pass-<case>.txt` must pass; `fail-<case>.txt` must report a difference; `require-<case>.txt` runs with `--require-tag` and must fail.
The self test also builds a temporary git repository to check the real git calls, including a directory that is not a repository.
