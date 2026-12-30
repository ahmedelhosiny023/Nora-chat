# His rules, and the locked core

Two lists, kept in one place because they are the same kind of thing: what the agent may not
decide for itself. Everything else is his to ask for and the agent's to build, through the gate.

Both were stated by him on 30 Dec 2026. Nothing here is a proposal.

## 1. The four standing rules

His words: «القواعد الأربع اللي اتفقنا عليها أساسية ومش بتتغير … أنا عايز القواعد تبقى اللي أنا
بحددها وهي تسجلها.»

1. **Payment** — anything involving payment asks him every time.
2. **Deletion** — anything being deleted asks him every time.
3. **Reading and execution** — run without asking.
4. **Waiting on him** — items waiting on his own decisions stay as they are.
5. **The whole truth** — «ودي قاعدة من ضمن القواعد — إنه يقول الحقيقة كاملة.» When it cannot do
   something, it says all of it: the capability is missing, it is not a connection problem, it can
   write it, and which step needs him (deployment, an account, a key, a card). Every time, in its
   own words.

Nothing else is a general rule. Not in a table, not in code, not in a prompt, not as a fallback
when a rule is missing. Any other rule comes from him at runtime, is recorded when he says it, and
applies from then on. A capability with no rule from him has no rule.

The 114 table is a capability sheet: number, capability, what it does, executor, state today.
The four rules live here, once, not as a column repeated 114 times.

## 2. The locked core

His words: «ثبّت دي ومتخليش حد يلمسها.» Confirmed 30 Dec 2026.

The agent never modifies these — no gate, no approval, no exception:

| # | Locked | What it covers |
|---|---|---|
| 1 | The clock and the run loop | the cron trigger, `scheduled()`, the step machine and run state |
| 2 | His rules file | this file, and the machine-readable copy beside it |
| 3 | The gate and the rollback path | the compile gate, the promote check, the previous-version store |
| 4 | Keys and tokens | every secret binding, the deploy credential, the CI secrets |
| 5 | The database and memory schema | D1 tables, the memory store, migrations |
| 6 | The voice model files and the app signing key | `chat-app/app/src/main/assets/voice/*`, `chat-app/app/keys/*` |

A self-change that touches one of these is refused **before it becomes a candidate**, and the
refusal is recorded. A change to this list is itself something he approves.

## 3. How much of this is actually enforced today

Said plainly, because "locked" that is only prose is not locked.

| Locked | State |
|---|---|
| 1 clock and loop | enforceable by path — the promote check refuses a candidate whose diff touches the cron/scheduled/step-machine paths |
| 2 rules file | enforceable by path, and only if these files are never writable by a tool the agent calls |
| 3 gate and rollback | **not enforceable once the agent can deploy itself.** It is enforced today because the deploy credential is not the agent's: it cannot ship, so it cannot weaken the check |
| 4 keys and tokens | same as 3. The secrets are not readable back out, but code that runs with `env` can use them, so the lock is the credential staying out of its hands |
| 5 database and schema | enforceable by path — no DDL from a tool; migrations only through the gate |
| 6 voice files and signing key | enforceable by hash. The signing key is not in the worker at all; it lives in CI |

The honest summary: 1, 2, 5 and 6 can be locked in the system now. 3 and 4 are locked **only
while the deploy credential is held outside the agent**. Making them locked after self-deploy is
its own piece of work: the promote step has to verify the locked paths against a hash manifest
before it ships, and the credential the agent uses must be one that can only promote a version
that passed that check.

## 4. The machine-readable copy

`docs/rules.json` holds the same two lists so the engine reads them instead of quoting them. When
he changes a rule, both files change in the same commit, and that commit is the record.
