// Pulls the free assets the renderer needs into public/.
// Fonts: Google Fonts (OFL, free for commercial use).
// Sound effects: Mixkit, Mixkit Sound Effects Free License - free for commercial
// use, no attribution, may be used inside a finished video. They are downloaded
// per render and never committed to the repo, so nothing is redistributed.
import {mkdir, writeFile, access} from 'node:fs/promises';
import {constants} from 'node:fs';

const files = [
  ['public/fonts/NotoKufiArabic.ttf', 'https://raw.githubusercontent.com/google/fonts/main/ofl/notokufiarabic/NotoKufiArabic%5Bwght%5D.ttf'],
  ['public/fonts/ReemKufi.ttf', 'https://raw.githubusercontent.com/google/fonts/main/ofl/reemkufi/ReemKufi%5Bwght%5D.ttf'],
  ['public/sfx/riser.mp3', 'https://assets.mixkit.co/active_storage/sfx/1287/1287-preview.mp3'],
  ['public/sfx/pop.mp3', 'https://assets.mixkit.co/active_storage/sfx/1485/1485-preview.mp3'],
  ['public/sfx/whoosh.mp3', 'https://assets.mixkit.co/active_storage/sfx/1491/1491-preview.mp3'],
  ['public/sfx/impact.mp3', 'https://assets.mixkit.co/active_storage/sfx/1146/1146-preview.mp3'],
];

const exists = async (p) => {
  try {
    await access(p, constants.F_OK);
    return true;
  } catch {
    return false;
  }
};

await mkdir('public/fonts', {recursive: true});
await mkdir('public/sfx', {recursive: true});

for (const [dest, url] of files) {
  if (await exists(dest)) {
    console.log(`have ${dest}`);
    continue;
  }
  const res = await fetch(url);
  if (!res.ok) throw new Error(`${url} -> ${res.status}`);
  const buf = Buffer.from(await res.arrayBuffer());
  if (buf.length < 1000) throw new Error(`${url} returned only ${buf.length} bytes`);
  await writeFile(dest, buf);
  console.log(`fetched ${dest} (${buf.length} bytes)`);
}
