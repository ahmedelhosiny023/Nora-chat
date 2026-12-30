// Nora render trigger. The app posts a scene spec here and collects the finished MP4.
// Secrets: GITHUB_TOKEN (fine-grained PAT, repo nora-render), NORA_RENDER_KEY (app key).
// Vars: REPO (e.g. ahmedelhosiny023/nora-render)
const json = (o, s = 200) => new Response(JSON.stringify(o), {status: s, headers: {'content-type': 'application/json; charset=utf-8'}});

const gh = (env, path, init = {}) =>
  fetch('https://api.github.com' + path, {
    ...init,
    headers: {
      Authorization: 'Bearer ' + env.GITHUB_TOKEN,
      Accept: 'application/vnd.github+json',
      'X-GitHub-Api-Version': '2022-11-28',
      'Content-Type': 'application/json',
      'User-Agent': 'nora-render',
      ...(init.headers || {}),
    },
  });

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const given = url.searchParams.get('key') || (request.headers.get('authorization') || '').replace(/^Bearer\s+/i, '');
    if (!env.NORA_RENDER_KEY || given !== env.NORA_RENDER_KEY) return json({error: 'unauthorized'}, 401);

    if (request.method === 'POST' && url.pathname === '/render') {
      let body;
      try {
        body = await request.json();
      } catch {
        return json({error: 'bad json'}, 400);
      }
      const spec = body.spec || body;
      if (!spec || !Array.isArray(spec.scenes) || spec.scenes.length === 0) return json({error: 'spec.scenes required'}, 400);
      const jobId = (body.job_id || 'job-' + Date.now()).toString();
      const res = await gh(env, `/repos/${env.REPO}/dispatches`, {
        method: 'POST',
        body: JSON.stringify({event_type: 'render', client_payload: {spec, job_id: jobId}}),
      });
      if (!res.ok) return json({error: 'dispatch failed', status: res.status, detail: (await res.text()).slice(0, 300)}, 502);
      return json({job_id: jobId, status: 'queued', poll: `/render/${jobId}`});
    }

    if (request.method === 'GET' && url.pathname.startsWith('/render/')) {
      const jobId = decodeURIComponent(url.pathname.split('/')[2] || '');
      if (!jobId) return json({error: 'job id required'}, 400);
      const tag = 'render-' + jobId.replace(/[^a-zA-Z0-9._-]/g, '-').replace(/-+$/, '');
      const rel = await gh(env, `/repos/${env.REPO}/releases/tags/${tag}`);
      if (rel.status === 404) return json({job_id: jobId, status: 'rendering'});
      if (!rel.ok) return json({error: 'github', status: rel.status}, 502);
      const release = await rel.json();
      const asset = (release.assets || []).find((a) => a.name.endsWith('.mp4'));
      if (!asset) return json({job_id: jobId, status: 'rendering'});
      const file = await fetch(asset.url, {
        headers: {Authorization: 'Bearer ' + env.GITHUB_TOKEN, Accept: 'application/octet-stream', 'User-Agent': 'nora-render'},
      });
      if (!file.ok) return json({error: 'download failed', status: file.status}, 502);
      return new Response(file.body, {
        headers: {
          'content-type': 'video/mp4',
          'content-disposition': `attachment; filename="${tag}.mp4"`,
          'x-nora-job': jobId,
        },
      });
    }

    if (request.method === 'GET' && url.pathname === '/health') return json({ok: true, repo: env.REPO || null});
    return json({error: 'not found'}, 404);
  },
};
