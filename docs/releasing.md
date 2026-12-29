# Releasing

**A release**

1. Raise `versionName` and `versionCode` in `app/build.gradle.kts`, and write what is new into `docs/notes/VERSION.md`.
2. If containers are built differently, look whether `Upgrade.kt` has its step, and try the upgrade of an old container.
3. Get it onto `main`, wait for the build, then `git tag v0.1.0 && sh tools/release.sh v0.1.0 && git push origin v0.1.0`.
4. GitHub checks the conditions and builds everything anew. Then it waits. The APK, not yet signed with the real key, can be downloaded from the run and tried.
5. The owner approves it on the page of the run: Review deployments › release › Approve and deploy. Only then it is signed and published. Refused, or not approved within 30 days, nothing is published.

**When it starts.** Only a tag like `v1.2.3` starts a release, never a push to `main`. `tools/release.sh` stops it unless all of this is true:

- The owner of the repository has pushed the tag, and the repository is public.
- The tag is the same as `versionName`, and its commit is in `main`.
- `versionCode` is larger than in every earlier release, or Android would refuse the update.
- `docs/notes/VERSION.md` exists and has the form below, and there is no release of this version yet.
- The key is stored on GitHub, and the owner's approval is required (environment `release`).

Started by hand (Actions › Release › Run workflow) it only builds.

**What is written about a release.** `docs/notes/VERSION.md` becomes the text on GitHub's page, and the app shows it, in the user's language, to everybody who has an older version: in a notification and when the app is opened. So it has a fixed form, which `python3 tools/notes.py docs/notes/VERSION.md` checks:

```markdown
## English

One line that says what the release is about, 240 characters at most.

### Before updating
- What the user has to know or do first

### New
- What can be done now

### Fixed
- What went wrong and no longer does

### Container system
- What the upgrade changes in existing containers: drivers, services, runtime

### Known issues
- What does not work yet

## 日本語
…
## 简体中文
…
```

- All three languages, in this order, with the same headings and the same number of entries.
- Headings that are not needed are left out. The others keep this order. In Japanese they are 更新の前に, 新機能, 修正, コンテナのシステム, 既知の問題; in Chinese 更新之前, 新功能, 修复, 容器系统, 已知问题.
- One entry is one line. `code`, **bold** and links may be used; pictures, tables and HTML not.
- "Container system" is also shown under "About this container" › "Upgrades", when an upgrade is tapped.

**The key.** Lost, no phone with Onemony can ever be updated again; in other hands, anybody can make updates. So it lies outside of this repository, with a copy in another place. `local.env` names it for builds on the computer. For GitHub, `sh tools/secrets.sh` stores it once as the secrets `ONEMONY_KEY` and `ONEMONY_KEY_PASS`. Only the job that signs sees them. `tools/key.sha256` is its certificate, and `tools/sign.sh` refuses any other. Onemony has no such key yet: before the first release make one, put its SHA-256 as `apksigner verify --print-certs` shows it, with colons and in capitals, into `tools/key.sha256` and into [SECURITY.md](../SECURITY.md).

**GitHub's settings** are made by `sh tools/github.sh`: labels, merging, which actions may run, warnings about dependencies. Private reports, the protection of `main` and of tags, the approval of releases and the search for secrets only exist for public repositories: run it again right after making the repository public.
