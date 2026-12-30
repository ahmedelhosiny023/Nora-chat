# The loop: one way a message becomes an answer

Written 2026-12-30, before the build. This is the shape the loop takes, what already exists in
the tree, and what still has to be built. It is the document the parent asked for so the loop
carries its hooks from the first build instead of being retrofitted.

## Where it sits

Every message he sends ends in one function: `ChatHost.ask(message)` in `ui/ChatHost.kt`. The
few routes before it are his own words taken literally and answered without the model - «احفظي»,
«امسحي», the Drive link, the build cues. Everything else goes through `ask`, and `ask` is where
the loop lives. There is no second path to the model, and the loop must not add one.

## The seven stages

1. **READ.** `chat/Intent.kt` (`Intents.of`) decides what kind of message this is: a question, an
   action, a decision, chatter. It is decided once, before anything else, and it decides what
   travels with the request.
2. **LOOK.** If the answer needs a fact, it is looked up before she answers: `chat/RecordLookup.kt`
   for his own records, `web_search` for the world. A fact that was looked for and not found is
   said as not found - never filled in from the model's memory. This is the rule that produced
   the "not found" line he has already seen working.
3. **ACT.** The tool the answer names runs on the phone (`data/ToolCalls.kt`, `chat/MediaTools.kt`,
   `data/MediaJobs.kt`) or on the server (`data/MediaApi.kt`). Every action has to verify its own
   result before it is announced: `DocWriter.verify` for a document, `MediaJobs.usable` for a
   downloaded file, `ImageOps.sizeOf` for a picture, the build's own exit code for a build.
4. **SAY WHAT FAILED, FROM FACTS.** A failure is a line in the conversation with its reason
   (`data/SendFailure.kt`), never silence and never a canned sentence in her voice. A tool she
   wanted and did not have is written down (`data/ChooserLog.kt`) so the chooser is fixed from
   real use. Cancellation is not a failure and says nothing.
5. **SHORT ANSWER.** What she did, in his words, in the length the thing deserves.
6. **STOP FOR HIS DECISIONS.** Money, publishing, his accounts and anything irreversible go to
   `data/DecisionQueue.kt` and wait. A skill never crosses that line either.
7. **DESCRIBE ITSELF FROM STATE.** `data/SelfFacts.kt`: the tool count, whether voice is ready,
   the version - read from the registry and the engines at answer time, never estimated.

## The skills step

`chat/Skills.kt` exists and is tested, and **nothing calls it**. A skill is a named routine with
its trigger words and the command it runs: writing it costs tokens once, running it costs
nothing, and the model is kept for understanding and judgement (his instruction, 30 Dec, from
the video he sent).

The loop calls it between READ and LOOK:

- `Skills.match(text, skills)` - a routine for this message, or null when it needs thinking.
- A match runs the routine and reports the result as a fact. A skill that fails is reported, not
  retried silently, and a skill never runs anything on the decision list above.
- After the same kind of task twice (`Skills.worthLearning`), the app writes the routine and says
  so - it never starts behaving differently without telling him.

What is missing: a store for the skills on the phone (`SkillStore`, the same shape as the other
stores: one JSON file, read at start, written on change), and the two lines in `ask` that consult
it. Both are small; the file above is what makes them the only place that does it.

## The repair loop's hook

`data/RepairLoop.kt` is real: it reads a compiler's failure, finds the files the error names,
writes the ask that carries the error unchanged, diagnoses it in one plain sentence, and stops
after three tries with what is still broken. `ChatHost.startBuildLoop` runs it: build, fail,
repair, rebuild, and say each step.

What is missing is the way in: the model cannot start it. `repair_start` is the tool that exposes
it, and it is the hook this document exists for:

- It appears in the registry like any other tool, so she can reach it when a build is what the
  message needs.
- It runs `startBuildLoop` with the project's current zip, and returns the line she reads back.
- It never spends his money and never publishes: it builds the project he already has.
- It is a tool, so it is counted in the tool list she is told about, and a miss is written down
  like any other.

## What this build does not include, and why

- **The update card** (an install button inside the app for the new APK): needs the pinned key
  first, which now exists, and a signed build to point at. Next build.
- **Data-preserving install**: the key is done. The chat stays on the phone by his own rule
  (`AndroidManifest.xml` `allowBackup="false"`, `res/xml/data_extraction_rules.xml`), so there is
  no backup route and none is being added without his word.
- **The skills store's contents**: the mechanism ships first, empty; routines are written from
  real use, never pre-seeded with guesses.

## The rule that keeps it honest

A stage never claims a later stage's work. "Works" is a real call or a real CI run; "saved" is a
store that said yes; "fixed" is a green build. That is the same rule the whole record is kept
under, and the loop is where it is easiest to break.
