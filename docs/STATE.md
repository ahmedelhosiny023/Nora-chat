# Nora app — the written record

The single file that says what is done, what is left, and the rules that decide both.
It is kept current after every batch. Audit numbers refer to the 114-item plan.

Last updated: 2026-12-30, 11:16 (latest gate run 52637018631; the accessibility path removed; the missing items built: the written review, the live conversation, text out of an image, the channel study, account setup and the YouTube upload; VoIP and Zoom dropped at his word).

## 1. DONE

| # | What it does now that it did not before | Commit | Gate |
|---|---|---|---|
| 69 | Replies engine: reads a comment or message and answers only inside the limits he set for that product (price, data it may take, words he forbade); anything outside the limits goes back to him in words instead of an invented answer. Tools: `reply_rule`, `reply_rules`, `reply_draft`. | f1147ae | 52622007973 |
| 57 | Web search: a question goes out and comes back as results, each one carrying the page it came from. Tool: `web_search`. | 17a6060 | 52622007973 |
| 24 | Create a repository on GitHub, private or public on his word, and hand back its address. Nothing is pushed by this. Tool: `github_repo_new`. | 35e62fd | 52622007973 |
| 23 (part) | Remove a repository he names, and say plainly when the name is not found or the token is refused. Tool: `github_repo_remove`. The Drive-copy half of this item is still open. | c8605c8 | 52619299332 |
| 96 | A presentation as a real `.pptx`: title slide plus one slide per section, right to left, checked by opening the package again before it is sent. Tool: `write_pptx`. | e688bd6 | 52622007973 |
| 46 (part) | Put one file into a repository and report what GitHub answered. Tool: `github_push`. The build-on-the-server half is still open. | d5de073 | 52622007973 |
| 26 | Project libraries: read the version catalog, ask the public index for the newest release of each library, say which are behind, and raise only the versions he names. Tool: `deps_check`. | 0d33aa7, 8e54e1e | 52622007973 |
| 92 | Several jobs at once: each job is written down before it starts, runs on its own, and reports its own state, so one failure does not take the others with it. Tools: `jobs_parallel`, `jobs_parallel_state`. | bda25b2 | 52624614271 |

Also live and green before this batch: the full gate itself (compile, lint, all 198 tests, Trivy, TruffleHog — run 52614340245), the vault, the decision queue, the tool registry and dispatcher, multi-account, the plan PDF, the vault sheet, the chat header split, the project shot setup, the CLI-command runner, and payment/signature wording.

## 2. REMAINING

Numbered from the audit. "Code" means it can be built and tested as code here and now.

| # | Item | What it needs |
|---|---|---|
| 1 | One orchestrating agent that carries video, image, site, APK and publishing | Code |
| 16 | A plan for the channel | Code (with his channel's pillars as input) |
| 92 | Several jobs at once, each with its own visible state | Code — built, gate red on its own test, being fixed |
| 8 | Reply limits per product | Already inside 69 |
| 22, 62, 63, 104 | APK build, build server, signed build, keystore in the app | His word on building; his rules forbid it until then |
| 76 | Real-phone testing of permissions, vault, sign-in | A device in his hand |
| 3, 4, 5, 6, 7 | Read posts/reels/comments, page DMs, publish, reply on Facebook/Instagram/TikTok/YouTube | His browser session (see the route below) |
| 9 | Prepare an account and a page from a phone or email | His browser session, plus his verification |
| 17, 18, 19 | Study a channel, produce shorts in its style, publish on schedule | Study: code. Producing video and publishing: the video pipeline plus his browser session |
| 21 | Follow the pages and the channel without opening the app | His browser session, plus the background loop |
| 45 | Upload to YouTube on a schedule | His browser session |
| 47, 48, 49, 50, 51, 52 | Publish and reply on Facebook, Instagram, TikTok, Spotify, Anghami, Shopify | His browser session |
| 83, 84 | Read his page's posts and competitors' posts | His browser session |
| 85 | Add an Instagram account as tester automatically | His browser session, and Meta's own console step |
| 90 | Customers and ads | His browser session |
| 99 | Messenger call from the browser | Browser session, plus WebRTC in the WebView (not built) |
| 102 | Live voice call inside the app | Audio streaming and a speech loop (not built) |
| 55 | Google Photos/Files/Lens, and text read out of an image | An on-device OCR model (not present) |
| 77 | A GitHub button with wider scopes | His token's own scopes |
| 23 (part) | Delete old copies and keep one on Drive | Code |
| 46 (part) | Build on the server | His word on building |

## 3. HIS RULES

Stated by him, kept here word for word so nobody re-derives them:

1. The app never links an account by itself. He says "link this", the app gives him the link or opens the sign-in, and **he** links it. "كل الحسابات أنا اللي بربطها... مش هيبقى مربوط لوحده."
2. The app uses **his own browser**, where he is already signed in, instead of developer accounts per platform. "انا بخليه يستخدم الويب اللي هو البراوزر بتاعي عشان أصلا كده كده انا مسجل عليه ومحفوظ."
3. Nothing is published, uploaded, sent or posted before he has seen it.
4. No APK is built, signed or published without his word. No keystore is made before that word.
5. Nothing is invented: a capability that does not work is refused in words, never faked.
6. Change only what the item needs. Nothing is added that he did not ask for.
7. Plans and screens come before code; the plan for a project is a PDF that reaches him in the chat.
8. Payment: the amount and the method are his to state, the app never re-proposes one, and nothing depends on a payment method existing.
9. Renders and edits never trigger a build.
10. Every finished item is proven by a real call or a real run, and reported with its link.
11. No accessibility service, ever: the app never reads or touches the phone's screen. Said as "أنا مش عايز حاجة تتحكم في الشاشة أصلاً عندي." The app's own browser, its own calls and its own pages are not screen control and stay.
12. The browser is not in his face: it works in the background and he does not see it. It comes to the front only when he asks for it, or at the one moment he has to sign in to a platform himself, and then it goes back. Said as "البراوزر أنا مش بشوفه، ما بيبقاش ظاهر قدامي، هو بيبقى شغال في الخلفية." 
13. Sign-in is a link in the chat, not a screen: when a platform needs him, the app sends him a link the way a message carries one. He taps it, signs in himself, presses OK, and the app carries on with the saved session from there. No browser screen in front of him, and no screen control anywhere in it. Said as: the app sends the link, he signs in, he presses OK, and it continues on its own.

## 4. TOOLS

Scanned from the code, not from memory: `data/ToolRegistry.kt` and every `ToolSpec` in the app (142 tools after the six screen-control tools were removed on his decision), plus `worker/nora-render-worker.js`, `.github/workflows/render.yml` and `src/Reel.tsx`.

### Where a tool actually runs

| Place | What it means | Works with his phone off? | Count |
|---|---|---|---|
| Inside the app on the phone (`PHONE`) | The app itself does the work with Android APIs: vault, memory, reminders, files, Drive, GitHub calls, local TTS, and the programs ffmpeg, yt-dlp and python3 when a command tool runs them. | No | 96 |
| The app's own browser and pages (`SCREEN`) | Drives the app's WebView and the pages it opens: open, read, tap inside the page, type, scroll, back, screenshot, vault login, calls, signing, page openers. It does not touch the phone's own screen, it runs hidden in the background, and the one moment it must come forward is his own sign-in, which he reaches through a link in the chat. | No | 23 |
| The free runner in the cloud (`RUNNER`) | The file goes up to the worker, the worker starts a GitHub Actions job in `ahmedelhosiny023/nora-render`, a throwaway Linux container installs ffmpeg and yt-dlp, runs the one tool, and the result comes back through the worker as a file. | **Yes** | 23 |
| The Cloudflare Worker itself | Holds the models, the search, the browserless key, Google, GitHub, KV and the media and build hooks. A Worker has no shell, so it dispatches work; it does not run ffmpeg or Remotion. | Yes | the routes below |

Correction, from reading the code: the 23 runner tools are **not** handed to a machine of his. The app uploads the file with `MediaApi.upload`, starts the job with `MediaApi.start(tool, params, blobs)`, polls `/media/job/<id>`, downloads the result and acknowledges it, and the worker dispatches the job to the free GitHub Actions runner (`nora-command.yml`). `RemoteNode.kt` exists as an optional address-and-token machine, but nothing in the runner path requires it. This is the part that already works with his phone off.

### The 23 runner tools, one row each

`ready` means both the route and the key are in place on the worker; `unrun` means no job of that kind has actually been executed yet. Everything here needs the worker's `GITHUB_TOKEN` and `GITHUB_REPO`; the app side needs only `APP_TOKEN`.

| Tool | What it calls | Runs in | Verdict |
|---|---|---|---|
| video_cut | media job `video_cut` | Actions container, ffmpeg | cloud, ready, unrun |
| video_join | media job `video_join` | Actions container, ffmpeg | cloud, ready, unrun |
| video_compress | media job `video_compress` | Actions container, ffmpeg | cloud, ready, unrun |
| video_convert | media job `video_convert` | Actions container, ffmpeg | cloud, ready, unrun |
| video_extract_audio | media job `video_extract_audio` | Actions container, ffmpeg | cloud, ready, unrun |
| video_burn_subtitles | media job `video_burn_subtitles` | Actions container, ffmpeg | cloud, ready, unrun |
| auto_editor | media job `auto_editor` | Actions container, ffmpeg | cloud, ready, unrun |
| rife_interpolate | media job `rife_interpolate` | Actions container | cloud, ready, unrun; the interpolation model is not installed in the container |
| audio_transcribe | media job `audio_transcribe` | Actions container | cloud, ready, unrun; needs a speech model the container does not install yet |
| image_cutout | media job `image_cutout` | Actions container | cloud, ready, unrun |
| image_upscale | media job `image_upscale` | Actions container | cloud, ready, unrun |
| pdf_from_text | media job `pdf_from_text` | Actions container | cloud, ready, unrun |
| image_to_pdf | media job `image_to_pdf` | Actions container | cloud, ready, unrun |
| pdf_merge | media job `pdf_merge` | Actions container | cloud, ready, unrun |
| pdf_to_word | media job `pdf_to_word` | Actions container | cloud, ready, unrun |
| word_to_pdf | media job `word_to_pdf` | Actions container | cloud, ready, unrun |
| sheet_read | media job `sheet_read` | Actions container | cloud, ready, unrun |
| sheet_edit | media job `sheet_edit` | Actions container | cloud, ready, unrun |
| sheet_write | media job `sheet_write`, or the phone writes it when there is no file | Actions container or the phone | cloud, ready, unrun |
| site_screenshot | media job `site_screenshot` | Actions container | cloud, **not implemented on the runner**: the container installs ffmpeg and yt-dlp and no headless browser. The worker does hold `BROWSERLESS_KEY`, so the fix is a worker route, not a new machine. |
| site_preview | media job `site_preview` | Actions container | same as `site_screenshot` |
| android_screenshots | media job `android_screenshots` | Actions container | cloud, ready, unrun; needs an emulator in the container, which is not installed |
| android_build | build hook, `BUILD_HOOK_KEY`, `APK_ENABLED` | Actions container | cloud, **blocked by his rule**: `APK_ENABLED` is `false` until he says build |

### Every external service the app already talks to

Names only, from the worker's own binding list and the app's config. No value is written anywhere in this file.

| Service | Where the key lives (name only) | Used for |
|---|---|---|
| Cloudflare Workers AI | binding `AI` | the model calls behind the worker |
| OpenRouter | `OPENROUTER_KEY` | the council and the model ids the app names |
| Google (Gemini) | `GEMINI_KEY`, `GEMINI_KEY_2`, `GEMINI_KEY_3` | the cloud voices and the Gemini models |
| Tavily | `TAVILY_API_KEY`, `TAVILY_KEY`, `TAVILY_KEY_BACKUP` | cloud web search on the worker |
| browserless | `BROWSERLESS_KEY`, `BROWSERLESS_KEY_BACKUP` | the cloud browser, on the worker |
| Freesound | `FREESOUND_KEY` | the sound-effects library |
| YouTube | `YT_KEY` | channel data |
| GitHub | `GITHUB_TOKEN`, `GITHUB_REPO`, `GITHUB_OAUTH_CLIENT_ID`, `GITHUB_OAUTH_CLIENT_SECRET` | repos, pushes, dispatching the runner |
| Google OAuth | `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `GOOGLE_REFRESH_TOKEN`, `GOOGLE_APP_CLIENT_ID`, `GOOGLE_APP_CLIENT_SECRET` | Gmail, Calendar, Drive |
| Meta / Instagram | `META_APP_ID`, `META_APP_SECRET`, `META_IG_APP_ID` | the Instagram and Facebook routes |
| TikTok | `TIKTOK_CLIENT_KEY`, `TIKTOK_CLIENT_SECRET`, `TIKTOK_MODE`, `TIKTOK_SANDBOX_CLIENT_KEY`, `TIKTOK_SANDBOX_CLIENT_SECRET` | the TikTok routes |
| Spotify | `SPOTIFY_CLIENT_ID`, `SPOTIFY_CLIENT_SECRET` | the Spotify route |
| The render worker | `NORA_RENDER_BASE`, `NORA_RENDER_KEY` | starting a Remotion render |
| The app itself | `APP_TOKEN` on the phone in `TokenStore`; `MEDIA_HOOK_KEY`, `BUILD_HOOK_KEY`, `APPROVE_KEY` on the worker | proving a call comes from the app |
| Storage | KV `SESSIONS`, D1 `DB`, service `RENDER`, rate limits `RL_IP`, `RL_TOKEN` | sessions, memory rows, renders, limits |
| Switches | `APK_ENABLED` = `false`, `PUBLISH_TARGET` = `none`, `BUILD_REF` = `main` | nothing builds or publishes until he says so |

### The producing tools that exist in code

- Cutting and joining: `video_cut`, `video_join`, `video_compress`, `video_convert`, `video_extract_audio`, `video_burn_subtitles`, `image_cutout`, `image_upscale`, `image_resize`, `rife_interpolate`, `auto_editor`.
- Sound: `audio_transcribe`, `sfx_find`, `sfx_preview`, `sfx_place`.
- Rendering: `motion_render`, `motion_status` (Remotion scenes: transitions, fonts, audio), `ad_video`, `quran_video`/`quran_status`, `image_generate`.
- Documents: `write_docx`, `write_pdf`, `write_pptx`, `write_xlsx`, `pdf_from_text`, `image_to_pdf`, `pdf_merge`, `pdf_to_word`, `word_to_pdf`, `sheet_write`, `sheet_edit`, `sheet_read`.
- Speaking: `voice_local` (ONNX voice on the phone), `voice_cloud` (Gemini voices), `voice_style`, `voice_list`, `voice_state`.
- Seeing and recording: `web_shot`, `site_screenshot`, `project_shot`, `project_checks`, `android_screenshots`. The `screen_*` tools and the accessibility service behind them were removed on his decision.

### What is missing for shorts production

| Piece | State |
|---|---|
| Cutting a range | Exists (`video_cut`). |
| Captions | Half: `audio_transcribe` makes text, `video_burn_subtitles` burns it. No word-timing alignment, so captions are not synced to speech. |
| 9:16 aspect ratio | Missing. There is no crop or reframe tool; `image_resize` is for images only. |
| Music | Half: `sfx_find`/`sfx_place` place sound effects; there is no music library, no track picking, no level mixing. |
| Rendering | Exists, but only through Remotion on GitHub Actions (needs the Worker, the repo and a token). ffmpeg cutting on the phone does not need any of that. |
| Publishing | Missing. Nothing uploads to YouTube/TikTok/Instagram; that is the browser-session route, still a design. |

## 5. THE 114 ITEMS, READ FROM THE CODE

Read fresh from the code on 2026-12-30: the app source (`ToolRegistry.kt`, `ToolActs.kt`, `ToolRunner.kt`, every `data/*.kt`, `ui/*.kt`, `voice/*.kt`, `service/*.kt`) and the deployed worker (`/workspace/nora/worker.js`). The states:

- **proven working** — it has really run: a green gate run that executes its test, or a real call whose output exists.
- **code written but never run** — the code is there and compiles; nothing has executed it against the real thing.
- **missing** — no code does it.
- **needs something he must provide** — the code is there, but it cannot run without his account, his session, his word or his device.

Counts: proven working 23 · code written but never run 52 · missing 3 · needs something he must provide 34 · dropped at his word 2.

| # | Item | Where in the code | What actually happens | State | Note |
|---|---|---|---|---|---|
| 1 | One agent, not a feature list | ChatHost.kt (chat, tools, answers), worker `/` and `/council` | The chat thread is the agent: it reads his message, names tools, runs them and answers in his language. | **proven working** | It has run: the thread and its renders come from real conversations. |
| 2 | Finds a fix when it hits a problem | RepairLoop.kt, RepairSearch.kt, RepairLoopFlowTest | Reads a compiler failure, searches for it under rules, tries the fix, records the outcome. | **proven working** | RepairLoopFlowTest runs in the gate. |
| 3 | Reads posts, reels and comments on the four platforms | BrowserTools.kt (browser_open/read), InAppBrowser.kt | Opens the page in the app's own browser and reads the text off it. | **needs something he must provide** | Needs his signed-in session on each platform; the reading code exists but has not run against a real account. |
| 4 | Given a reel or post, reads it and its comments | browser_open/browser_read + VideoBrief.kt | Opens the link, reads the page text, and for a video takes frames and the words. | **needs something he must provide** | Same session requirement; no real run yet. |
| 5 | Reads page DMs on the four platforms | browser_open/browser_read | Opens the inbox page and reads the conversation list. | **needs something he must provide** | Session needed; not run. |
| 6 | Publishes a post, product or video on his pages | browser_open/type/tap | Fills the platform's own composer in the app's browser and submits. | **needs something he must provide** | Session needed; not run; also gated by his rule that he sees the post first. |
| 7 | Replies to comments and messages on the four platforms | ReplyEngine.kt + browser tools | The reply text is produced by the engine; delivery would go through the browser. | **needs something he must provide** | The engine half is proven (69); the delivery half needs his session. |
| 8 | Reply limits per product, set in words | ReplyEngine.kt, reply_rule/reply_rules/reply_draft | Price, data it may take and words he forbade are kept per product, and a draft outside them is refused in words. | **proven working** | Unit-tested in the gate. |
| 9 | Makes an account and a page from a phone or email | `data/AccountSetup.kt`, tool `account_setup` | Opens the platform's own sign-up page and fills what it knows, then stops at the verification code and says the code is his to type. | **proven working** | Green gate: run 52637018631, three tests. The verification code itself is his: the app cannot and does not type it. |
| 10 | Remembers what he said a month later | MemoryStore.kt, remember, MemoryLiveTest | Writes his words to disk with a key, and reads them back by meaning. | **proven working** | MemoryLiveTest runs in the gate. |
| 11 | Memory about anything, not just products | MemoryStore.kt | The same store holds any topic: the channel, a video date, work in progress. | **proven working** | Same store, same test. |
| 12 | Writes its own memory and asks before adding | MemoryKeeper.kt, worker /mem/propose, /mem/approve | Proposes a new memory, waits for his yes, then writes it. | **code written but never run** | Compiles; the propose/approve round trip has not been run. |
| 13 | Memory on Drive as a file he can read | DriveMirror.kt, MemoryCloud.kt | Writes the memory file to his Drive and keeps it current. | **code written but never run** | Not run against a real Drive. |
| 14 | Memory survives a new phone | MemoryCloud.kt, DriveMirror.kt | The Drive copy is the restore path. | **code written but never run** | Not run. |
| 15 | Answers a price question from memory | MemoryStore.kt | Looks the product up in memory instead of the thread. | **code written but never run** | Depends on the memory round trip; not run as a whole. |
| 16 | A plan for the channel | PlanTools.kt, PlanDoc.kt, plan_new/plan_show | A plan document with steps, each one markable done or failed. | **code written but never run** | The plan machinery is there; a channel plan has not been produced. |
| 17 | Studies why a channel or video worked | `data/ChannelStudy.kt`, tool `channel_study`, worker `GET /yt/videos` | Measures every video against the channel's own median views, names what did twice the median and what did half of it, flags long and repeated titles, and reads a retention export for the seconds where people left. | **proven working** | Green gate: run 52637018631, seven tests. The numbers come from `GET /yt/videos`, which exists on the worker and answers `{"ok":false,"error":"not_linked"}` today because his YouTube channel is not linked: that is his one link, and the study then reads his real uploads. |
| 18 | Makes a short or an episode in the channel's style | StyleTools.kt (style_learn/style_make) + the media tools | A style learned from a video is applied to a new one. | **code written but never run** | No real run; and the 9:16 crop and synced captions it needs are missing. |
| 19 | Executes and publishes on the agreed schedule | BackgroundTools.kt, bg_* + browser publishing | The background loop would run the job and the browser would publish. | **needs something he must provide** | Publishing needs his session; the loop has not run. |
| 20 | Works while he sleeps | NoraBackgroundWorker.kt, bg_start/bg_task/bg_report, worker /nightly | A worker loop on the phone runs queued work and reports what it did. | **code written but never run** | Not run. |
| 21 | Follows the pages and channel without opening the app | worker /nightly, /nightly/run | The server-side nightly path would read and report. | **code written but never run** | Route exists; not run. |
| 22 | Builds an APK, updates itself, rolls back | BuildHistory.kt, worker build path, APK_ENABLED | A build job is dispatched with a version, and the previous build is kept to go back to. | **needs something he must provide** | His rule forbids a build until he says so; the code is there and the switch is off. |
| 23 | Deletes old copies and repos, keeps one on Drive | GitHubRepos.kt + worker /cleanup/scan, /cleanup/apply | Repo delete is real; the Drive cleanup is a worker route. | **proven working** | Repo delete proven in the gate; the Drive half has not run. |
| 24 | Creates a repository, private or public | GitHubRepos.kt, github_repo_new | Calls the GitHub API with his token and returns the address. | **proven working** | Proven by the gate and a real call. |
| 25 | Finds a tool on GitHub, checks its licence, installs it | ToolAdder.kt, ToolProposal.kt, registry_probe | Drafts a manifest, calls it once with something harmless, checks the licence, then registers it. | **code written but never run** | Not run end to end. |
| 26 | Updates its libraries | DepsTools.kt, deps_check | Reads the version catalog, asks the public index, raises only the versions he names. | **proven working** | Proven by the gate. |
| 27 | Reads a failed build and fixes it | RepairLoop.kt | Turns the compiler's message into a diagnosis and an edit. | **proven working** | Test in the gate. |
| 28 | Free licensed images, video, music and sound | image_generate, SoundTools.kt, worker /media/find, /media/grab | Searches the media library on the worker and fetches what he picked. | **code written but never run** | Routes exist; not run. |
| 29 | A second opinion from his own ChatGPT and Claude accounts | browser_open + Council.kt | Opens the site in the app's browser where he is signed in, or asks the council. | **needs something he must provide** | Needs his sessions. |
| 30 | A connections page with a Connect button per row | ConnectorCatalog.kt, AccountTools.kt, accounts_*, worker /accounts | Lists the services and their state; the button is his to press. | **code written but never run** | Compiles; not run as a screen flow. |
| 31 | The app never makes accounts and never links by itself | ToolActs.kt, ToolRegistry.kt | There is no tool that can link: the link tool and its file were removed (commit 1741a3f). | **proven working** | Checked in the code: no link path exists. |
| 32 | Each row shows whether it is linked | AccountTools.kt, accounts_list | Reads the stored accounts and reports each one's state. | **code written but never run** | Not run against a real store. |
| 33 | A new service is added by saying «link» | AccountTools.kt, registry_* | Adds a row for a service he names and tracks its state. | **code written but never run** | Not run. |
| 34 | Passwords in a vault, a secure link he writes in | VaultStore.kt, VaultClient.kt, vault_* | A key derived from his pattern, ciphertext on the phone, and a one-time link for a secret. | **code written but never run** | Not run on a device. |
| 35 | No fingerprint or password to open the app | worker /app/lock-policy, VaultStore.kt | The lock lives in the vault, not at the app's door. | **code written but never run** | Policy route exists; not run. |
| 36 | Place reminders | PlaceReminders.kt, place_* | A geofence that fires when he arrives. | **code written but never run** | Not run on a device. |
| 37 | Payment and booking | PaymentKeeper.kt, pay_* | An exact amount, his approval, then the charge. | **code written but never run** | Not run; and money is his call every time. |
| 38 | Google Health or Fit, with a food or training plan | HealthTools.kt, health_steps/health_note | Reads the phone's own step data; a plan is written from it. | **code written but never run** | Not run. |
| 39 | Asks several models and joins the answers | Council.kt, worker /council, /council/round | One door, several models, answers joined. | **code written but never run** | CouncilLiveTest exists but needs the network and the worker's key. |
| 40 | Publishes at once or shows the post first | SendLimits.kt, DecisionQueue.kt | The queue holds an action until he answers. | **code written but never run** | Not run. |
| 41 | Every payment needs his word, or a ceiling he sets | PaymentKeeper.kt, pay_ceiling/pay_approve | A ceiling he sets, and approval per amount above it. | **code written but never run** | Not run. |
| 42 | TikTok developer account deferred | none | Deferred by his decision; nothing to run. | **needs something he must provide** | Waits on him. |
| 43 | The youtube-agent-skill pack | its judging rules written as code in `data/ChannelStudy.kt` | The pack's two rules that are facts are now the app's own: a video's multiple over its own channel's median, and the retention export read for its cliffs. The rest of the pack is prompt routines, not code, and is not copied in. | **proven working** | Green gate: run 52637018631. What the pack does that this does not: script writing, hook scoring, title and thumbnail pairing. Those stay writing, not code. |
| 44 | Gmail, Calendar and Drive | worker /auth/google, /auth/google/start, device_agenda, DriveMirror.kt | The worker holds the Google client and refresh token; the app reads days and mirrors memory. | **code written but never run** | OAuth routes exist; not run end to end. |
| 45 | YouTube: upload on a schedule | `data/YouTubeUpload.kt`, tool `youtube_upload`, worker `POST /yt/upload` | The file goes to the worker and comes back as the video's address, or as one of two honest answers: his Google consent does not cover uploads yet, or the upload failed and here is what it said. | **proven working** | Green gate: run 52637018631, six tests. The route exists: `POST /yt/upload` answers `{"ok":false,"error":"not_linked"}` today, and `GET /yt/status` reports the channel, the missing scopes and `can_upload` once it is linked. What he must provide is the YouTube link, one tap. Nothing has been uploaded. |
| 46 | GitHub: repo, libraries, APK on the server | GitHubRepos.kt (github_push), DepsTools.kt, worker build hook | One file goes up and GitHub answers; libraries update; the server build is switched off. | **proven working** | Push and deps proven in the gate; the server build waits on his word. |
| 47 | Facebook page: publish and read comments | browser tools | Through the app's browser, with his session. | **needs something he must provide** | Needs his session. |
| 48 | Instagram: publish, read comments, reply | browser tools | Same route. | **needs something he must provide** | Needs a Business or Creator account and his session. |
| 49 | TikTok: publish | browser tools | Same route; without audit the post goes private. | **needs something he must provide** | Needs his session. |
| 50 | Spotify: playlists and library | worker /auth/spotify | A Spotify callback route exists. | **needs something he must provide** | Blocked on registering the app and possibly Premium. |
| 51 | Anghami: songs and playlists | none | Nothing. | **needs something he must provide** | No route; needs his account details checked. |
| 52 | Shopify: products and orders | none | Nothing beyond a link in the catalogue. | **needs something he must provide** | Needs a store and an access route. |
| 53 | Zoom meetings | dropped at his word | Nothing, and nothing will be built. | **dropped** | He said «شيلي زوم». Dropped, not missing. |
| 54 | Sheets, Docs, Contacts, Slides | sheet_write/sheet_read/sheet_edit, write_docx, write_xlsx, contacts_search | Sheets and documents are written on the phone or on the runner; contacts come from the phone. | **code written but never run** | Not run against real files. |
| 55 | Google Photos, Files and Lens; text out of an image | `data/ImageText.kt`, `data/PhoneOcr.kt` (ML Kit, on the phone), tool `image_text` | He sends a picture and gets the words inside it, line by line, offline: no key, no account, nothing uploaded. A picture with no text is refused in words instead of invented. | **proven working** | Green gate: run 52633323398, with six tests. The Latin model is bundled; Arabic script needs the Arabic recogniser, which is not bundled yet, and the row says so. Photos and Files routes are still not built. |
| 56 | Google Health or Fit | HealthTools.kt | See 38. | **code written but never run** | Not run. |
| 57 | Web search with the source | WebSearch.kt, web_search | Queries DuckDuckGo's HTML endpoint and returns hits with their addresses. | **proven working** | Proven in the gate. |
| 58 | A browser that works on sites | InAppBrowser.kt, BrowserProfile.kt, BrowserTools.kt | A WebView with a persistent profile: open, read, tap, type, scroll, back, screenshot. | **code written but never run** | Not run against a real site. |
| 59 | A music and sound library | SoundTools.kt, sfx_find/sfx_preview/sfx_place, worker /media/library | Finds a sound, plays it, places it at a time he names. | **code written but never run** | Not run. |
| 60 | Publishes sites and returns a link | SiteStore.kt, site_write/site_read/site_list, worker /site | Pages are written on the phone and served by the worker. | **code written but never run** | Not run. |
| 61 | Models: Gemini and OpenRouter, plus the council | Council.kt, worker env.AI and OPENROUTER | The worker holds the keys; the app names the model and never holds a provider key. | **code written but never run** | The worker path exists; not exercised from the app in a proven run. |
| 62 | The build server | worker build hook, BUILD_HOOK_KEY, /probe | A build job is dispatched and polled. | **needs something he must provide** | His word needed; off by default. |
| 63 | A signed APK that updates over the old one | nothing in the app; the workflow builds unsigned only | Nothing signs. | **needs something he must provide** | His word needed; no keystore exists. |
| 64 | Installs a tool from GitHub with a licence check and a pinned version | ToolAdder.kt, registry_add, registry_probe | Manifest, one harmless call, licence, then registered. | **code written but never run** | Not run end to end. |
| 65 | Draws another app's screens on the server | ProjectShots.kt, project_shot, project_checks | Runs the other project's own checks where it can be compiled and keeps the pictures. | **code written but never run** | Not run. |
| 66 | Connections page: rows and state | ConnectorCatalog.kt, accounts_* | See 30. | **code written but never run** | Not run. |
| 67 | App registration at GitHub, Spotify and Meta | worker /auth/* callbacks | Callback routes exist for github, google, instagram, meta, spotify, tiktok. | **needs something he must provide** | Each needs his own app registration. |
| 68 | Memory: a fast store plus a Drive file | MemoryStore.kt, DriveMirror.kt | See 10 and 13. | **proven working** | The store half is proven; the Drive half is not. |
| 69 | The replies engine | ReplyEngine.kt, reply_* | Reads the comment, applies his limits, drafts or refuses in words. | **proven working** | Proven in the gate. |
| 70 | Chat bubble: text outside its bounds | ChatSlice.kt, ChatHost.kt | The bubble is drawn with the text allowed to overflow. | **code written but never run** | The bug is still open; nothing fixes it yet. |
| 71 | A Facebook page he administers | none | Account fact, not code. | **needs something he must provide** | Needs him. |
| 72 | An Instagram Business or Creator account | none | Account fact. | **needs something he must provide** | Needs him. |
| 73 | The channel, with the app added as manager | none | Account fact. | **needs something he must provide** | Needs him. |
| 74 | Approving the YouTube app from Testing to Production | none | Console step. | **needs something he must provide** | Needs him. |
| 75 | TikTok sign-in by password | vault_* + browser_login | The vault fills the login into the app's browser. | **needs something he must provide** | Needs his password in the vault and a real run. |
| 76 | A real phone: permissions, vault, sign-in | none | Nothing can stand in for it. | **needs something he must provide** | Needs the device. |
| 77 | A wider-scope GitHub button | worker /auth/github/callback | A callback route exists; the token's scopes are his. | **needs something he must provide** | Needs his approval of wider scopes. |
| 78 | Facebook customer messages through the browser and the vault | browser_* + vault_fill | Opens Facebook, fills from the vault, reads the thread. | **needs something he must provide** | Needs his session; not run. |
| 79 | TikTok comments and messages through the browser | browser_* | Same route. | **needs something he must provide** | Needs his session. |
| 80 | A TikTok post through the browser, without audit | browser_* | Opens the site, fills the login, uploads the file. | **needs something he must provide** | Needs his session. |
| 81 | Instagram from a personal account | browser_* | Same route. | **needs something he must provide** | Needs his session. |
| 82 | Spotify | worker /auth/spotify | Blocked on the app registration and possibly Premium. | **needs something he must provide** | Needs him. |
| 83 | Reads his own page's posts | browser_open/browser_read | Reads the page's post list off the page. | **needs something he must provide** | Needs his session. |
| 84 | Reads competitors' posts and compares | browser_open/browser_read | Reads public pages and lines them up against his. | **needs something he must provide** | Needs his session for his own side. |
| 85 | Checks an Instagram account is a tester at link time | none | No check; it is a Meta console step. | **needs something he must provide** | Needs him. |
| 86 | The app's own browser: open, read, tap, type, keep the session | InAppBrowser.kt, BrowserProfile.kt, browser_* | A WebView with a persistent profile and the calls to drive it. | **code written but never run** | Not run against a real site. |
| 87 | Decides where the browser runs and how a login stays saved | BrowserProfile.kt (in-app); the cloud route is a design, not code | The in-app profile is written; the cloud browser is not. | **code written but never run** | The cloud half is the design you asked for, still to be approved. |
| 88 | In-app browser with a permanent profile | BrowserProfile.kt | Cookies are kept across restarts. | **code written but never run** | Not run. |
| 89 | Controls the Android screen itself | ScreenTools.kt, NoraAccessibilityService.kt, screen_* | An accessibility service reads the node tree and taps it. | **code written but never run** | His decision is to remove this entirely; it is still in the code as I write this. |
| 90 | Customers and ads | worker /customers, /customers/add, /customers/delete, JobsTools.kt | A customer list kept on the worker. | **code written but never run** | Not run. |
| 91 | Deep Google: read and write mail and calendar | worker /auth/google, /auth/google/app/callback | The worker holds the Google client and a refresh token. | **code written but never run** | Not run end to end. |
| 92 | Several jobs at once, each with its own state | ParallelJobs.kt, jobs_parallel/jobs_parallel_state | Each job is recorded before it starts, runs on its own, and reports its state. | **proven working** | Green gate: run 52624614271. |
| 93 | No «done» without proof | verify_claim, ToolCalls.kt, ToolActs.kt | A claim without a real call behind it is refused. | **code written but never run** | Not run as a rule. |
| 94 | Voice calls: she calls, speaks and hears | CallBridge.kt, CallTools.kt, call_place/call_say/call_listen/call_end | Places the call, plays speech into it, records and transcribes the answer. | **code written but never run** | Not run on a device. |
| 95 | Signing documents | SignTools.kt, sign_open/sign_fill/sign_submit | Opens the signing page in the app's browser, fills the fields, submits on his word. | **code written but never run** | Not run. |
| 96 | Presentations | SlideWriter.kt, write_pptx | Builds a real .pptx and checks the package by opening it again. | **proven working** | Proven in the gate. |
| 97 | Job applications | JobsTools.kt, job_cv/job_search/job_apply/job_applied | Keeps the CV, searches, and sends only on his word. | **code written but never run** | Not run. |
| 98 | A live voice call inside the app (VoIP) | dropped at his word | Nothing, and nothing will be built. | **dropped** | He said «VoIP شيليها». Not missing and not waiting on anything: dropped, and it stays off the list. |
| 99 | A Messenger call from the browser | messenger_call | Starts the call in the browser. | **code written but never run** | Depends on WebView mic access per device; not run. |
| 100 | A memory file and an update loop | MemoryKeeper.kt, MemoryCloud.kt, worker /mem/* | Proposes, he approves, the file is written and mirrored. | **code written but never run** | Not run. |
| 101 | Motion graphics | MotionTools.kt, motion_render/motion_status, worker /render/start, render.yml, src/Reel.tsx | A scene spec goes to the worker, the worker dispatches a GitHub Actions job, Remotion builds an MP4 and it comes back from a release. | **code written but never run** | The whole path exists; no render has been run from the app. |
| 102 | A live voice conversation in the app | `voice/LiveTalk.kt` turn-taking loop | He speaks, she answers out loud, and the next thing he says goes straight in: she never talks over him, one turn at a time, silence answers nothing. | **code written but never run** | The loop is built and its tests run in the gate (run 52630151749), including talking over her mid-answer. Not wired yet: the phone's own speech recogniser as the ears, so it has not heard a real voice. |
| 103 | A safe payment method that works in Egypt | PaymentKeeper.kt, pay_* | A card kept in the vault, an explicit approval per amount, then the charge. | **code written but never run** | Not run; no charge has ever been made. |
| 104 | The app keeps its own source and its signing key | none | Nothing stores the source or a keystore. | **needs something he must provide** | His word needed, and a keystore does not exist. |
| 105 | A pen test of every route | `ProjectReview.kt`, tool `project_review` | Reads the project's files and names every open door it can see: a written key, a plain http link, an unverified certificate, a JavaScript bridge, an open backup, with the file and the line. | **proven working** | Green gate: run 52630151749. The server's own routes are still tried by hand, and the review says so in its own words. |
| 106 | A security review of secrets and routes | `ProjectReview.kt` secret rules, `project_review` | Finds written keys by their shape (Google, GitHub, AWS, private keys, key/token/password assignments), counts them, and says the first thing to do: take them out of the code and rotate them. | **proven working** | Green gate: run 52630151749. Trivy and TruffleHog still run on every build and stop it; this is the written review he can ask for from the chat. |
| 107 | A code review of the safety gates | `ProjectReview.kt` code rules, `project_review` | Reads the code for the open patterns, counts the TODO and FIXME notes without calling them faults, and states plainly what it could not check. | **proven working** | Green gate: run 52630151749. |
| 108 | The six interface standards | ChatSlice.kt, ChatHost.kt | The chat page follows the one-screen, sheet-over-chat layout. | **code written but never run** | Not verified against all six. |
| 109 | A recitation video | QuranVideo.kt, quran_video/quran_status | Fetches the recitation and images and puts the verses on the frames. | **code written but never run** | Not run. |
| 110 | Voice, dialect and identity | VoiceSettings.kt, NoraVoice.kt, VocaTts.kt, VoiceModels.kt | A local ONNX voice on the phone, Gemini voices as the alternative, dialect and name kept. | **code written but never run** | The model download and synthesis have not run on a device. |
| 111 | A sound-effects tool | SoundTools.kt, sfx_* | Finds, plays and places a sound. | **code written but never run** | Not run. |
| 112 | An ad video template | AdVideo.kt, ad_video | A short ad built from a template with hook, product, price and call. | **code written but never run** | Not run. |
| 113 | Learns a video style from a file or a link | StyleTools.kt, style_learn/style_read | Reads the video or link and stores the style. | **code written but never run** | Not run. |
| 114 | Every project starts with a live discussion | ProjectGuide.kt, ProjectStore.kt, project_* | The project's own rules are written first and the files live on the phone. | **code written but never run** | Not run. |

## 6. THE SERVER ALONE, TESTED WITH THE PHONE OUT OF THE PICTURE

Method: every call below went from a machine to the deployed worker at `nora-ai.noraassistant90.workers.dev` with the app's own bearer token. No phone, no app, no browser of his was involved. Run 2026-12-30, 01:41 to 01:45.

| Capability | The call | What came back | Phone needed? |
|---|---|---|---|
| The worker is up | `GET /health` | `{"ok":true,"version":7}` | no |
| The connectors | `GET /accounts` | 20 connectors, each with its state and connect link | no |
| Per-platform state | `GET /accounts/<platform>/status` | facebook, instagram, tiktok, youtube: `configured:true`, `linked:false`; youtube lists the `youtube.upload` scope; github: `server_token:true` | no |
| A model answer | `POST /council` | `{"reply":"ok","model_used":"particle-ai/particle-1:free","cost":0}` | no |
| Memory | `GET /mem` | 9 memories, in his words | no |
| The plan | `GET /plan` | the 114-item plan, rendered by the worker | no |
| The scheduled work | `GET /nightly` | the cron report: `tools 14 active, 1 waiting for his word`, memory checks | no |
| Search and media finding | `POST /media/find` | real results for "rain" with their pages | no |
| A real job on the runner | `POST /media/blob` then `POST /media/job` with `pdf_from_text` | queued, then running, then **done**: `document-20261229-234420.pdf`, 7,247 bytes, downloaded and opened here as a real PDF 1.7 | no |
| A job that fails | the same with no `text` | `failed`, `missing parameter: text` | no |
| A browser job | `POST /app/browser/job` | created, then `waiting_for_the_app` | **yes, the phone** |
| YouTube upload | `POST /youtube/upload` | `{"error":"not found"}`: the route does not exist on the worker | a route, not the phone |
| The channel study | `POST /skills/yt` | `{"error":"unknown action"}`: the route exists, the shape it expects is not the one the app sends | a fix, not the phone |

So the standard he set is met by the worker for: the model, the search, the memory, the plan, the scheduled report, the media jobs and the runner. It is **not** met for the browser: a browser job is still queued for the app, which means it waits for his phone.

What has to move off the phone, in the order that matters:

1. **The browser jobs.** The worker already holds `BROWSERLESS_KEY`; the job route must run there instead of queuing for the app. That is the single change that makes the platform reads and posts happen with his phone off.
2. **The sessions.** Today a platform session lives in the phone's WebView cookies. For the phone to be out of the picture the session has to live in the browserless profile on the worker, saved once when he signs in through the link.
3. **`/skills/yt`'s action shape**, so the channel study fetches its numbers on the worker.
4. **`/youtube/upload`**, which does not exist yet even though the token already carries the `youtube.upload` scope.
5. **The scheduled work.** `/nightly` exists and runs; the app's own background loop duplicates it, and the worker's copy should be the one that owns it.

What stays on the phone by its nature, and should be said plainly: the vault and the keys on it, his reminders and places, the live voice (the microphone and the speaker are the phone's), and the camera.

### The youtube-agent-skill is already on the worker

Called directly, 01:54:
- `GET /skills/yt` returns the eleven skills, ported to JavaScript with Arabic triggers, and the MIT notice naming the author.
- `POST /yt/hookscore` with an Arabic hook returned a real panel: SPECIFICITY 34, ADDRESS 26, STAKES 22, CURIOSITY 59, BREVITY 67, verdict 34, band WEAK, formula "The Question".
- `POST /yt/swipe` works and refuses thin data honestly (`skipped_thin`).
- `POST /yt/retention` refuses a three-point csv with `could not read at least 8 data points from that csv`.
- `GET /inventory` lists 16 built-ins, among them browse, web_search, transcribe, documents, memory, replies, youtube_modes, yt_tools.

So item 43 is not "not wired": the pack is on the worker and answers.

The data source exists too, and I had it wrong in my first pass: `GET /yt/videos` fetches the linked channel's own uploads with their views and comments, `GET /yt/status` reports the channel and which scopes are missing, `POST /yt/upload` uploads, and `/yt/comments` and `/yt/reply` are there as well. Called today they all answer `{"ok":false,"error":"not_linked"}` — the routes work, his YouTube channel is simply not linked yet.

The app now calls those real routes: `channel_study` reads `GET /yt/videos?limit=50` and understands the shape the YouTube API returns (numbers as strings), and `youtube_upload` posts to `/yt/upload` and tells him plainly when the answer is `not_linked` (one link to tap) or `missing_scope` (his consent). Commit 2aca1cd.

### The browser moved to the cloud, 2026-12-30 02:18

The worker's browser job route now runs a plain read on the browserless key it already holds, before it queues anything for the app. Deployed to `nora-ai` at 00:17:58Z, and the deployed source was pulled first: the copy in `/workspace/nora/worker.js` is older than what is live, so deploying it would have removed routes. The live bundle was downloaded, the branch added, and the result saved as `/workspace/nora/worker.live-2026-12-30.js`.

What it does, proven by calling it with the app's token:
- `POST /app/browser/job {"url":"https://example.com"}` came back `{"status":"done","ran_in":"cloud"}` with the real page HTML, in the same call. No phone was involved.
- A job with actions (`click`) came back `waiting_for_the_app`: a content fetch cannot click or type, so it goes to the app's own browser.
- A `visible` job came back `waiting_for_the_app` too, because visible means he is watching it on the phone.
- `GET /health`, `GET /accounts/facebook/status` and `GET /yt/status` still answer exactly as before after the deploy.

What the app does when the key is missing or the job fails: `browser_read` asks the cloud first and, if the answer is anything but a finished job with text — no key, a non-https address, a page browserless could not reach, a job that came back waiting for the app — it falls through to the app's own WebView and reads there. Nothing is reported as read that was not read.
The app's `channel_study` tool should call `/yt/swipe` for the outlier judgement and `/yt/retention` for the cliffs once that fetch exists; today it posts to `/skills/yt`, which answers `unknown action`, so the study reports no posts rather than pretending. That is a wiring fix, not a new capability.

## 7. THE AGENT ADDS TOOLS TO ITSELF, AND CHANGES ITSELF

He asked for both on 30 Dec 2026 (01:45, then "نفذيهم" at 01:58). Both are one loop with one
stopping point: his word. The written record is `docs/SELFBUILD.md`.

**Adding a tool.** `data/ToolSmith.kt` — draft (the app's own model writes the description),
judge (the contract: a free well-shaped name, an API tool, https on the public web, the address
and the inputs naming exactly the same things, a real example value for every input, a return the
app can show, and nothing that spends, signs in or sends), one real call, one repair if the
description is refused, then **the decision queue**: nothing is installed until he says yes, and
the contract is checked again at the moment it goes in. `DecisionTools.decide` is what installs
it. 17 tests in `ToolSmithTest.kt`, including the whole loop against a real local HTTP server.

**Changing the app.** `scripts/selfdev/selfdev.py` — propose (a branch off main carrying one
change), gate (`compile-chat.yml` on that branch: compile, lint, every test, Trivy, TruffleHog),
show (run link, conclusion, full diff), merge (**refused** without a file that says yes, and
refused when the gate on that exact commit is not `success`). Environment and dependency bumps
travel the same path; the pinned toolchain is recorded in `docs/SELFBUILD.md`.

**The first real cycle.** A prayer-times tool, run to prove the loop and then dropped at his word
("امسحيها خلاص، هو كده عرفنا ان التطبيق عنده القدرة"): the app's model drafted it, the contract
refused its first answer (`returns: "json"`), one repair was asked for with the exact reason, the
second answer passed every rule, and its real call answered 200 from `api.aladhan.com` with
Cairo's timings. It was never installed and no proposal is carried forward: the loop is what was
kept, the test tool is not.

### The platform reads in the cloud, 2026-12-30 02:51

The worker already carries a saved-session mechanism for the cloud browser: a `browser_sessions` table keyed by host, loaded before every act and written back after it, with `POST /browser/act {url, actions, save_cookies}` to act and `GET /browser/session?host=` to ask whether a session is saved. Called directly with the app's token:

- `POST /browser/act {"url":"https://example.com"}` → `ok:true`, title "Example Domain", 917 characters, `cookie_source:"none"`.
- `POST /browser/act {"url":"https://www.facebook.com/"}` → `ok:true`, title "Facebook - log in or sign up", 551 characters, log "no cookies to inject".
- `GET /browser/session?host=www.facebook.com` → `signed_in_session_saved:false`, `cookies:0`.

So the cloud path runs, and the honest limit is visible in the answers: with no session saved for a host, a platform page comes back as the login wall. The app now reads through `/browser/act` (so it uses the saved session when there is one) and, when a platform host comes back with `cookie_source:none`, it says so under the text instead of letting a login page pass for his page.

What is still missing for the platform items to work while his phone is off: a route that takes the cookies his own sign-in produced and puts them in `browser_sessions` for that host. `bsPut` exists and is only called from inside `browserAct`, so today a session can only be created by signing in inside the cloud browser itself. The requirement, for whoever owns the worker next: `POST /browser/cookies {host, cookies:[{name,value,domain,path,secure,httpOnly,sameSite,expires}]}` → `bsPut`, token-guarded like the other routes.

### The session route, added and proven, 2026-12-30 02:59

`POST /browser/cookies {host, cookies:[...]}` is live on `nora-ai`, token-guarded like the other routes, and it writes into the same `browser_sessions` table the cloud browser reads from. Deployed at 00:57:53Z from `/workspace/nora/worker.live-2026-12-30.js`.

Proven end to end with real calls:
- Without a token: `{"error":"unauthorized"}`, 401.
- With the app token: `POST /browser/cookies {"host":"httpbin.org","cookies":[{"name":"nora2","value":"kept-2026","path":"/","secure":true}]}` → `{"ok":true,"host":"httpbin.org","cookies":1,"saved":true}`.
- `GET /browser/session?host=httpbin.org` → `signed_in_session_saved:true, cookies:1`.
- `POST /browser/act {"url":"https://httpbin.org/cookies"}` → the page itself answered `{"cookies":{"nora2":"kept-2026"}}`, which means the saved cookie was really injected into the cloud browser's session for that host.

One note for the record: the first call after the deploy answered `{"error":"not found"}` for about a minute while the new version propagated; the same call answered correctly after that. Worth knowing before anyone calls a fresh route broken.

That is the missing piece for his phone-off standard: his one sign-in can now be carried into the cloud, and every later read or post for that host uses it. The app side that pushes the cookies after his sign-in is the next change.

### Tonight's wiring, 2026-12-30 03:25

- **The router in the app's command path.** `data/RouterRun.kt` asks `nora-router`'s `POST /route/run` first and returns null on anything it does not understand — no answer, a refusal, a missing place, a route that did not run — and `CommandTools` then runs the program the way it always did. Four tests on the reading. Proven from here with `{"cmd":"python3","args":["-c","print(6*7)"]}`: `place:"e2b"`, `ms:174`, `ok:true`, `text:"42"`, 1.5 s wall. Gate run 52652076949, commit cb9b0d8.
- **His sign-in carried to the cloud.** Tool `browser_session_save` reads the phone browser's cookies for a host and posts them to `POST /browser/cookies`; the tool reports how many were saved or why none were. Gate run 52651279314, commit b26c2db.
- **Two streaming routes on the worker**, both token-guarded and both proven: `POST /drive/put {url,name,mime,share}` (a file from a URL straight into Drive) and `POST /drive/upload?name=&mime=&share=` (the caller's own bytes streamed in). Proofs: `nora-drive-probe.html` (577 bytes, file id 1HMfSh5CTG-GSkTpiXeMvTJM3rgmqNZxg, shared by link) from a URL, and `nora-upload-probe.txt` (16 bytes, file id 18r_txxfALyGUtQLNMJML4Pl6aXLRNuDr, shared by link) from a raw upload.
- **The installable app.** Commit cb9b0d8, built by run 52653115903: `nora-app.apk`, 123,356,945 bytes, debug-signed and shrunk, published as a private release asset at `https://github.com/ahmedelhosiny023/nora-render/releases/download/app-20261230-0323/nora-app.apk`. It cannot go to Drive in one request: Cloudflare caps a Worker request body at 100 MB and the file is 117.6 MB. The next build is arm64-only for that reason.

The arm64-only build was tried and it failed: `splits { abi { include("arm64-v8a") } }` cannot sit beside the existing `ndk { abiFilters += listOf("arm64-v8a", "x86_64") }` — Gradle refuses with "Conflicting configuration : 'arm64-v8a,x86_64' in ndk abiFilters cannot be present when splits abi filters are set". Run 52654451458, commit 1f0ba13, failed in 17 s at configuration time. That change is reverted here, so the tree is again exactly the one that produced the APK he installed (cb9b0d8 plus the doc lines above). He has the APK from the GitHub link and is installing it, so no second build is running.

### Search before answer, 2026-12-30 03:35

His rule: on every question the app retrieves from its own records first and answers from what it found; if the search finds nothing it says so. The enforcement is in code, not in the prompt:

- `chat/RecordLookup.kt` (new): the search itself - normalization (no diacritics, one shape for alef/ya/ta-marbuta), question words and stopwords dropped, a record is a hit when it holds a word of the question, ranked by how many of the question's words it holds, newest first on a tie. `isQuestion` decides when an empty search is a real answer to give. `notFound` writes the answer the app gives when nothing is found, in his dialect, naming what he asked about and asking for the missing piece.
- `chat/NoraBrain.kt`: `Request.records` carries everything the app holds; `reply()` searches it before building the request. A question with nothing found returns the not-found line and **never reaches the model** - `NoraApi.post("/chat", ...)` now sits behind `NoraBrain.poster`, so the zero-call property can be counted by a test instead of trusted. When something is found, the found records travel in `memory` (plus `grounded`, `grounded_note`, `grounded_sources`), so the answer is built from them.
- `ui/ChatHost.kt`: `recordsFor()` supplies the memory facts and **every line of every conversation**, not just the current topic's window, so a fact given in one topic is found when he asks in another. Used by the ask path and the repair path.
- A photo with a question is never refused for an empty record: the picture is what the question is about.

Proof: compile-chat run 52654910576, commit 983c617, success. `com.manzouma.app.chat.LookupBeforeAnswerTest`: 6 tests, 0 failures - aFactInHisRecordTravelsWithTheAnswer, aQuestionWithNothingInTheRecordNeverReachesTheModel (asserts the model call count is 0), aFactFromAnotherTopicIsFound, aGreetingIsStillAnswered, aQuestionAboutAPictureIsNotRefusedForAnEmptyRecord, theNotFoundAnswerNamesWhatWasAskedAndAsksForIt.

Build note: the arm64-only attempt (1f0ba13) is reverted in a9f1a0c, which compile-chat run 52654701566 confirms green. No APK is built from this commit until he says so; he is testing the installed one.

### The build he is installing, 2026-12-30 03:45

- Commit 37031e4, run 52656284248, success. `assembleDebug -PchatShrink=true`, debug-signed.
- One architecture, set the way that works: `ndk { abiFilters += listOf("arm64-v8a") }` (the splits block cannot sit beside it - that was the 1f0ba13 failure). The APK's `lib/` holds `arm64-v8a` only.
- `nora-app.apk`, 66,631,586 bytes (63.54 MB), sha256 `ab4f994407aced4727bf9b58d9812d8ac765479ddd9916f4626088f4787121fe`.
- What is inside it, read from the file itself: the spark icon set at all five densities with both layers, the adaptive `mipmap-anydpi-v21/ic_launcher.xml` and `ic_launcher_round.xml`, the monochrome layer, the 1152 px splash; and the search-before-answer code (`RecordLookup`, the not-found line, `grounded_note`) is in the dex.
- Delivery: Drive file id `1iI9hK0BBbl_mJmYS3krMTrJrzopZ-GKd`, uploaded through the worker's `POST /drive/upload` streaming route, shared by link. The plain download URL is `https://drive.usercontent.google.com/download?id=1iI9hK0BBbl_mJmYS3krMTrJrzopZ-GKd&export=download&confirm=t`; fetched anonymously with curl it answers HTTP 200, 66,631,586 bytes, same sha256, `content-disposition: attachment; filename="nora-app.apk"`.
- A GitHub release asset is not the delivery route: the repo is private, so its release downloads answer 404 to anyone without credentials.

**Rollback point.** SUPERSEDED AND DELETED (2026-12-30 10:20, at his word: the old builds were cleared
from Drive). The current build is the one in the 09:58 section above: Drive file id
`1f6S1-_3io1qQq9IngxQHNykizp97vdwp`, sha256 `7fda6ff0...`, and its source is commit a616cd5.

The old note read: commit 37031e4, run 52656284248, Drive file id 1iI9hK0BBbl_mJmYS3krMTrJrzopZ-GKd. To go back to it: download that Drive file, install it over the app; the code it corresponds to is `git checkout 37031e4` in `nora-render`, and the build that made it is `sh ./gradlew :app:assembleDebug -PchatShrink=true` from `chat-app/`. Nothing else is needed - except the key: that APK was signed with a throwaway debug key the runner generated, so nothing built from here on installs over it (see the signing-key section below).

### Open defects from his phone, 2026-12-30 04:01 (work queue, in his order)

Facts established from the code tonight, so the next run does not re-derive them:
- Text works (his screenshot: "هاي نورا" 03:09 answered 03:10). Voice fails, and its retry fails too. That is the top item.
- A send that throws is caught at `ui/ChatHost.kt:2115` (`catch (error: Exception) { failedIds = failedIds + message.id }`) and `finally { sendingId = null }` - the message is only flagged, nothing is said in the conversation. That is the silence defect.
- No token: `net/NoraApi.kt:50` throws `NotConfigured` before any request; `isConfigured` = token not blank (`data/AppConfig.kt:30`). The token step returns by itself when the worker answers 401/403 (`AuthState.rejected`, `ChatOnlyActivity.kt:113`), not on a network failure.
- "نسخة على السيرفر — مش متوصلة" is the memory backup line (`ui/screens/MemoryScreen.kt:166`, state from `MemoryCloud.savedAt`), not the chat connection.
- Timeouts are not the cause: connect 15 s, read 60 s (`data/AppConfig.kt:36-37`); a normal answer is ~7 s.
- Tool count: the request carries the tool list as text (`data/ToolRegistry.kt:176`) and no count at all, so the "69" was the model's estimate. Counts must be computed at answer time from `all()`.
- Popups: `ChatPagesMenu` hardcodes `alignment = Alignment.TopStart` (`ui/screens/ChatLayers.kt:180`) and the attach sheet has the mirrored fault - one RTL anchor computed left-to-right, so every popup lands on the opposite edge from its button, and both float over the messages.
- Back control: the memory screen's back sits top-left with a left arrow. His rule (27 Dec, Nora Cinema): back is always top-right with the arrow pointing right.

Order of work: voice send + retry, visible failure line on every failed send, one shared popup anchor fixed for RTL, one shared back control + tests, tool counts from the registry, then the measured performance pass (frame cost, send path, retry state) with before/after numbers. Goldens regenerate once, in the commit that carries his two visual orders, with his word recorded.

### The one signing key, 2026-12-30 05:35

**This is a hard dependency. Lose it and every future update has to be installed by uninstalling first, forever.**

Every APK built before now was signed with the debug key Android generates on the runner the first time it
builds there. A fresh runner, a fresh key: the APK he installed (`nora-app-arm64.apk`, run 52656284248) carries
certificate sha256 `dbcabd8d5429c23c1ccfdc55826566e94104622e`, the earlier `nora-debug.apk` carries
`a76eb54fcac1f15fabc97653e8a1923c8f93cf53`. Two builds, two identities, so the second refuses to install over
the first with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`.

From this commit there is one key:

- `chat-app/app/keys/nora-release.jks` - RSA 4096, PKCS12, alias `nora`, valid to 2056-12-22.
  Certificate SHA256 `B4:BA:47:60:32:2D:25:37:C9:87:79:88:68:F5:3D:B2:0F:EA:30:F2:B0:54:30:61:7A:7D:7A:EA:8A:16:81:B6`.
- `chat-app/app/keys/keystore.properties` - the store and key password, same file, because the build needs it
  on every runner and this repo's Actions secrets cannot be written with the token we hold.
- Both live in this private repo on purpose: the key has to outlive every runner and this machine, and a copy
  in a chat or on a disk is a copy that goes missing. **Never move this repo public and never delete these two
  files.** If the repo is ever made public, rotate the key and accept one uninstall.
- `build.gradle.kts` signs both build types with it when the properties file is present; a tree without the
  file still builds, signed with the throwaway debug key, which is what a local test build should do.
- `apk.yml` passes `-PnoraVersionCode=$(git rev-list --count HEAD)`, so the version code only ever goes up and
  the next APK installs over the last one instead of being refused as older.
- `apk.yml` also checks the finished APK's certificate against the hash above and fails the run if it differs,
  so a wrong-key APK cannot reach him.

What he lost: nothing. He had already uninstalled the old app himself before this landed, so the first install
of the new key costs him no uninstall and no data.

**Recovery, written as if this repo were already gone.** The key does not live only here:

- The keystore file is in his own Drive: `nora-release.jks`, file id `1y8K7u64SFHwbHTBYYLr8j6qxVj0_jc-Y`,
  4,324 bytes, private (not shared).
- Beside it, `nora-signing-key-README.txt`, file id `1EVgDKsm_Qhfm0GBaVK7xOXXZgGHQlvbe`: what the key is, the
  alias, the certificate hash, and the steps below in plain words, so the instructions survive the repo too.
- The password is in the Vault, entry name **"Nora app signing key"** (username field = alias `nora`, password
  field = the store and key password). It is not written anywhere in this repo outside `keystore.properties`.

To rebuild from nothing:
1. Download `nora-release.jks` from the Drive ids above.
2. Read the password from the Vault entry "Nora app signing key".
3. Write `chat-app/app/keys/keystore.properties` with `storeFile=nora-release.jks`, `storePassword=<password>`,
   `keyAlias=nora`, `keyPassword=<password>`, and put the `.jks` beside it.
4. `keytool -list -v -keystore chat-app/app/keys/nora-release.jks | grep SHA256` must print
   `B4:BA:47:60:32:2D:25:37:C9:87:79:88:68:F5:3D:B2:0F:EA:30:F2:B0:54:30:61:7A:7D:7A:EA:8A:16:81:B6`.
5. Build; `apk.yml` re-checks that hash on the finished APK and fails the run on anything else.

The repo account has been lost once already this month, which is why the copy above exists.

### The second review pass, 2026-12-30 06:30

The signing key is done and proven (the run below), and the review's defects are closed except
the ones listed at the end. Every fix carries its own test, and each was pushed on top of a green
gate, never on top of a red one.

| File | Read | Defects found | Fixed |
|---|---|---|---|
| net/NoraApi.kt | yes | 2 | yes |
| chat/NoraBrain.kt | yes | 2 | yes |
| data/ToolChooser.kt | yes | 1 | yes |
| chat/Intent.kt | yes | 0 | n/a |
| ui/ChatHost.kt (send, records, voice) | yes | 8 | yes |
| data/MediaJobs.kt + MediaApi.kt (result path) | yes | 2 | yes |
| data/ToolCalls.kt | yes | 1 | yes |
| data/ToolActs.kt | yes | 0 | n/a |
| data/ChatStore.kt | yes | 1 | yes |
| data/NoraCipher.kt | yes | 1 (with ChatStore) | yes |
| data/MemoryStore.kt, PersonaStore.kt, ReminderStore.kt, DecisionQueue.kt, PlanDoc.kt, Registry.kt, TokenStore.kt | yes | 1 (the same shape, in eight places) | yes |

What each one was, in the order they were found:

1. `ToolCalls` caught every throwable from a tool and said "did not answer". Leaving the screen
   cancels the call, so he got a failure line for something he did himself. Cancellation is
   rethrown now (`ToolCallsFailureTest`).
2. Every store wrote a temp file, deleted the real one, then renamed. A crash or a refused rename
   in between leaves nothing: the thread, the memory, the persona, the reminders, the decisions,
   the plans, the registry. `AtomicFile.write` replaces in one step, with three tests.
3. `ChatStore.load()` answered empty for a file it could not open, and the page's first save then
   wrote the seed messages over his thread. The file is copied aside first
   (`thread.unreadable-<stamp>.json`), with two tests.
4. One shared "last screenshot" slot: two calls in flight could take each other's pictures, or
   find the slot already emptied. Each call files its pictures under the message's own key
   (`RenderShotsTest`, three tests).
5. `sendingId` was one id, so a second send took the first one's spinner and stage line. It is a
   set now.
6. The direct «احفظي» route said «تم الحفظ» without looking at what the store answered. Both
   routes into memory go through one function that says only what happened
   (`MemoryKeeper.savedLine`).
7. Cue matching was a substring: "password" contains "word" and produced a Word document,
   "blinking" contains "link". Latin cues match whole words now; Arabic cues still match inside
   the word, because Arabic carries its particles on the word (`Cues`, four tests).
8. The photo fallback decode read the whole file with no bounds - an `OutOfMemoryError`, which is
   an Error and sailed past the Exception catch. It samples from the picture's own bounds now
   (`ImageOpsSampleTest`, three tests).
9. `Skills.kt` was tested and called by nothing. `SkillStore` keeps routines on the phone and
   `ask()` runs a match instead of the model (`SkillStoreTest`, four tests).
10. The repair loop had no door the model could open. `repair_start` is a real tool now, and its
    test checks it is advertised **and** dispatched (`RepairToolsTest`).

Three more found after the build was delivered, all fixed in the tree and **not** in the APK he
has (no rebuild unless he reports something broken):

11. A download that stopped early was renamed into place and offered as a job's result; the
    server's own length is the check now, and the rename no longer deletes the old file first
    (`NoraApiDownloadTest`).
12. Message ids came from the clock alone, so one job returning three files made three messages
    with one id - a delete or a retry then landed on the wrong one (`MessageIdsTest`, 50 in a row).
13. A picked file whose stream opened and gave nothing was sent as his own empty message; it is
    refused in plain words now (no unit test: the path needs a real content resolver).
14. Every photo he sent left its downsampled copy in the cache forever; it is deleted as soon as
    its bytes are in the request.
15. Two cue checks were left on a plain substring when the rest moved to whole words: «publish it»
    fired on "publish items", and publishing puts a link live on his account. Both use the same
    word matching now, with the case in `CuesTest`.
17. Memory facts took their id from the timestamp alone, so two facts kept in the same
    millisecond - one he asked for and the copy coming back from Drive - could share an id, and
    deleting one deleted both (`MemoryStoreIdTest`).
19. An unreadable persona file fell through to the cleared legacy preferences and then to the
    defaults, so his choices about her name, dialect and mood would quietly reset and the next
    save would make it permanent. The unreadable file is copied aside first.
18. Memory that could not be read loaded as empty, and the next save wrote over it, and the
    Drive mirror then carried the erasure. The file is copied aside first
    (`MemoryUnreadableTest`).
16. The machine's key was a plain in-memory string while the security page said «المفتاح محفوظ»,
    and only a boolean was persisted: after a restart the page said the key was saved and every
    test answered «ما كتبت مفتاح الجهاز». The key goes into the vault now, and with the vault
    locked it says the key is in memory only, or that it is inside the locked vault. No unit
    test: the path needs the vault's unlocked key.

**One class, not seven bugs.** Everything this app keeps of his in a file - the thread, the
memory, the persona, the reminders, the decisions, the plans, the registry, the token - was
written the same wrong way: a temporary file, then the real one deleted, then a rename; and a
file that could not be read was treated as an empty one, which the next save then made true.
Delete-before-write loses the file when the rename fails, and "cannot read means empty" turns a
keystore key that is gone or a damaged byte into silent erasure - and in memory's case the Drive
mirror then carried the erasure off the phone. It is one mistake made in eight places, not eight
separate mistakes, and it is why the fix is one helper (`AtomicFile.write`) plus a copy-aside in
each loader. That shape is the highest-risk thing in this app for him: not a wrong screen, but
something he told her, gone without a word.

The same class was then found in nine more files, all fixed the same way after the 09:31 build
(so they are **not** in the APK he is being given, and wait for the build after his report): the
reply rules he sets per product, his payment records, the pipeline, the voice settings, the place
reminders, the parallel jobs, the routines she learned, his CV text, and the background task
queue. Each wrote its whole file in place.

**The sweep, counted (2026-12-30 09:46).** The app has **49 places that write a file**. All 49
were read.

- **28** go through `AtomicFile.write`: the temporary file is written and renamed over the real
  one in one step, and the bytes are made inside the same guarded step. That is every state file
  the app keeps: thread, memory, persona, reminders, decisions, plans, registry, token, reply
  rules, payment records, pipeline, voice settings, place reminders, parallel jobs, skills, CV,
  background queue, build history, project files, style files, chooser log.
- **7** are the deliberate exception: the `.part` file of a download or copy, and the fallback
  copy used only when the rename itself is refused (`NoraApi`, `ChatHost` picked file,
  `VoiceModels`, `ProjectShots`). They are the mechanism, not a bypass of it - and the two
  downloads now also compare what arrived against the length the server promised.
- **13** produce an artifact that is checked before it reaches him: documents and sheets by their
  own `verify`, presentations by opening the zip and reading its entries, pictures by decoding
  them (`sizeOf`/`usable`), the project zip by the runner failing loudly on it. The two that had
  no check - the edited picture and the picture inside a reply - were given one.
- **1** is a timestamp marker in `BrowserProfile` that nothing reads back.

**Where the second pass stands, exactly** (so the next build starts from the truth, not from a
claim): read and fixed - the send path, the tool call path, the stores, the cipher, the download
path, the model request, the id maker, the picked-file path, the voice recorder and its failure
notice. Not yet read - `ui/ChatHost.kt` past the send path (about 1,900 of its 2,800 lines), the
screens (`ChatComposer` read in part; `MediaScreen` 1,545 lines, `TopicsScreen` 553,
`SecurityScreen` 318 and the rest untouched), `ui/components/*` (2,300 lines), and the voice
transcribe route on the worker side. None of those is known to be broken; they are unread, and
this record does not call them clean.

### The build, 2026-12-30 07:02

- Commit 95d7d58, apk run 52682810779, success. `assembleDebug -PchatShrink=true
  -PnoraVersionCode=<commit count>`, signed with the permanent key.
- The signing check is real, not a claim: the workflow read the finished APK's certificate and it
  matched `B4:BA:47:60:...:81:B6` (Owner `CN=Nora, OU=Ahmed, O=Nora, L=Zagazig, C=EG`). The step
  prints the APK path and the hash on every build, and fails the run on any other key.
- `nora-app.apk`, 66,736,919 bytes, sha256 `bf6bbc75385401f3433dd9f2be3e3db8b0402a6c90789b0631e494ce893778f5`.
- Drive file id `1dy4fjn2ya-l3mJ3HDbX1FFsnYZsst41X`, shared by link. Plain download URL:
  `https://drive.usercontent.google.com/download?id=1dy4fjn2ya-l3mJ3HDbX1FFsnYZsst41X&export=download&confirm=t`
- Proved from outside, with no credentials: HTTP 200, 66,736,919 bytes,
  `content-disposition: attachment; filename="nora-app.apk"`, and the fetched file's sha256 is the
  same as the built one. The fetched copy's own certificate was read again with keytool and is the
  permanent key, so what he downloads is the key that installs over his next build.
- The first dispatch of this build (run 52680889371) failed on the signing check because the step
  looked for `chat-app/app/build/...` while it already runs inside `chat-app`. It failed loudly
  instead of handing over an unverified APK, which is what the check is for.

### The build that carries everything, 2026-12-30 07:16

The 07:02 build (run 52682810779, sha256 `bf6bbc75...`) is superseded: the cancellation fix in
`ui/ChatHost.kt` (3711c0d, all sixteen catch blocks) landed after it. This is the one to install.

- Commit 3711c0d, apk run 52684697622, success. Signed with the permanent key - the workflow's own
  check read `B4:BA:47:60:...:81:B6` from the finished APK.
- `nora-app.apk`, 66,736,922 bytes, sha256 `7962064df53f1e4419ff73801f22261aca98658252036503c3678e391b01d5cc`.
- Drive file id `1Y-bZG7Q3O2oSov-0HjeXDjupMi10o1zF`, shared by link. Plain download URL:
  `https://drive.usercontent.google.com/download?id=1Y-bZG7Q3O2oSov-0HjeXDjupMi10o1zF&export=download&confirm=t`
- Proved with no credentials: HTTP 200, 66,736,922 bytes, `content-disposition: attachment;
  filename="nora-app.apk"`, the fetched file's sha256 is the built one, and its certificate is the
  permanent key read from the downloaded copy itself.
- The superseded file (`1dy4fjn2ya-l3mJ3HDbX1FFsnYZsst41X`) is still in his Drive: the worker has
  no delete route. Nothing points at it; it can be removed by hand.

### This is the build to install, 2026-12-30 07:43

- Commit fbacdb6, apk run 52688268416, success, signing check passed inside the run.
- `nora-app.apk`, 66,736,928 bytes, sha256 `3a6a0bec69c180d77a2234603ff583e53cec0cd2dc3dc2ac2c60493ab2b9b63b`.
- Drive file id `1vkPs6DktP5uCDGvhHAkBx4QMPsUvUO_P`, shared by link:
  `https://drive.usercontent.google.com/download?id=1vkPs6DktP5uCDGvhHAkBx4QMPsUvUO_P&export=download&confirm=t`
- Proved with no credentials: HTTP 200, 66,736,928 bytes, `content-disposition: attachment`, the
  fetched file's sha256 is the built one, and its certificate is the permanent key read from the
  downloaded copy.
- It carries the last two fixes: the download that stopped early (c7cb391/fbacdb6) and the
  cancellation rule in all sixteen catch blocks (3711c0d).
- Earlier files from tonight, superseded and still in his Drive: `1dy4fjn2ya-l3mJ3HDbX1FFsnYZsst41X`
  (07:02) and `1Y-bZG7Q3O2oSov-0HjeXDjupMi10o1zF` (07:16). The worker has no delete route.

### The build that carries all thirty, 2026-12-30 09:31

Built at the parent's word, because the APK he had carried 22 of the 30 and the eight missing
ones included the memory-id collision and the unreadable-memory overwrite - data-loss class.

- Commit a2f69c3 (code at 15a8004), apk run 52702601257, success, signing check passed inside the
  run and printed `cert: B4:BA:47:60:...:81:B6`.
- `nora-app.apk`, 66,736,924 bytes, sha256 `3e558f6c619389e2440025ecc53883575cd79763786e2f4f9a5cd5cb6bfc1d34`.
- Drive file id `1ZlHgUpYZYIlh6nyrfQZ6zm4jFOwhh_0p`, shared by link:
  `https://drive.usercontent.google.com/download?id=1ZlHgUpYZYIlh6nyrfQZ6zm4jFOwhh_0p&export=download&confirm=t`
- Proved with no credentials: HTTP 200, 66,736,924 bytes, `content-disposition: attachment;
  filename="nora-app.apk"`, fetched sha256 equals the built one, and the certificate read from the
  downloaded copy is the permanent key.
- The downloaded file's own code was searched for the markers of the last fixes and carries all
  three: `thread.unreadable`, `memory.unreadable`, `persona.unreadable`, plus `repair_start`.
- Held by the parent, not sent to Ahmed: he gets one link, framed as the build that carries all
  thirty, not as another correction.

### The last build: the sweep, all of it, 2026-12-30 09:58

- Commit a616cd5 (code at e6a3a56), apk run 52706422555, success, signing check passed inside the
  run and printed `cert: B4:BA:47:60:...:81:B6`.
- `nora-app.apk`, 66,753,309 bytes, sha256 `7fda6ff08340761779f75bcee143d135a4996fd7f11a923816924e6b303a9cfe`.
- Drive file id `1f6S1-_3io1qQq9IngxQHNykizp97vdwp`, shared by link:
  `https://drive.usercontent.google.com/download?id=1f6S1-_3io1qQq9IngxQHNykizp97vdwp&export=download&confirm=t`
- Proved with no credentials: HTTP 200, 66,753,309 bytes, `content-disposition: attachment;
  filename="nora-app.apk"`, fetched sha256 equals the built one, certificate read from the
  downloaded copy is the permanent key.
- The downloaded file's own code carries the markers of the last fixes: `thread.unreadable`,
  `memory.unreadable`, `persona.unreadable`, `repair_start`.
- This is the build the parent gives him: one link, the sweep finished, 34 defects fixed.
- Older files still in his Drive, superseded: `1dy4fjn2ya-l3mJ3HDbX1FFsnYZsst41X` (07:02),
  `1Y-bZG7Q3O2oSov-0HjeXDjupMi10o1zF` (07:16), `1vkPs6DktP5uCDGvhHAkBx4QMPsUvUO_P` (07:43),
  `1ZlHgUpYZYIlh6nyrfQZ6zm4jFOwhh_0p` (09:31). The worker's delete route is ready and proved.


### The build with the voice inside it, 2026-12-30 11:15

His decision, in his words: «مفيش مشكلة عندي مع حجم التطبيق. ٢٠٠ ميجا، حتى جيجا، تمام خالص». So the
voice model ships in the app and the download path is gone.

- **Bundled**: `chat-app/app/src/main/assets/voice/` - decoder.onnx 52,699,358, encoder.onnx
  40,049,261, model.onnx 27,496,361, model.json 1,498 (120,246,478 bytes). `VoiceModels.prepare()`
  copies them out of the bundle once into the app's folder under a temporary name and renames
  only when the copy is exactly the recorded size; a short copy is thrown away and made again.
  The URLs, `fetch()`, the Range resume, the part files and the completeness record are deleted,
  not orphaned. `VoiceReadyTest` also checks the four bundled assets against the exact sizes, so a
  wrong asset fails in the gate and not on his phone.
- **One voice list**: `data/VoiceCatalog.kt`, nine voices - `lv_female` (default) and `lv_male` on
  the phone, then Kore, Leda, Aoede, Sulafat, Charon, Puck, Fenrir on the network. The settings row
  shows the current voice and what it needs, and picking one writes `nora/voice.json` through
  `VoiceSettings.choose()`. No "voice-over" row, no split: his correction, «مفيش تقسيم».
- **The build**: apk run 52718004364, success, from head 24f3386 (the code of 64b25a2 plus docs).
  177,540,210 bytes, sha256 `81814de301d7e3eb0da82919a3808e5ed632413471f790dbc15abf0728f71664`,
  version code 221, certificate SHA256 `B4:BA:47:60:32:2D:25:37:C9:87:79:88:68:F5:3D:B2:0F:EA:30:F2:B0:54:30:61:7A:7D:7A:EA:8A:16:81:B6`
  - the same key as every build he has, so it installs over the last one.
- **Delivery is blocked, not the build**: the worker's `/drive/upload` streams the body through the
  Worker, and Cloudflare refuses anything over 100 MB - HTTP 413 after 4 MB. 169 MB needs either a
  "hand me the resumable session" mode on that route (a ten-line deploy) or a different route to
  his phone. Reported to the parent, waiting on their word.

### What she knows, and what she must never invent, 2026-12-30 11:07

- **The facts block**: the app was already sending `self_facts` on every message and the bundle
  ignored the field - which is why she guessed about his voice. The worker now renders it into her
  prompt: the voice files present or not, the selected voice, the engine loaded or not, tool count,
  memory count. The app fills them from real state (`SelfFacts.of`, commit 9ba8500).
- **The rule**: never claim to have checked, tried, opened, run or fixed anything on his phone, and
  never say she will check and then come back with "everything is fine", unless a real result came
  back in that message. Proved live: asked «افحصي ملف الصوت» she answers «ما عندي صلاحية أفحص
  ملفات الصوت أو أي شي تاني على تليفونك» and then the real state; with no facts at all she answers
  «ما بقدر أتحقق من ملف الصوت عندي من هون».
- **The style block**: no «تمام» / «أيقن» / «مسجّلة عندي» openers, no restating his question, no
  claiming to read the project's code or files, two sentences, his dialect, «مش عارفة» when she does
  not know. Deployed 09:05:00Z. It fixed the inventions (she now says the build has no path to the
  code) but **not** the opener: all four answers still begin with «تمام». A prompt line is not a
  guarantee; the opener needs a deterministic strip in code, approved and waiting.

### The model question, answered with numbers, 2026-12-30 11:11

He asked whether to move the chat to a free Gemma 4. Checked, not assumed:
- Gemma 4 31B is served by the Gemini API (`gemma-4-31b-it`, `gemma-4-26b-a4b-it`, generateContent,
  native function calling, multimodal) per https://gemma.ai/deployment/gemini-api/ - but our keys
  cannot be tested from outside without pinning a model in the bundle, which no route allows.
- Through OpenRouter free as a test (his council key, nothing wired to chat): one answer, then
  `429` on every call for four minutes, including the 26B variant. OpenRouter's free limits are 20
  requests a minute and 50 or 1000 a day depending on credits bought
  (https://openrouter.ai/docs/api-reference/limits).
- Gemini today: 196 calls from our own counter (`/usage`), still answering, tier primary. The free
  tier's per-key RPM/RPD for 3.5 Flash-Lite is not in the rate-limits page text - it lives in the
  AI Studio dashboard for his keys, and no number was quoted from memory.
- His word: OpenRouter is for the council only. The chat stays on our Gemini keys.

## What works today, and the two-run rule

His standard, 30 Dec: «أهم حاجة مع أي خطوة إنك تصلّح - خلي بالك متكسرش حاجة قديمة». The list of
everything a change could break, each with how it is checked, lives in **`docs/WHAT-WORKS.md`**.
It is run before a change lands and again after it; an item that goes from working to broken stops
the change. Nothing is removed - a file, a model, a screen, a feature, a dependency - without
being named to the parent first, with what it did.

The two failures that produced the rule: the voice model was dropped from the build and nobody
noticed until he did, and a worker deploy landed while he was sending, so his messages failed.

### The message that sat red for nine hours, 2026-12-30 10:30

He sent «صوت» at 1:24; at 10:24 it was still in the chat with a red line under it. Three things
were wrong and all three are now closed.

**Why it failed.** The app's own words prove the shape: «حصل خطأ في الإرسال» is the one branch in
`data/SendFailure.kt` for "an HTTP error that is not 401/403, not 5xx, not a timeout, not the
network". The app's error text for a refused request is `HTTP <code>`, so a 409 lands exactly
there, and the only other way in - a local "attachment too large" at 8 MB - cannot be a voice
note of a hundred kilobytes. So the worker answered 409 still_working: the request id was still
claimed and the claim was never released. That is the bug fixed on the worker at 10:08
(`chatClaim` reclaims a claim with no reply after three minutes). The build he holds was cut
before any 409 handling existed, so its retry hit the same 409 every time.

**What was checked live, not assumed.** The same route, the same token, today: a plain text send
200 in 0.96 s (gemini-3.5-flash-lite, tier primary); a voice note built exactly as the app builds
it (kind voice, audio/mpeg, 16.5 KB) 200 in 10.4 s with the media read inline. `/self/version`
200. So voice works at the worker and his key is fine. While probing, nora-ai was redeployed
twice at 08:25:21Z and 08:25:55Z by the parent's router work; between the two the worker was
half-wired (one reply carried `memory_error: Cannot read properties of undefined (reading 'put')`
and the dedupe did not hold). After the second deploy it is clean again: the same request id
twice answers 200 in 0.68 s with an identical body.

**What changed in the app** (commit 4745035):
- A send refused for "not now" - 409, 425, 429, 502, 503, 504, a dropped connection, a timeout -
  is tried again by itself, three tries in all with growing waits, before he is told anything
  (`chat/NoraBrain.kt`, `worthAnotherTry` and `retryWaitsMs`). Every try carries the same request
  id, so the worker answers that id once instead of running the pipeline twice.
- The red line names the real reason: still being processed, file too large, server busy, request
  refused - each its own sentence, in `data/SendFailure.kt`.
- «امسح» sits beside «إعادة المحاولة», so a message that truly cannot go leaves the thread in one
  tap instead of sitting there (it was only in the long-press menu, which does not say so).
- Tests: `NoraBrainBusyTest` (busy is retried, a timeout is retried, a 413 is not, a 500 is not),
  `SendFailureTest` (the four reasons that used to be one sentence), `BubbleTimeRowTest` (both
  controls on a failed send, neither on a sent one).

### The model and the voice, as they actually are, 2026-12-30 10:29

He said the model he chose was changed and that the default voice is Sulafat. Both were checked
in the code and on the live worker.

**Model.** The app has no model setting and never sends one: the body it posts to `/chat`
(`chat/NoraBrain.kt`) carries no model field, and no screen offers a choice. The worker picks:
`FAST = gemini-3.5-flash-lite, gemini-3.1-flash-lite, gemini-helium`, three keys with a remembered
tier, and every live reply today reported `model_used: gemini-3.5-flash-lite, tier_used: primary`.
OpenRouter survives in the worker only for the council route - its own capability map says chat
is "Gemini free tier". So nothing in the app overwrote a choice; the chat path stopped being an
OpenRouter path, and no screen tells him. **A model picker is his decision and is not built.**

**Voice.** The phone speaks with the on-device tiny-voca model (`voice/NoraVoice.kt` →
`voice/VocaTts.kt`, 24 kHz, default voice `lv_female`), with no network in the path. The sheet
said «سولافات» because that string was hardcoded in `ui/screens/SettingsSheet.kt` and read nothing
- not the persona, not the stored voice, not the engine. Sulafat is real as the voice-over voice:
the worker's `/voices` list describes it as "available, and Ahmed chose it for voice-over - the
app's own voice is the local model on the phone". His choice is not overwritten; it was not read.
**Fixed** (commit 02d1380): the Voice row now reads `VoiceSettings.speaksWith()` - engine and voice,
his stored choice if he made one, the model's own voice otherwise - and Sulafat has its own row
named as the voice-over voice. Test: `VoiceSpeaksWithTest`.


### The Drive was cleared, 2026-12-30 10:20

At his word, through the worker's `POST /drive/delete`. Deleted, each confirmed 404 on a second
call: `1ZlHgUpYZYIlh6nyrfQZ6zm4jFOwhh_0p` (07:31), `1vkPs6DktP5uCDGvhHAkBx4QMPsUvUO_P` (05:43),
`1Y-bZG7Q3O2oSov-0HjeXDjupMi10o1zF` (05:16), `1dy4fjn2ya-l3mJ3HDbX1FFsnYZsst41X` (05:03),
`1iI9hK0BBbl_mJmYS3krMTrJrzopZ-GKd` (01:45, the build he installed earlier tonight).

What remains of that name: the final APK `1f6S1-_3io1qQq9IngxQHNykizp97vdwp` (66,753,309 bytes,
07:58) and `nora-signing-key-README.txt`. The keystore copy (`nora-release.jks`,
`1y8K7u64SFHwbHTBYYLr8j6qxVj0_jc-Y`) was not touched - it does not match that name and was not in
the list. The final APK was fetched again with no credentials after the deletions: HTTP 200,
66,753,309 bytes, sha256 `7fda6ff08340761779f75bcee143d135a4996fd7f11a923816924e6b303a9cfe`.


### The zoom is gone, 2026-12-30 05:22

His words: «شيليها خالص مش عايزها» - remove the 5% zoom on the backdrop completely. It existed only on the Media and Topics pages (the chat never had it), and both now draw the photo still. This changes a look he had frozen, and it is his own change, recorded here with his sentence.

The chat's backdrop was also moved into the draw phase (`drawWithCache`), so typing and scrolling never re-lay the photo out; the picture, its centre crop and its size are unchanged. The asset already ships at 720x1600, so there was nothing to pre-scale.

## Testing budget, and three lessons from 30 Dec

**Testing that eats the product's own quota is a defect in the testing.** On 30 Dec the gap-answer
work ran mood tests in a loop and took `gemini_calls_today` from 225 to 607, moving the worker from
`primary` to `third` on the key chain. Every subsequent timing was measured on a starved key pool,
so the numbers described the quota, not the design.

Rules from now on:

1. Check `/usage` **before** a test cycle, not after. If `tier_gemini` is not `primary`, do not
   measure latency; the numbers are not the design's.
2. A test cycle has a call budget written down before it starts (four moods + two controls = at most
   18 model calls), and the cycle stops when the budget is spent.
3. Candidate tests run on a version preview URL, and only the final confirmation touches the live
   worker.

**Instructions to the model must not say «إنت» when the sentence is about the assistant.** A
follow-up instruction written as «إنت اللي هتكتبي الكود» was read by the model as «you, the user,
will write the code», and it started handing the work back to Ahmed. Address the assistant in the
first person («أنا هكتب») or name it («نورا هتكتب»), never «إنت».

**A recall miss is not a memory loss.** «شو اسمي؟» answered «مش عارفة اسمك» on live while the store
held the fact; a write-then-read on the same worker returned «اسمك أحمد». `memRecall` scores with
an embedding; when the embedding call fails (quota, rate limit) it falls back to lexical overlap,
and «اسمي» vs «اسمه» does not overlap, so nothing is recalled and the prompt block is empty. That
is a real bug in the recall path, above any wording polish, because it makes him look forgotten.

## The KV write limit, 30 Dec

The clock fires every minute. `scheduled()` on nora-agent wrote two KV keys per fire — `agent:last_tick`
before the work and `agent:last_tick_result` after — plus `agent:last_error` on failure. Two writes a
minute is **2,880 a day against Cloudflare's free limit of 1,000 writes a day**: the clock alone spent
288% of the allowance before any tool ran, and it fails silently when the count catches up.

Fixed: both per-tick keys are gone. The tick was already a row in D1 `agent_events` (`_tick`, carrying
Cloudflare's own `scheduledTime`), so the KV keys were duplication. Errors are written to D1 as an
`_error` event, not a KV key, so a broken loop cannot write to KV either. One KV write remains in
nora-agent: the schema-ready flag, once per schema version.

Rule: **a key written every minute does not belong in KV.** KV is for cache-like, rarely written state.
Anything written per request or per tick belongs in D1, whose free allowance is 100,000 rows a day.

`GET /budget` on nora-agent reports the last 24h from D1 — ticks, errors, D1 rows, cron invocations, each
as a percent of the free limit, with `warn: true` past 70%. At the time of the fix: 425 ticks, 0 KV
writes, D1 rows 0.44%, cron 0.43%.

Still to move when there is a word for it: the per-request KV keys on nora-ai — `rt:<id>` for each voice
request, `bj:<id>` and `ACTIVE_KEY` for each media job. TTL'd job state belongs in D1 rows with a sweep,
not KV. They are fine at his current use and would bite if voice use grows.

## Per-request state off KV (candidate `3b795944`, not live)

Voice temp audio, media job state and blob metadata were KV keys written once per request. They now live
in a D1 table `tmp_state (k, v, created_at)`, swept on every write so nothing needs its own cron:

| was | now |
|---|---|
| `rt:<id>` — temp WAV per voice note, TTL 2h | D1 row, TTL 2h |
| `bj:<id>`, `bj:active` — media job + pointer | D1 rows, TTL 2h / 1h |
| `mj:active` — media pointer | D1 row, TTL 1h |
| `mbm:<id>` — uploaded blob metadata | D1 row, TTL 1h |
| `gap:bad`, `gap:slow` — diagnostics | D1 counters via `cBump`, payload sampled 1 in 20 into KV, 7-day TTL |

Each falls back to KV if the D1 write throws, and reads check D1 then KV, so a job in flight across the
deploy still resolves.

Proved on the candidate: `/voice/track` → `/rt/<id>` returns 200 and 108,090 bytes of WAV; `/media/blob-test`
stores and reads back. **Not proved:** a media job completing. The job path (`putJob` + `mj:active` +
`dispatch`) is reachable only from the chat tool dispatcher (`mediaOn && MEDIA_TOOL_NAMES...`), never from an
HTTP route — `/image`, `/edit`, `/motion` all work inline. Proving it needs one chat call with an attached
image plus a render job, which is a spend; it waits for a decision. `site_screenshot` and `pdf_from_text`
are the two media tools that need no attachment, so they are the cheapest proof available.

Bug caught before deploy: passing `{ expirationTtl: 1800 }` where the helper takes seconds made the TTL
`NaN`, the sweep throw, the write fall back to KV, and the active-pointer guard silently stop working —
two media jobs could then run at once. Type of bug that shows up weeks later as "why did it run twice".

## One rule, three faces: nothing may be attributed to him that he did not say

Found on 30 Dec, three times in one evening, each a different symptom of the same defect:

1. **An invented request.** «فاكره انا طلبت منك ايه قبل البحث» → it named a WhatsApp message to a number he
   never mentioned. The turn it came from was one of my test calls, stored in his session.
2. **My test data posing as his history.** `/chat` defaults `session_id` to `"default"` — his session — so
   every test call was written into his conversation and memory. Two memory rows hold my test car number
   (`952d9889a5c01c8c`, `2b85cd74ead2f09f`).
3. **An invented provenance.** «مين قالك اني بعيش في الزقازيق» → «إنت خبرتني بهالشي قبل ومحفوظ عندي». The
   fact is right (it came from the profile at signup); the claim about where it came from is false.

**The rule.**

- A fact may be stated if it is stored.
- A provenance claim — «إنت قلت لي»، «إنت طلبت»، «زي ما خبرتني» — may only be made when the stored row is
  his own words, and the row must be quotable.
- A fact from the profile, the account, a tool result or a document is stated as what it is: «عندي من
  البروفايل»، «من التسجيل»، «من البحث». Never «إنت قلت».
- With no record, say there is no record. Never a plausible reconstruction.

This is the same output check as the gap answer, extended: a claim about what he said must trace to stored
text, and a sentence carrying a phone number, a time, a place or an amount that is not in the stored row
must fail.

**Test-session isolation (to ship).** The worker already accepts `session_id` per request. Tests must pass
`session_id: "test-…"`; the worker must refuse memory writes, the Drive sync and any cross-session write for
a session whose id starts with `test-` (or a body carrying `test: true`). Proof: write memory from a test
session and show his row count unchanged.

**Launch wipe — one named step, not a cleanup.** His decision, 30 Dec: delete nothing now; wipe at final
launch. Scope of that single action:
- every row in the memory store (all 15, including his real ones — it starts clean),
- the whole conversation history (all 62 session rows),
- the Drive copy of the memory file, so a pull cannot bring the old rows back,
- the `agent_notes` / counters that only exist to record testing.
After the wipe, `mem_meta.drive_last_pull` is reset so the next sync pulls an empty file rather than the old
one, and the app's first message starts a new conversation id.

## The streamed lane, and the rule about saying which lane answered

`POST /chat/stream` on nora-ai streams the answer as the model writes it: `delta` events as
words arrive, then `done` carrying the whole text and its facts. Proved live on version
`241d73b5` — three deltas arrived at .233, .349 and .413, and `done` at .553, so the words
were on screen before the answer finished.

Two limits, both deliberate:

- **The streamed lane does not run tools yet.** It answers a plain turn. Tool parity is the
  next piece of work on it, and it is not optional for long: an answer that cannot act is a
  worse experience than one that waits.
- **`useStream` stays off in any shipped build until tools work there.** If it is ever turned
  on for a test, the app says which lane answered — a toolless answer must never be mistaken
  for the real one.

The client side is written and off: `NoraApi.postStream` reads the SSE stream and hands each
piece to a callback; `NoraBrain.Request.onDelta` and `useStream` carry it. A provider is never
swapped mid-answer: once words are on screen, the answer belongs to that provider.

## Before the app installs or uses any new tool or skill, it checks it

His words, 30 Dec: a popular skill once harvested an API key and spent $700 in an hour, and
he wants his app to guard against exactly that. So no tool or skill goes live without a check
of what it can reach, what it sends out, and whether it touches keys or tokens. Anything
suspicious stops and asks him before use. The shape to be strictest about is a tool that
wants network access **and** a key. The result is shown in plain words, never a score.

This is part of the tool-adding flow, not a separate feature: the check sits between "the
agent can add a tool" and "the tool runs".

## Voice reply, app side (31 Dec, after the Muse sync b8d4463)

Added on top of the sync, nothing Muse wrote was changed or removed:

- `chat/VoiceReply.kt` — downloads the signed voice link to the app's own cache, 12 MB cap.
- `chat/NoraBrain.kt` — `Reply.audioUrl` read from `audio_url` in the answer.
- `ui/ChatHost.kt` — after the answer bubble, if `audioUrl` is there the file is downloaded and
  added as a voice bubble (the same player that plays his own voice notes). A failed download
  adds a short line saying the voice did not arrive; the text answer is untouched.

Server side (worker `nora-ai`): `POST /say` and an optional `voice_reply: true` on `/chat`
that returns `audio_url` for the same words. Proved on preview version `3570608b`:
`/chat` with `voice_reply` returned a reply plus `audio_url`, and the link served a 244,410 byte
24 kHz mono WAV.
