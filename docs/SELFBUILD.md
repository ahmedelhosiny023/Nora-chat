# Two loops: the agent adds tools to itself, and changes itself

He asked for two things (30 Dec 2026, 01:45 and 01:57): the app can **add tools to itself** when
he asks, and it can **develop itself and update its environment** in future. Both are one loop
with one stopping point — his word.

Nothing here is called working until it has really run. Every step below is backed by a gate run
or a real call, and where something is still waiting for him it says so.

## The rules these loops live by

Quoted from `docs/STATE.md` §3, and enforced in code, not trusted to a model:

1. The app never links an account by itself.
2. Nothing is published, uploaded, sent or posted before he has seen it.
3. No APK is built, signed or published without his word.
4. Nothing is invented: a capability that does not work is refused in words, never faked.
5. Change only what the item needs. Nothing is added that he did not ask for.
6. Every finished item is proven by a real call or a real run, and reported with its link.

## Loop one: a tool that writes a tool

`chat-app/app/src/main/java/com/manzouma/app/data/ToolSmith.kt`

| Step | What happens | Where |
|---|---|---|
| draft | His words go to the model, which answers with one tool description as JSON: name, what it does, `METHOD https://…` with `{inputs}`, what it returns, and a **real example value** for each input. | `ToolSmith.draft`, `ChatHost.draftManifest` |
| repair, once | A refused description is sent back to the model with the exact reason, and rewritten once. A second refusal ends it. | `ToolSmith.make` |
| judge | The description is checked against the app's own contract — the same rules the dispatcher lives by: a free, well-shaped name; an **API** tool (the only kind the phone can add without a new build); https on the public web; the address and the inputs must name exactly the same things; a return type the app can show; and nothing that spends, signs in or sends. | `ToolSmith.judge` |
| try it once | The tool is really called, with the example values from the description (not the word "test"). An error, a refusal or silence is not a pass. | `ToolSmith.tryOut`, `ToolRunner.call` |
| show it | He gets the name, what it does, the exact address it calls, its inputs, and the real answer it gave. | `ToolSmith.shown` |
| **his word** | The description goes into the decision queue (`dec-tool-<id>`) with what yes and no each do. Nothing is in the registry yet. | `DecisionQueue.add` |
| install | Only when he answers yes (`decide <id> آه`), and the contract is checked **again** at that moment. Then it is registered, marked tested, and appears in every task from then on. | `ToolSmith.install`, `DecisionTools.decide` |

What it refuses, in words, instead of producing something that only looks right:

- a name that is not a tool name, or a name already taken;
- a runner, phone or screen tool (those need a new build, and the refusal says so);
- a plain-http address, or an address on the phone itself (`localhost`, `127.`, `10.`, `192.168.`);
- an address and inputs that do not agree, in either direction;
- an input with no real example value, because then the test call is not a test;
- a return type the app cannot show;
- anything that spends, signs in or sends;
- a test call that errors, refuses or says nothing;
- a yes to a description that has since stopped passing the contract.

Tests: `chat-app/app/src/test/java/com/manzouma/app/data/ToolSmithTest.kt` — 17 tests, one per
way a description can be wrong, the repair-once path, and the whole loop run end to end against a
real local HTTP server (draft → judge → real call → install on yes).

## Loop two: a change to the app itself

`scripts/selfdev/selfdev.py`

```
selfdev.py propose --request "what he asked for" --patch change.diff --report /tmp/cycle.json
selfdev.py show    --branch selfdev/…
selfdev.py merge   --branch selfdev/… --approval yes.txt
```

| Step | What happens |
|---|---|
| propose | A branch off `main` carrying one change; the patch is applied, committed and pushed. |
| gate | The project's own gate runs on that branch in the cloud: `compile-chat.yml` — compile, lint, every unit test, Trivy (HIGH/CRITICAL), TruffleHog, and the screenshots. |
| show | The run link, the conclusion and the full diff. |
| merge | **Refused** without a file that says yes, and **refused** when the gate on that exact commit is not `success`. A green gate is not permission; his word is. |

The same loop carries environment and dependency updates: a bump is a change like any other —
`deps_check` finds what is behind, the bump becomes a patch, the gate proves the app still
compiles, lints and passes every test on the new versions, and it merges only on his word.

### Pinned toolchain (recorded, not assumed)

| Piece | Pinned |
|---|---|
| Runner | `ubuntu-latest` (GitHub-hosted) |
| JDK | Temurin **17** (`actions/setup-java@v4`) |
| Gradle | **9.9.4** (`gradle/wrapper/gradle-wrapper.properties`) |
| Android Gradle Plugin | **9.5.3** |
| Kotlin | **2.5.0** |
| compileSdk / targetSdk / minSdk | **android-37.0** / 37 / 33 |
| Build tools | **36.0.0** |
| Test runtime | Robolectric **4.18.1**, JUnit 4.13.2 |
| Scanners | Trivy (`aquasecurity/trivy-action`), TruffleHog (`trufflesecurity/trufflehog`) |

A change to any of these is a change to the app: it goes through `propose` → `gate` → his word.

## Can the loop break itself? Three protections

He asked it directly (30 Dec 2026, 02:19). Each one is in `scripts/selfdev/selfdev.py` and proven
by `scripts/selfdev/test_selfdev.py`, which runs inside the gate.

1. **The guard.** A change that touches the loop's own files — `scripts/selfdev/`,
   `ToolSmith.kt`, the decision path that installs tools (`DecisionTools.kt`, `DecisionQueue.kt`),
   or the gate workflow — is **refused** on a general yes. The refusal lists the files and names
   the restore point. Only his word about the loop itself (`yes-loop`) lets it through.
2. **The restore point.** Before every merge the loop tags `main`'s current commit on the remote
   (`restore/<branch>-<date>-<time>`) and puts that tag and commit in the merge commit message. A
   bad self-change is one command from undone, and the name of the way back is already in his hands
   before he is asked.
3. **The self-check.** After every merge the loop waits for the gate on the merged `main`. Green:
   it says so. Anything else — failure, cancellation, no run — and the loop reverts the merge
   commit and pushes the revert itself, then tells him.

The tests prove all three by doing them: a general yes is refused with the restore point named, a
real `git revert` in a real repository puts the file back to the exact earlier tree, and a red
gate resolves to `revert` rather than silence.

## What the loops do not do

- They do not merge, publish, deploy or install anything without his yes.
- They do not touch the phone's screen, link an account, or add a paid service.
- They do not claim a tool works because the description looks right: the call decides.
- They do not hide a failure: a red gate and a refused description are both reported as they are.

## The first real cycle

A prayer-times tool, run to prove the loop and then dropped at his word. `docs/STATE.md` §7 has it
in short: the draft, the refusal (`returns: "json"`), the one repair, and the real call that
answered. The tool was never installed; the loop is what stayed.
