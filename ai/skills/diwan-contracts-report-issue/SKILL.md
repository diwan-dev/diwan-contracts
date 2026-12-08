---
name: diwan-contracts-report-issue
description: Prepare and file a bug report against Diwan Contracts. Use when a Diwan Contracts type behaves differently from its docs, the docs do not explain a failure, or the user asks to report an issue.
---

# Report a Diwan Contracts issue

## Security problems

If the problem is a vulnerability, do not file a public issue, a public discussion or a pull
request, and never run `gh issue create`. Tell the user to report it privately as `SECURITY.md` in
the repository says (an email to the maintainer listed there), and stop.

## Steps

1. Reduce the failure to the smallest code that still fails.
2. Collect: Diwan Contracts version, Java version or Android API level, and whether the project
   uses the module path or the class path.
3. Copy the full exception with its cause chain, not only the top message.
4. Scrub it (see below), write the report to a file, show it to the user, and file it only after
   they approve.

## Example

```bash
gh issue create --repo diwan-dev/diwan-contracts \
  --title "toMap() documentation does not say whether the map is a copy" \
  --body-file issue.md
```

`issue.md`:

```markdown
**Diwan Contracts version:** 0.2.0
**Java / Android:** Java 17
**Module path or class path:** class path

**Code:**
    Map<String, Integer> data = point.toMap();

**Error (full cause chain):**
    ...

**Expected:**
**Actual:**
```

## Pitfalls

- Never include secrets, tokens, or data that identifies a person. Replace them with placeholders.
- Do not paste the whole project. A minimal example is faster to fix.
- Check the `arrayable.md` guide first. Behavior that looks wrong may be a documented rule, such as
  a nested `Arrayable` coming back as it is.
- A bug in the implementation of `Arrayable` in your own class is not a Diwan bug. Check it against
  the rules in the guide first.
- A report about the docs goes to diwan-dev/diwan-docs. A report about a skill goes to
  diwan-dev/diwan-contracts.

Docs: `docs/en/contracts/ai/report-issue.md` in https://github.com/diwan-dev/diwan-docs
