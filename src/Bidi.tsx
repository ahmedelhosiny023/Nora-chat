import React from 'react';

// Arabic/Latin bidi guard.
// Chrome renders Arabic correctly, but a Latin word or a number inside an Arabic
// line gets reordered by the bidi algorithm ("1080x1920" came out as "1920x1080").
// Wrapping every Latin/digit run in an LTR isolate keeps its order and keeps the
// Arabic word order intact around it.
const ARABIC = /[\u0600-\u06FF\u0750-\u077F\u08A0-\u08FF\uFB50-\uFDFF\uFE70-\uFEFF]/;
const NEUTRAL = /[\s،؛؟.,:;!()«»\-–—_/\\'"+=*%$#@&|~\[\]{}<>]/;

type Run = {kind: 'ar' | 'ltr'; text: string};

export const splitBidi = (text: string): Run[] => {
  const runs: Run[] = [];
  let cur = '';
  let kind: 'ar' | 'ltr' | null = null;
  for (const ch of Array.from(text)) {
    if (NEUTRAL.test(ch)) {
      cur += ch;
      continue;
    }
    const k: 'ar' | 'ltr' = ARABIC.test(ch) ? 'ar' : 'ltr';
    if (kind === null) {
      kind = k;
      cur += ch;
      continue;
    }
    if (k === kind) {
      cur += ch;
    } else {
      runs.push({kind, text: cur});
      cur = ch;
      kind = k;
    }
  }
  if (cur) runs.push({kind: kind ?? 'ar', text: cur});
  return runs;
};

export const Bidi: React.FC<{
  text: string;
  style?: React.CSSProperties;
  className?: string;
}> = ({text, style, className}) => {
  const runs = splitBidi(text ?? '');
  return (
    <span dir="rtl" className={className} style={{unicodeBidi: 'isolate', ...style}}>
      {runs.map((r, i) =>
        r.kind === 'ltr' ? (
          <span key={i} dir="ltr" style={{unicodeBidi: 'isolate', display: 'inline-block'}}>
            {r.text}
          </span>
        ) : (
          <React.Fragment key={i}>{r.text}</React.Fragment>
        ),
      )}
    </span>
  );
};
