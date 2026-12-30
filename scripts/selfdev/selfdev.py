#!/usr/bin/env python3
"""The loop that changes the app itself, and stops at his word.

One cycle is four steps, in this order and never skipped:

  1. propose  - a branch, off main, carrying one change (a patch file, or a commit already made).
  2. gate     - the project's own gate (compile, lint, every test, Trivy, TruffleHog) run on that
                branch, in the cloud, by the workflow that already exists.
  3. show     - the run link, the conclusion, and the diff in full, for him to read.
  4. merge    - only with a file that says yes, and only when the gate on that exact commit is
                green. Without both, it refuses and changes nothing.

Nothing here merges, publishes, deploys or installs anything on its own: the approval file is the
only way past step 4, and it is written after he has seen the diff and said yes.

Usage
  selfdev.py propose --request "what he asked for" --patch change.diff [--branch NAME]
  selfdev.py gate    --branch NAME
  selfdev.py show    --branch NAME
  selfdev.py merge   --branch NAME --approval yes.txt
  selfdev.py runs    --branch NAME

Environment
  GITHUB_TOKEN   a token for the repo (contents + actions). Never printed, never written down.
  GITHUB_REPO    owner/name, default ahmedelhosiny023/nora-render.
  GATE_WORKFLOW  workflow file, default compile-chat.yml.

The token is read from the environment or from a file given with --token-file, and is never
echoed, logged or put in a URL that gets printed.
"""

import argparse
import json
import os
import re
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

DEFAULT_REPO = "ahmedelhosiny023/nora-render"
DEFAULT_GATE = "compile-chat.yml"

# The loop's own files. A change to any of these is a change to the thing that decides what may
# merge, so it never rides on a general yes: it needs his word about the loop itself, and the
# refusal names the restore point that is already in place before it is asked for.
PROTECTED = (
    "scripts/selfdev/",
    ".github/workflows/compile-chat.yml",
    "chat-app/app/src/main/java/com/manzouma/app/data/ToolSmith.kt",
    "chat-app/app/src/main/java/com/manzouma/app/data/DecisionTools.kt",
    "chat-app/app/src/main/java/com/manzouma/app/data/DecisionQueue.kt",
)

# A yes to the loop itself, as opposed to a yes to an ordinary change.
LOOP_WORD = "yes-loop"


def protected_hits(files):
    """Which of these files are part of the loop that decides what may merge."""
    hits = []
    for name in files:
        for guarded in PROTECTED:
            if name == guarded or name.startswith(guarded):
                hits.append(name)
                break
    return hits


def approval_ok(text, touches_loop):
    """His word, read from the approval file: a general yes is not a yes to the loop."""
    word = text.strip().lower()
    plain = {"yes", "آه", "اه", "أيوه", "ايوه", "نعم", "approve", "approved"}
    loop = {LOOP_WORD, "أيوه-loop", "آه-loop", "yes loop", "yes, loop"}
    if touches_loop:
        return word in loop
    return word in plain or word in loop


def refusal_text(hits, tag, main_sha):
    """What he is told when a change reaches for the loop: what it touches, and the way back."""
    lines = ["REFUSED: this change touches the loop itself:"]
    lines += ["  " + name for name in hits]
    lines.append("a general yes does not cover it. It needs his word about the loop, and the")
    lines.append("restore point is %s (%s) if he wants it undone." % (tag, main_sha[:10]))
    return "\n".join(lines)


def guard(files, word, tag, main_sha):
    """The rule, on its own: may this change merge, and if not, what is said about it."""
    hits = protected_hits(files)
    if hits and not approval_ok(word, True):
        return False, refusal_text(hits, tag, main_sha)
    if not approval_ok(word, bool(hits)):
        return False, "the approval file does not say yes: nothing merges"
    return True, ""


def after_merge(conclusion):
    """What the loop does about the gate on the merged main: keep it, or undo it."""
    return "keep" if conclusion == "success" else "revert"


def restore_tag(branch):
    """The name of the restore point: main as it was, before anything is merged."""
    slug = re.sub(r"[^a-z0-9]+", "-", branch.lower()).strip("-")[:40]
    return "restore/" + slug + "-" + time.strftime("%Y%m%d-%H%M%S")


# --- the plumbing ------------------------------------------------------------------------------

def token(args):
    if args.token_file:
        with open(args.token_file, "r", encoding="utf-8") as handle:
            return handle.read().strip()
    value = os.environ.get("GITHUB_TOKEN", "").strip()
    if not value:
        die("no token: set GITHUB_TOKEN or pass --token-file")
    return value


def api(args, path, method="GET", body=None):
    url = "https://api.github.com" + path
    data = None if body is None else json.dumps(body).encode("utf-8")
    request = urllib.request.Request(url, data=data, method=method)
    request.add_header("Authorization", "Bearer " + token(args))
    request.add_header("Accept", "application/vnd.github+json")
    request.add_header("X-GitHub-Api-Version", "2022-11-28")
    if data is not None:
        request.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(request, timeout=60) as answer:
            raw = answer.read().decode("utf-8")
            return json.loads(raw) if raw.strip() else {}
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", "replace")[:400]
        die("%s %s answered %s: %s" % (method, path, error.code, detail))
    except urllib.error.URLError as error:
        die("%s %s did not go through: %s" % (method, path, error.reason))


def git(*parts, check=True, cwd=None):
    result = subprocess.run(
        ["git"] + list(parts), cwd=cwd, capture_output=True, text=True
    )
    if check and result.returncode != 0:
        die("git %s failed: %s" % (" ".join(parts), (result.stderr or result.stdout).strip()[:400]))
    return result.stdout.strip()


def die(message):
    print("selfdev: " + message, file=sys.stderr)
    raise SystemExit(2)


def say(message):
    print(message, flush=True)


# --- the steps ---------------------------------------------------------------------------------

def latest_run(args, branch):
    """The newest gate run on this branch, or None."""
    runs = api(
        args,
        "/repos/%s/actions/runs?branch=%s&per_page=20" % (args.repo, urllib.parse.quote(branch)),
    )
    for run in runs.get("workflow_runs", []):
        if run.get("path", "").endswith(args.workflow) or run.get("name") == "compile-chat":
            return run
    return None


def wait_for(args, branch, run_id, started):
    """Waits for one run to finish and says how it ended. A red gate is a result, not an error."""
    deadline = time.time() + args.timeout_minutes * 60
    seen = None
    while time.time() < deadline:
        run = api(args, "/repos/%s/actions/runs/%s" % (args.repo, run_id))
        status = run.get("status")
        if status != seen:
            say("  gate: %s" % status)
            seen = status
        if status == "completed":
            return run
        time.sleep(args.poll_seconds)
    die("the gate did not finish in %d minutes; it is still running at run %s" % (args.timeout_minutes, run_id))


def dispatch_gate(args, branch):
    """Starts the project's own gate on a branch and waits for it. Returns the finished run."""
    started = time.time()
    api(
        args,
        "/repos/%s/actions/workflows/%s/dispatches" % (args.repo, args.workflow),
        method="POST",
        body={"ref": branch},
    )
    say("gate dispatched on %s" % branch)
    run_id = None
    for _ in range(30):
        time.sleep(5)
        run = latest_run(args, branch)
        if run and run.get("created_at"):
            created = run["created_at"]
            # The run has to be one this dispatch made, not an older one on the same branch.
            if created >= time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime(started - 5)):
                run_id = run["id"]
                break
    if run_id is None:
        die("the gate was dispatched but no run appeared on %s" % branch)
    return wait_for(args, branch, run_id, started)


def report(run, branch, request, commit, diffstat):
    green = run.get("conclusion") == "success"
    return {
        "branch": branch,
        "commit": commit,
        "request": request,
        "gate": {
            "run_id": run.get("id"),
            "url": run.get("html_url"),
            "conclusion": run.get("conclusion"),
            "green": green,
        },
        "diffstat": diffstat,
        "next": "he reads the diff; nothing merges until he says yes and `merge` is given that yes",
    }


def cmd_propose(args):
    base = args.base
    branch = args.branch or ("selfdev/" + re.sub(r"[^a-z0-9]+", "-", (args.request or "change").lower())[:40].strip("-"))
    git("fetch", "origin", base)
    existing = git("branch", "--list", branch)
    if existing:
        die("branch %s already exists; pick another name or delete it first" % branch)
    git("checkout", "-b", branch, "origin/" + base)
    if args.patch:
        applied = subprocess.run(["git", "apply", "--index", args.patch], capture_output=True, text=True)
        if applied.returncode != 0:
            die("the patch does not apply: " + (applied.stderr or "").strip()[:400])
    staged = git("diff", "--cached", "--name-only")
    if not staged:
        die("nothing to propose: the patch changed no file")
    message = args.message or ("selfdev: " + (args.request or "a change to the app"))
    git("-c", "user.name=Nora selfdev", "-c", "user.email=agent@instinct", "commit", "-q", "-m", message)
    commit = git("rev-parse", "HEAD")
    say("committed %s on %s" % (commit[:10], branch))
    say("  files: " + ", ".join(staged.split("\n")))
    push = subprocess.run(["git", "push", "-q", "origin", branch], capture_output=True, text=True)
    if push.returncode != 0:
        die("push failed: " + (push.stderr or "").strip()[:400])
    run = dispatch_gate(args, branch)
    diffstat = git("diff", "--stat", "%s...%s" % (base, branch))
    outcome = report(run, branch, args.request, commit, diffstat)
    say("")
    say("gate: %s" % outcome["gate"]["conclusion"])
    say("run:  %s" % outcome["gate"]["url"])
    say("diff: " + diffstat.replace("\n", "\n      "))
    if args.report:
        with open(args.report, "w", encoding="utf-8") as handle:
            json.dump(outcome, handle, indent=2, ensure_ascii=False)
        say("report written to " + args.report)
    if not outcome["gate"]["green"]:
        say("the gate is not green: nothing here may merge, and the failure is in the run above")
        raise SystemExit(1)
    say("green. waiting for his word: selfdev.py merge --branch %s --approval <file>" % branch)


def cmd_gate(args):
    run = dispatch_gate(args, args.branch)
    say("gate: %s" % run.get("conclusion"))
    say("run:  %s" % run.get("html_url"))
    raise SystemExit(0 if run.get("conclusion") == "success" else 1)


def cmd_show(args):
    git("fetch", "origin", args.branch)
    say(git("diff", "--stat", "origin/%s...origin/%s" % (args.base, args.branch)))
    say("")
    say(git("diff", "origin/%s...origin/%s" % (args.base, args.branch)))
    run = latest_run(args, args.branch)
    if run:
        say("")
        say("gate on this branch: %s  %s" % (run.get("conclusion"), run.get("html_url")))


def changed_files(args, branch):
    """Every file the branch changes, straight from GitHub rather than from the working tree."""
    compare = api(
        args,
        "/repos/%s/compare/%s...%s" % (args.repo, args.base, urllib.parse.quote(branch)),
    )
    return [item.get("filename", "") for item in compare.get("files", [])]


def put_restore_point(args, branch):
    """main's commit right now, tagged on the remote, so an undo is one command and not a guess."""
    main_sha = api(args, "/repos/%s/commits/%s" % (args.repo, args.base)).get("sha", "")
    if not main_sha:
        die("could not read %s to make a restore point" % args.base)
    tag = restore_tag(branch)
    api(args, "/repos/%s/git/refs" % args.repo, method="POST",
        body={"ref": "refs/tags/" + tag, "sha": main_sha})
    return tag, main_sha


def gate_on(args, branch, sha):
    """The newest gate run on this exact commit."""
    runs = api(args, "/repos/%s/actions/runs?branch=%s&per_page=20" % (args.repo, urllib.parse.quote(branch)))
    for run in runs.get("workflow_runs", []):
        if run.get("head_sha") == sha:
            return run
    return None


def cmd_merge(args):
    if not os.path.isfile(args.approval):
        die("no approval file at %s: nothing merges without his word" % args.approval)
    with open(args.approval, "r", encoding="utf-8") as handle:
        word = handle.read()

    # The restore point comes first, before the guard, so a refusal can name a real one.
    tag, main_sha = put_restore_point(args, args.branch)
    say("restore point: %s -> %s" % (tag, main_sha[:10]))

    files = changed_files(args, args.branch)
    allowed, why = guard(files, word, tag, main_sha)
    if not allowed:
        say(why)
        raise SystemExit(3)

    head = api(args, "/repos/%s/commits/%s" % (args.repo, urllib.parse.quote(args.branch)))
    sha = head.get("sha", "")
    green = gate_on(args, args.branch, sha)
    if green is None:
        die("no gate run found on %s at %s: the gate has to run before anything merges" % (args.branch, sha[:10]))
    if green.get("conclusion") != "success":
        die("the gate on %s is %s, not success: nothing merges" % (sha[:10], green.get("conclusion")))

    git("fetch", "origin", args.base)
    git("checkout", args.base)
    git("reset", "--hard", "origin/" + args.base)
    merged = subprocess.run(["git", "merge", "--squash", "origin/" + args.branch], capture_output=True, text=True)
    if merged.returncode != 0:
        die("the squash merge did not go through: " + (merged.stderr or "").strip()[:400])
    message = args.message or ("selfdev: " + args.branch)
    message += "\n\nrestore point: %s (%s)\ngate before merge: %s" % (tag, main_sha, green.get("id"))
    git("-c", "user.name=Nora selfdev", "-c", "user.email=agent@instinct", "commit", "-q", "-m", message)
    commit = git("rev-parse", "HEAD")
    push = subprocess.run(["git", "push", "-q", "origin", args.base], capture_output=True, text=True)
    if push.returncode != 0:
        die("push to %s failed: %s" % (args.base, (push.stderr or "").strip()[:400]))
    say("merged %s into %s as %s (gate before merge: %s)" % (args.branch, args.base, commit[:10], green.get("id")))

    # The self-check: the gate on the merged main. A red one is undone by the loop itself.
    run = None
    deadline = time.time() + args.timeout_minutes * 60
    while time.time() < deadline:
        time.sleep(args.poll_seconds)
        run = gate_on(args, args.base, commit)
        if run and run.get("status") == "completed":
            break
    if run is None or run.get("status") != "completed":
        say("SELF-CHECK: no finished gate run on %s for %s yet; it is %s" % (args.base, commit[:10], run and run.get("status")))
        say("run: %s" % (run or {}).get("html_url"))
        raise SystemExit(4)
    if after_merge(run.get("conclusion")) == "keep":
        say("self-check: the gate on the merged %s is green — %s" % (args.base, run.get("html_url")))
        return
    say("self-check: the gate on the merged %s is %s — undoing it" % (args.base, run.get("conclusion")))
    revert = subprocess.run(["git", "revert", "--no-edit", commit], capture_output=True, text=True)
    if revert.returncode != 0:
        say("the revert did not apply; main is left as it is and this needs him: " + (revert.stderr or "").strip()[:300])
        raise SystemExit(5)
    undo = subprocess.run(["git", "push", "-q", "origin", args.base], capture_output=True, text=True)
    if undo.returncode != 0:
        say("the revert commit was made but the push failed: " + (undo.stderr or "").strip()[:300])
        raise SystemExit(6)
    say("reverted %s on %s; %s is back to %s" % (commit[:10], args.base, args.base, main_sha[:10]))
    raise SystemExit(7)


def cmd_runs(args):
    runs = api(args, "/repos/%s/actions/runs?branch=%s&per_page=10" % (args.repo, urllib.parse.quote(args.branch)))
    for run in runs.get("workflow_runs", []):
        say("%s  %-10s %-10s %s" % (run.get("id"), run.get("status"), run.get("conclusion"), run.get("html_url")))


# --- the command line ---------------------------------------------------------------------------

def main():
    parser = argparse.ArgumentParser(description="Change the app through the gate, and stop at his word.")
    parser.add_argument("--repo", default=os.environ.get("GITHUB_REPO", DEFAULT_REPO))
    parser.add_argument("--workflow", default=os.environ.get("GATE_WORKFLOW", DEFAULT_GATE))
    parser.add_argument("--token-file")
    parser.add_argument("--base", default="main")
    parser.add_argument("--poll-seconds", type=int, default=15)
    parser.add_argument("--timeout-minutes", type=int, default=40)
    sub = parser.add_subparsers(dest="command", required=True)

    propose = sub.add_parser("propose", help="branch, commit, gate, show the diff")
    propose.add_argument("--request", default="")
    propose.add_argument("--patch")
    propose.add_argument("--branch")
    propose.add_argument("--message")
    propose.add_argument("--report")
    propose.set_defaults(func=cmd_propose)

    gate = sub.add_parser("gate", help="run the gate on a branch that already exists")
    gate.add_argument("--branch", required=True)
    gate.set_defaults(func=cmd_gate)

    show = sub.add_parser("show", help="the diff and the gate of a branch")
    show.add_argument("--branch", required=True)
    show.set_defaults(func=cmd_show)

    merge = sub.add_parser("merge", help="merge into main, only with his yes and a green gate")
    merge.add_argument("--branch", required=True)
    merge.add_argument("--approval", required=True)
    merge.add_argument("--message")
    merge.set_defaults(func=cmd_merge)

    runs = sub.add_parser("runs", help="the last gate runs on a branch")
    runs.add_argument("--branch", default="main")
    runs.set_defaults(func=cmd_runs)

    args = parser.parse_args()
    args.func(args)


if __name__ == "__main__":
    main()
