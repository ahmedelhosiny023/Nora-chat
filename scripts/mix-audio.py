#!/usr/bin/env python3
"""Mix the narration, the music bed and the sound effects into the rendered video.

Every level is a parameter that arrives with the request, not a value baked into
the render:
  music_gain_db   how loud the bed sits under the voice
  duck_db         how far the bed drops while the voice is speaking
  sfx[]           each effect with its own time and gain
  mute_music[]    windows where the bed goes silent

Spec shape (all under spec.audio, every field optional except voice_url):
  {"voice_url": "...", "voice_duration": 18,
   "music_url": "...", "music_gain_db": -11, "duck_db": -9,
   "sfx": [{"url": "...", "at": 1.2, "gain_db": -6}],
   "mute_music": [[0, 1.5]],
   "duration": 21, "limiter": true}

Usage:
  python3 scripts/mix-audio.py --spec spec.json --video out/video.mp4 --out out/video-mixed.mp4

Prints one JSON line at the end with the numbers it actually measured, so the
Action log carries the proof instead of a claim.
"""
import argparse
import json
import os
import subprocess
import sys
import urllib.request

WORK = "out/audio"


def run(cmd):
    r = subprocess.run(cmd, capture_output=True, text=True)
    if r.returncode != 0:
        raise RuntimeError(" ".join(cmd[:6]) + " -> " + (r.stderr or "")[-900:])
    return r


def fetch(src, name):
    """A URL or a local path becomes a local file."""
    if not src:
        return None
    if not str(src).startswith(("http://", "https://")):
        return src
    os.makedirs(WORK, exist_ok=True)
    ext = os.path.splitext(str(src).split("?")[0])[1] or ".bin"
    path = os.path.join(WORK, name + ext)
    req = urllib.request.Request(src, headers={"User-Agent": "nora-render"})
    with urllib.request.urlopen(req, timeout=120) as r, open(path, "wb") as f:
        f.write(r.read())
    return path


def duration_of(path):
    r = run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", path])
    return float((r.stdout or "0").strip() or 0)


def speech_windows(voice_path, dur):
    """Where the narration actually speaks, from silencedetect."""
    r = subprocess.run(["ffmpeg", "-hide_banner", "-nostats", "-i", voice_path,
                        "-af", "atrim=0:%s,silencedetect=noise=-32dB:d=0.30" % dur, "-f", "null", "-"],
                       capture_output=True, text=True)
    starts, ends = [], []
    for line in r.stderr.splitlines():
        if "silence_start:" in line:
            starts.append(float(line.split("silence_start:")[1].split()[0]))
        elif "silence_end:" in line:
            ends.append(float(line.split("silence_end:")[1].split()[0]))
    wins, cursor = [], 0.0
    for s0 in starts:
        if s0 > cursor + 0.05:
            wins.append([round(cursor, 3), round(min(s0, dur), 3)])
        if ends:
            cursor = ends.pop(0)
    if cursor < dur - 0.05:
        wins.append([round(cursor, 3), round(dur, 3)])
    return wins


def db_to_vol(db):
    return 10 ** (float(db) / 20.0)


def region_level(path, start, end):
    """Peak dBFS of one time region, so each part can be measured on its own."""
    r = subprocess.run(["ffmpeg", "-hide_banner", "-nostats", "-i", path,
                        "-af", "atrim=%s:%s,asetpts=N/SR/TB,volumedetect" % (start, end),
                        "-f", "null", "-"],
                       capture_output=True, text=True)
    peak = None
    for line in r.stderr.splitlines():
        if "max_volume:" in line:
            try:
                peak = float(line.split("max_volume:")[1].split()[0])
            except ValueError:
                pass
    return peak


def build(spec_audio, video, out_path):
    music_gain = db_to_vol(spec_audio.get("music_gain_db", -11.0))
    duck_db = float(spec_audio.get("duck_db", -9.0))
    duck_factor = db_to_vol(duck_db)
    limiter = spec_audio.get("limiter", True)

    voice = fetch(spec_audio.get("voice_url") or spec_audio.get("voice"), "voice")
    if not voice:
        raise RuntimeError("no voice_url")
    music = fetch(spec_audio.get("music_url") or spec_audio.get("music"), "music")
    dur = float(spec_audio.get("duration") or duration_of(video))
    vdur = float(spec_audio.get("voice_duration") or min(duration_of(voice), dur))

    parts, inputs = [], ["-i", video, "-i", voice]
    parts.append("[1:a]atrim=0:%s,asetpts=N/SR/TB,"
                 "aformat=sample_fmts=fltp:sample_rates=48000:channel_layouts=stereo,volume=1.0,apad[voice]" % vdur)
    label = "voice"
    if music:
        inputs += ["-i", music]
        mute_filter = ""
        for w in spec_audio.get("mute_music") or []:
            mute_filter += ",volume=0:enable='between(t,%s,%s)'" % (w[0], w[1])
        duck_filter = ""
        for w in speech_windows(voice, vdur):
            duck_filter += ",volume=%s:enable='between(t,%s,%s)'" % (duck_factor, w[0], w[1])
        parts.append("[2:a]atrim=0:%s,asetpts=N/SR/TB,"
                     "aformat=sample_fmts=fltp:sample_rates=48000:channel_layouts=stereo,volume=%s%s%s[bed]"
                     % (dur, music_gain, mute_filter, duck_filter))
        parts.append("[bed][voice]amix=inputs=2:duration=longest:normalize=0[mix1]")
        label = "mix1"
    n = len(inputs) // 2
    for i, fx in enumerate(spec_audio.get("sfx") or []):
        f = fetch(fx.get("url") or fx.get("file"), "sfx%d" % i)
        if not f:
            continue
        inputs += ["-i", f]
        at_ms = int(float(fx.get("at", 0)) * 1000)
        gain = db_to_vol(fx.get("gain_db", -3.0))
        parts.append("[%d:a]adelay=%d|%d,aformat=sample_fmts=fltp:sample_rates=48000:channel_layouts=stereo,volume=%s[fx%d]"
                     % (n, at_ms, at_ms, gain, i))
        newlab = "mix%d" % (i + 2)
        parts.append("[%s][fx%d]amix=inputs=2:duration=longest:normalize=0[%s]" % (label, i, newlab))
        label = newlab
        n += 1
    if limiter:
        parts.append("[%s]alimiter=limit=0.95:level=false[aout]" % label)
    else:
        parts.append("[%s]anull[aout]" % label)

    cmd = ["ffmpeg", "-y", "-hide_banner", "-loglevel", "error"] + inputs + [
        "-filter_complex", ";".join(parts),
        "-map", "0:v", "-map", "[aout]",
        "-c:v", "copy", "-c:a", "aac", "-b:a", "192k",
        "-t", str(dur), out_path,
    ]
    run(cmd)
    return {"voice": voice, "music": music, "duration": dur, "voice_duration": vdur,
            "speech_windows": speech_windows(voice, vdur)}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--spec", required=True)
    ap.add_argument("--video", required=True)
    ap.add_argument("--out", required=True)
    a = ap.parse_args()
    spec = json.load(open(a.spec, encoding="utf-8"))
    audio = spec.get("audio") or {}
    if not (audio.get("voice_url") or audio.get("voice")):
        # nothing asked for audio: the render is delivered as it came out
        run(["ffmpeg", "-y", "-hide_banner", "-loglevel", "error", "-i", a.video, "-c", "copy", a.out])
        print(json.dumps({"mixed": False, "reason": "spec.audio has no voice_url", "out": a.out}))
        return
    info = build(audio, a.video, a.out)
    report = {
        "mixed": True,
        "out": a.out,
        "duration": round(info["duration"], 3),
        "voice_duration": round(info["voice_duration"], 3),
        "music_gain_db": audio.get("music_gain_db", -11.0),
        "duck_db": audio.get("duck_db", -9.0),
        "speech_windows": info["speech_windows"],
        "limiter": audio.get("limiter", True),
    }
    if info["speech_windows"]:
        w = info["speech_windows"][0]
        report["voice_region_peak_db"] = region_level(a.out, w[0], w[1])
    if info["music"]:
        report["music_region_peak_db"] = region_level(a.out, max(0.0, info["voice_duration"] - 0.2),
                                                     min(info["duration"], info["voice_duration"] + 1.5))
    print(json.dumps(report))


if __name__ == "__main__":
    try:
        main()
    except Exception as e:
        print(json.dumps({"mixed": False, "error": str(e)[:900]}))
        sys.exit(1)
