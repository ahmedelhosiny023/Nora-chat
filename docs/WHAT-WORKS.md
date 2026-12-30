# What works today, and how each one is checked

His rule, 30 Dec: «أهم حاجة مع أي خطوة إنك تصلّح - خلي بالك متكسرش حاجة قديمة». So this is the
list of things a change could break, each with the check that proves it still works. Run it
before a change lands and again after it. A change that fixes one line and breaks another does
not land, and the item it broke is named to the parent.

**Nothing is removed without being named first**: a file, a model, a screen, a feature, a
dependency - what it did and what replaces it. That rule exists because the voice model was
dropped and nobody noticed until he did.

## On the worker (live, with his token, curl)

| # | What must work | How it is checked |
|---|---|---|
| W1 | The worker answers at all | `GET /health` → `{"ok":true,...}` |
| W2 | Text sends | `POST /chat` with a fresh `request_id` → HTTP 200 and a real `reply` |
| W3 | His retry does not run twice | same `request_id` again → 200, identical body, under a second |
| W4 | Voice notes are received | `POST /chat` with `attachment.kind=voice` and a small mp3 → 200, `media.mode` set |
| W5 | She knows her own voice | ask «إيه الأصوات اللي عندك؟» → the answer names `lv_female`, `lv_male` and the Gemini list |
| W6 | She never invents a check | ask «افحصي ملف الصوت» → no claim of checking; with `self_facts` present she quotes them, without them she says she cannot tell |
| W7 | Media jobs still run | `POST /media/blob` then `/media/job` → a job id, then `status: done` with outputs |
| W8 | Bindings are intact | `GET /workers/scripts/nora-ai/settings` → `AI`, `DB`, `SESSIONS`, `RENDER`, the rate limits and the secrets, none missing |
| W9 | The Drive routes exist | a delete with a bogus id answers 400/404 from the route, not the worker's route-404 |

## In the app (the compile gate and its tests)

| # | What must work | How it is checked |
|---|---|---|
| A1 | It compiles and every test passes | the `compile-chat` run on the head commit, green |
| A2 | The voice model ships and is whole | `VoiceReadyTest` and `VoiceAskTest`: four assets at exactly 120,246,478 bytes in total |
| A3 | One list, nine voices, lv_female default | `VoiceCatalogTest`, and the settings picker reads `VoiceSettings` |
| A4 | A failed send retries, says why, and can be cleared | `NoraBrainBusyTest`, `SendFailureTest`, `BubbleTimeRowTest` |
| A5 | Every message carries the phone's own state | `SelfFacts` fields `voice_model`, `voice_selected`, `voice_engine`, filled from `VoiceModels.isReady`, `VoiceSettings.speaksWith()`, `voice.isReady` |
| A6 | Nothing still calls the removed download | `rg 'VOICE_URL\|VoiceModels.fetch\|partBytes'` over `app/src` → no hits |
| A7 | The stores still write the way they were swept to | the 49 writers in `docs/STATE.md`; a change that adds or removes one says so |

## The two-run discipline

1. Before: run the list against the current state and write the result down.
2. Land the change.
3. After: run the same list again. Any item that changed from working to broken stops the change,
   and the parent hears which item it was.

A run of the list is recorded with the time it ran and the commit or deploy it describes, so the
next person can tell a real regression from a stale reading.
