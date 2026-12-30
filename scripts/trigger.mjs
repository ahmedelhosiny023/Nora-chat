// App-side client: hand a scene spec to GitHub Actions and get the finished MP4 back.
// Usage: node scripts/trigger.mjs spec.json [job-id]
import {readFile, writeFile} from 'node:fs/promises';

const TOKEN = process.env.GITHUB_TOKEN;
const REPO = process.env.NORA_RENDER_REPO || 'ahmedelhosiny023/nora-render';
const API = 'https://api.github.com';

const headers = {
  Authorization: `Bearer ${TOKEN}`,
  Accept: 'application/vnd.github+json',
  'X-GitHub-Api-Version': '2022-11-28',
  'Content-Type': 'application/json',
};

const api = async (path, init = {}) => {
  const res = await fetch(API + path, {headers, ...init});
  const text = await res.text();
  if (!res.ok) throw new Error(`${init.method || 'GET'} ${path} -> ${res.status} ${text.slice(0, 300)}`);
  return text ? JSON.parse(text) : {};
};

const specPath = process.argv[2] || 'spec.sample.json';
const jobId = process.argv[3] || `job-${Date.now()}`;
const spec = JSON.parse(await readFile(specPath, 'utf8'));

console.log('dispatch', jobId);
await api(`/repos/${REPO}/dispatches`, {
  method: 'POST',
  body: JSON.stringify({event_type: 'render', client_payload: {spec, job_id: jobId}}),
});

// wait for the run that carries this job id
let run = null;
for (let i = 0; i < 40 && !run; i++) {
  await new Promise((r) => setTimeout(r, 3000));
  const runs = await api(`/repos/${REPO}/actions/runs?event=repository_dispatch&per_page=10`);
  run = runs.workflow_runs.find((r) => (r.name || '').includes('render') && r.created_at && new Date(r.created_at) > new Date(Date.now() - 5 * 60 * 1000));
}
if (!run) throw new Error('no run appeared');
console.log('run', run.id, run.html_url);

for (let i = 0; i < 200; i++) {
  const r = await api(`/repos/${REPO}/actions/runs/${run.id}`);
  if (r.status === 'completed') {
    console.log('conclusion', r.conclusion);
    if (r.conclusion !== 'success') throw new Error('render failed: ' + r.html_url);
    break;
  }
  await new Promise((res) => setTimeout(res, 5000));
}

const tag = 'render-' + jobId.replace(/[^a-zA-Z0-9._-]/g, '-');
let release = null;
for (let i = 0; i < 40 && !release; i++) {
  try {
    release = await api(`/repos/${REPO}/releases/tags/${tag}`);
  } catch {
    await new Promise((res) => setTimeout(res, 3000));
  }
}
if (!release) throw new Error('release not found: ' + tag);

const asset = release.assets.find((a) => a.name.endsWith('.mp4'));
const res = await fetch(asset.url, {headers: {Authorization: `Bearer ${TOKEN}`, Accept: 'application/octet-stream'}});
const buf = Buffer.from(await res.arrayBuffer());
const out = process.argv[4] || `/tmp/${tag}.mp4`;
await writeFile(out, buf);
console.log('saved', out, buf.length, 'bytes');
console.log('release', release.html_url);
