import React from 'react';
import {Composition} from 'remotion';
import {NoraReel} from './Reel';
import './fonts';
import {normalise, Spec} from './spec';

const sample: Spec = {
  fps: 30,
  transition: 'slide',
  scenes: [
    {type: 'title', title: 'حكاية مكان', subtitle: 'حركة بالكود، بدون After Effects'},
    {type: 'quote', text: 'وَقُل رَّبِّ زِدْنِي عِلْمًا', source: 'سورة طه'},
    {type: 'end', badge: 'نورا', title: 'موشن جرافيك من الكود', subtitle: '1080×1920 · 30fps'},
  ],
};

export const RemotionRoot: React.FC = () => (
  <Composition
    id="NoraReel"
    component={NoraReel}
    durationInFrames={normalise(sample).total}
    fps={30}
    width={1080}
    height={1920}
    defaultProps={sample}
    calculateMetadata={({props}) => {
      const n = normalise(props as Spec);
      return {durationInFrames: n.total, fps: n.fps};
    }}
  />
);
