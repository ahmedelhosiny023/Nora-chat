# nora-render

Motion graphics renderer for Nora AI. Give it a scene spec, get back a 1080x1920 MP4.

- Engine: Remotion 4 (free licence for an individual, personal or commercial use).
- Fonts: Noto Kufi Arabic and Reem Kufi (Google Fonts, OFL).
- Sound effects: Mixkit (Mixkit Sound Effects Free License: free for commercial use, no attribution, no redistribution on its own). The workflow downloads them at render time; they are never committed here.
- Arabic/Latin bidi is handled in `src/Bidi.tsx`: every Latin or digit run is wrapped in an LTR isolate so "1080x1920" and "30fps" keep their order inside an Arabic line.

## Spec

```json
{
  "fps": 30,
  "transition": "slide",
  "sfx": true,
  "scenes": [
    {"type": "title", "title": "حكاية مكان", "subtitle": "حركة بالكود", "duration": 75},
    {"type": "image", "image": "https://…/photo.jpg", "caption": "صور + حركة", "duration": 75},
    {"type": "quote", "text": "وَقُل رَّبِّ زِدْنِي عِلْمًا", "source": "سورة طه", "duration": 75},
    {"type": "end", "badge": "نورا", "title": "موشن جرافيك من الكود", "subtitle": "1080×1920 · 30fps", "duration": 75}
  ]
}
```

Scene types: `title`, `image`, `quote`, `end`. `duration` is in frames (default 75). `transition` is `slide`, `wipe` or `fade`.

## Trigger from the app

`POST /repos/ahmedelhosiny023/nora-render/dispatches` with event type `render` and
`client_payload: {spec: <spec>, job_id: "<id>"}`. The workflow renders the video and
publishes it to a private release tagged `render-<job_id>`. Read it back with
`GET /repos/ahmedelhosiny023/nora-render/releases/tags/render-<job_id>`.

Nothing is published publicly: the repo is private, the artifacts and releases are private.

## Local render

```
npm install
node scripts/fetch-assets.mjs
npx remotion render src/index.ts NoraReel out/video.mp4 --props=spec.sample.json
```

## The app endpoint

`worker/nora-render-worker.js` is deployed as the Cloudflare Worker `nora-render`
(https://nora-render.noraassistant90.workers.dev). It holds the GitHub token as a secret and
takes the app key, so the phone never sees a GitHub credential.

```
POST /render?key=<app key>     body: {"spec": {...}, "job_id": "abc"}   -> {"job_id":"abc","status":"queued"}
GET  /render/<job_id>?key=...  -> {"status":"rendering"}  or  video/mp4 bytes
GET  /health?key=...           -> {"ok":true,"repo":"..."}
```

Worker secrets: `GITHUB_TOKEN`, `NORA_RENDER_KEY`. Worker var: `REPO`.
Deploy: `curl -X PUT .../accounts/<account>/workers/scripts/nora-render -F metadata=@meta.json -F worker.js=@worker/nora-render-worker.js`.
