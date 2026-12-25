# Running the hosted CI: proposal

Nothing is pushed. A push makes the history public and cannot be taken back, so it needs the owner's word at the time.

## The catch

The workflow runs on a push to `develop`, `master` or `feature/**`, and there it **builds an APK signed with the release
key and uploads it** from a public repository. Pushing `feature/audit-remediation` would therefore do more than run
checks. Starting the workflow by hand signs as well.

A pull request builds an unsigned release APK, uses no signing secret and uploads no APK.

## Proposed

A branch name that no push rule matches, and a draft pull request:

```
git push origin feature/audit-remediation:refs/heads/verify/pa1
```

then open a **draft** pull request from `verify/pa1` into `develop`. Do not merge it: a merge is a push to `develop`,
which signs.

| Expected job | Does |
|---|---|
| Build debug APK | `assembleDebug` |
| Build release APK | `assembleRelease`, unsigned |
| Formatting, detekt and lint | `spotlessCheck detekt lintDebug` |
| Unit tests | `rawCoverageReport coverageVerification`, with the minimums in `config/coverage/minimums.properties` |

The unit test job uploads reports as a run artifact and sends coverage to Codecov with its token. Instrumented tests do
not run.

## Checked before proposing (25 December 2026)

- Remote `origin`; its default branch is `develop` at `209c90a`. Only the one branch above would be sent, without tags.
- Commit messages: no attribution or co-author lines, no names of other projects.
- Every line added by every commit not yet published, also lines deleted again later: no key, token, private path or name
  of another project. Addresses are from disposable container networks, private ranges used as test input, or examples.
- All 42 screenshots, looked at one by one: test data only. No text metadata in them.
- Checked at `23ddf77` and the commits of records after it.
- The audit baseline `e042473` is unchanged. The [history rewrite](history-rewrite.md) of 24 December was done.
- Signing secrets reach only the signing step, and the key file is removed when it ends.
- Not tried: whether builds are reproducible. Actions are pinned to a major version, not to a commit.

## Owner decisions

1. Push `verify/pa1` and open the draft pull request: yes or no.
2. Whether a signed APK from a later push to `develop` counts as a release. While the verdict is HOLD, nothing should
   reach `develop`.
3. Publishing the commit author address, which published commits already carry.
