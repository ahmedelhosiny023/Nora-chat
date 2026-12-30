# Removed on 30 Dec 2026: the server-loop workflow and its state branch

Ahmed decided this himself on 30 December 2026, after being told what it was and what it cost.
The record is here so nobody has to guess later why a workflow disappeared.

## What it was

A GitHub Actions workflow, `.github/workflows/server-loop.yml`, added in commit `39ba4be`
(30 Dec 2026 01:58:55 +0200) and adjusted in `9df248d` (30 Dec 2026 02:03:58 +0200), both authored
and committed by `ahmedelhosiny023 <ahmedelhosiny023@yahoo.com>` - the identity agent sessions use
when they commit with his GitHub account. It was an experiment for the requirement "it runs whether
he is awake, asleep or offline": every 15 minutes it fetched the public page
`https://nora-music.surge.sh`, counted its bytes and sha256, cut a one-second clip out of a
generated ffmpeg test pattern, and wrote the tick number and the result into
`state/server-loop.json` on a `loop-state` branch.

It never touched the app. `.github/workflows` is not part of the Android build, and the archive of
build 228 has no `.github` entry at all, so nothing in it ever shipped.

## What it did in practice

The `loop-state` branch reached tick 12. The ticks are throttled by GitHub, not by the cron:

```
{"tick":12,"history":[{"tick":1,"at":"2026-12-29T23:59:27Z","event":"workflow_dispatch","clip_bytes":14030},{"tick":2,"at":"2026-12-30T00:04:28Z","event":"workflow_dispatch","clip_bytes":14030},{"tick":3,"at":"2026-12-30T00:58:21Z","event":"schedule","clip_bytes":14030},{"tick":4,"at":"2026-12-30T02:03:57Z","event":"schedule","clip_bytes":14030},{"tick":5,"at":"2026-12-30T02:51:47Z","event":"schedule","clip_bytes":14030},{"tick":6,"at":"2026-12-30T03:48:51Z","event":"schedule","clip_bytes":14030},{"tick":7,"at":"2026-12-30T04:51:55Z","event":"schedule","clip_bytes":14030},{"tick":8,"at":"2026-12-30T05:48:37Z","event":"schedule","clip_bytes":14030},{"tick":9,"at":"2026-12-30T06:57:20Z","event":"schedule","clip_bytes":14030},{"tick":10,"at":"2026-12-30T08:09:33Z","event":"schedule","clip_bytes":14030},{"tick":11,"at":"2026-12-30T09:02:35Z","event":"schedule","clip_bytes":14030},{"tick":12,"at":"2026-12-30T09:59:14Z","event":"schedule","clip_bytes":14030}],"last":{"tick":12,"at":"2026-12-30T09:59:14Z","event":"schedule","run":"52726139564","page_bytes":1389,"page_sha256":"70f4c0129eaefb3bed1c8af72a96a6deb634637d61a2eb200efa405792823a51","clip_bytes":14030}}
```

Branch tip at removal: `d335c117fb83ecce6752c9fbc9d331e8702c1c61`

## Why it was removed

1. The repository is **private**, so every run bills GitHub Actions minutes to his account - the
   same minutes his app builds need. At up to 96 runs a day and up to 10 minutes each, the free
   2,000 minutes a month could be gone in days.
2. It wrote a commit to a branch on every tick, for no result he asked for.
3. Nobody could name an agent for it: it carried his account's identity, not an agent's.

His instruction: remove it. The branch `loop-state` was deleted with the file, so no scheduled run
can write to it again.

## The file, as it was

```yaml
name: server-loop

# A scheduled tick that runs with no phone and no app involved. It fetches a page,
# cuts a clip with ffmpeg, writes a file, and keeps its state outside the run in the
# state/server-loop.json file on the loop-state branch, so the next tick continues from it.

on:
  schedule:
    - cron: '*/15 * * * *'
  workflow_dispatch:

permissions:
  contents: write

concurrency:
  group: server-loop
  cancel-in-progress: false

jobs:
  tick:
    runs-on: ubuntu-latest
    timeout-minutes: 10
    steps:
      - uses: actions/checkout@v4
        with:
          fetch-depth: 0
      - name: install ffmpeg
        run: sudo apt-get update -qq && sudo apt-get install -y -qq ffmpeg > /dev/null
      - name: load the previous tick's state
        run: |
          git fetch origin loop-state --depth=1 2>/dev/null || true
          if git show origin/loop-state:state/server-loop.json > /tmp/prev.json 2>/dev/null; then
            echo "previous state loaded"
          else
            echo '{"tick":0,"history":[]}' > /tmp/prev.json
          fi
      - name: real work, no phone
        run: |
          set -euo pipefail
          mkdir -p /tmp/loop
          curl -sS -m 30 -A 'nora-server-loop/1.0' https://nora-music.surge.sh -o /tmp/loop/page.html
          BYTES=$(wc -c < /tmp/loop/page.html)
          SHA=$(sha256sum /tmp/loop/page.html | cut -d' ' -f1)
          ffmpeg -loglevel error -f lavfi -i testsrc=size=320x240:rate=25 -t 3 -pix_fmt yuv420p /tmp/loop/source.mp4
          ffmpeg -loglevel error -ss 1 -i /tmp/loop/source.mp4 -t 1 -c copy /tmp/loop/clip.mp4
          CLIP=$(wc -c < /tmp/loop/clip.mp4)
          TICK=$(( $(jq -r '.tick // 0' /tmp/prev.json) + 1 ))
          NOW=$(date -u +%Y-%m-%dT%H:%M:%SZ)
          EVENT="${{ github.event_name }}"
          jq -c --argjson tick "$TICK" --arg now "$NOW" --arg sha "$SHA" --argjson bytes "$BYTES" --argjson clip "$CLIP" --arg event "$EVENT" --arg run "$GITHUB_RUN_ID" \
            '.tick=$tick | .last={tick:$tick,at:$now,event:$event,run:$run,page_bytes:$bytes,page_sha256:$sha,clip_bytes:$clip} | .history=((.history + [{tick:$tick,at:$now,event:$event,clip_bytes:$clip}]) | .[-20:])' \
            /tmp/prev.json > /tmp/loop/state.json
          cat /tmp/loop/state.json
          echo "TICK=$TICK" >> "$GITHUB_ENV"
      - name: save the state outside the run
        run: |
          set -euo pipefail
          git config user.name "nora-server-loop"
          git config user.email "nora-server-loop@users.noreply.github.com"
          if git rev-parse --verify --quiet origin/loop-state > /dev/null; then
            git checkout -B loop-state origin/loop-state
          else
            git checkout -B loop-state
          fi
          mkdir -p state
          cp /tmp/loop/state.json state/server-loop.json
          git add state/server-loop.json
          git commit -m "loop tick $TICK [${{ github.event_name }}] [skip ci]"
          git push origin loop-state
```

## If the same thing is wanted again

The new core (`nora-agent`) does this properly, on Cloudflare's clock instead of GitHub's: one
Worker with a `scheduled()` handler, a tick that claims due runs in one statement, and an event
trail that carries Cloudflare's own `scheduledTime`. It costs no build minutes and it lives next to
the runs it drives. See `docs/STATE.md`.
