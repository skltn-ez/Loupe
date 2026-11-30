# Loupe — agent notes

## Repo facts
- Repo is PUBLIC: github.com/skltn-ez/Loupe, branch `main`, remote `origin` already set.
- `loupe-gallery-spec.md` currently sits at the root. In Task 0, `git mv` it to
  `docs/SPEC.md` and expand it; don't keep two spec files.
- `.gitignore` (Task 0) must include: `*.jks`, `*.keystore`, `key.properties`,
  `local.properties`, `/build`, `/app/build`, `.gradle/`, `.idea/`, `*.apk`.
- Before EVERY push run `git grep -i -n "password\|storepass\|\.jks"` and
  confirm nothing secret is tracked.
