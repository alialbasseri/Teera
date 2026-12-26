# Teera on GitHub Actions (instead of Ali-ROG)

Workflow: `.github/workflows/teera-ci.yml` (branch `ci-actions`). Proven green on item 5: branch `ci-check-item5` (item5-reminders + CI files), run 51865838019, pictures match the Ali-ROG ones. One Linux job, in order:

1. `:core:test :room:test :server:test` (TEERA_SERVER_ONLY=1)
2. `:app:assembleDebug :app:testDebugUnitTest`: the debug APK, which talks to teera-test (root build.gradle.kts picks the server from the branch name; only the live branch gets the live server)
3. `:web:wasmJsBrowserDistribution`
4. `:desktop:test` under xvfb (all desktop tests)
5. Render pictures: each line of `teera/ci/renders.txt` runs `:desktop:test --tests <filter> -Pteera.screens=<dir>`, makes contact sheets (`teera/ci/sheets.py`, one sheet per screen with all sizes side by side), and commits PNGs + `sheet-*.jpg` to `teera/design/<folder>/` on the same branch.

It never deploys anything: not teera-test, not the live server, no release.

## Use it from an item branch

```bash
# 1. once per branch: take the CI files (files only, no history from ci-actions)
git fetch origin ci-actions
git checkout origin/ci-actions -- .github/workflows/teera-ci.yml teera/ci/sheets.py teera/ci/README.md
# keep your branch's own teera/ci/renders.txt if it has one; otherwise also take it:
git checkout origin/ci-actions -- teera/ci/renders.txt

# 2. say which pictures you want (folder, test filter, optional -P options)
echo 'item5   *NotifyRender*' >> teera/ci/renders.txt

# 3. commit and push: branch names item*, combined*, ci-* start the workflow
git add .github teera/ci && git commit -m "CI files" && git push
```

## Wait for it, then read the results

```bash
B=item5-reminders
gh api "repos/alialbasseri/Teera/actions/runs?branch=$B&per_page=3" \
  --jq '.workflow_runs[]|select(.name=="Teera CI")|[.id,.status,.conclusion,.head_sha[:8]]|@tsv'
RUN=<id>
gh api repos/alialbasseri/Teera/actions/runs/$RUN/jobs --jq '.jobs[].steps[]|[.name,.conclusion]|@tsv'
```

A full run takes about 30 minutes (item 5 check: tests 5, APK 6, web 7, desktop tests 6, pictures 7). Gradle cache makes later runs shorter.

- **Pictures:** when the run is green, `git pull` the branch: they are in `teera/design/<folder>/` (commit "CI pictures: ..."). Also in the run's download `teera-pictures` (30 days).
- **APK:** download `teera-apk-debug` (14 days):
  `gh api repos/alialbasseri/Teera/actions/runs/$RUN/artifacts --jq '.artifacts[]|[.id,.name]|@tsv'` then
  `gh api repos/alialbasseri/Teera/actions/artifacts/<id>/zip > apk.zip`.
  The CI does not put it on the public download link; that stays a separate step after Ali's yes.
- **Web build:** download `teera-web` (7 days).
- **Failed tests:** download `teera-test-reports`, or read the log:
  `gh api repos/alialbasseri/Teera/actions/jobs/<job id>/logs | grep -E "FAILED|error:" | head`.

Pull before your next push: the CI adds the pictures commit to your branch.
A push that only changes `teera/design/**` or `*.md` starts nothing.
A new push to the same branch cancels the run still going there.

## Run it again or ask for other pictures

- Re-run: `gh api -X POST repos/alialbasseri/Teera/actions/runs/$RUN/rerun`
- Pictures only / build only, or other render lines, without a push: the workflow's "Run workflow" button
  (inputs `renders`, `commit`, `parts`). GitHub offers this only once the workflow file is also on the
  default branch (master).

## Notes

- Linux only (cheapest minutes). The repo is public now, so Actions minutes cost nothing.
  If it goes private (item 25) it gets 2000 free minutes a month: Linux counts 1x, Windows 2x, macOS 10x.
  The older workflows `ios-build.yml` (macOS) and `windows-build.yml` start on every push that touches the
  app's code, so on a private repo they would use the minutes up fast: make them manual-only then.
- Pictures are drawn by Compose Desktop on Linux with Noto fonts. Teera's own Arabic fonts are bundled, so
  text matches; emoji may look slightly different from Windows (Noto Color Emoji).
- Still on Ali-ROG (backup): the Windows installer test on a real Windows desktop, emulator runs, anything
  that needs Ali's own phone.
- No secrets are needed: the debug keystore is in the repo. A store (release) build would need the upload
  key as GitHub Actions secrets; Ali adds those himself when the time comes.
