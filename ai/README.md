# Diwan Contracts for AI agents

This folder holds files a coding agent reads so it writes correct Diwan Contracts code in your
project. Nothing here runs at build time, and nothing in it is needed at runtime.

| File | What it is |
|---|---|
| `AGENTS.md` | The rules file. Short: what Diwan Contracts is, the entry point, the must and never rules, and where the docs live. |
| `skills/<name>/SKILL.md` | One task per skill, in the Agent Skills format (YAML frontmatter with `name` and `description`, then steps). |

Skills:

| Skill | Use it when |
|---|---|
| `diwan-contracts-usage` | Adding the package, implementing `Arrayable`, reading one, writing a validation rule that reads other fields (`FieldAwareRule`), catching `DiwanException`, defining a package's error codes, pinning shipped error codes with the pin kit, implementing a `ConfigSource`, typed config reads, list reads, config errors, testing a source with the kit, implementing `Jsonable`, writing a `JsonEncoder` adapter, catching `DiwanContractsJsonEncodingException`, implementing `ConsoleKernel`, running a command by name with `call` or `handle`, writing the command-line entry that ends with `terminate`, listing command names, setting the call depth with `maxCallDepth()`, testing with `JsonEncoderContract` or `JsonableContract`, or testing a `ConsoleKernel` with `KernelContract`. |
| `diwan-contracts-report-issue` | Filing a bug against Diwan Contracts. |

The skill names start with `diwan-contracts-` so they sit beside the Diwan Database skills in one
skills folder without a clash.

## Load them

1. Copy the rules into your project's agent file. Paste the body of `AGENTS.md` into your own
   `AGENTS.md` or `CLAUDE.md`, or reference this file from it.
2. Copy the skills you want into the folder your agent reads skills from. For Claude Code that is
   `.claude/skills/` in the project or `~/.claude/skills/` for every project:

```bash
cp -r ai/skills/* .claude/skills/
```

Other agents that support the Agent Skills format read the same folders from their own skills
directory. Each skill is one folder with one `SKILL.md`.

The guides in `docs/en/contracts/` of https://github.com/diwan-dev/diwan-docs stay the source of
truth. If a skill and a guide disagree, trust the guide and report the difference through the
`diwan-contracts-report-issue` skill.
