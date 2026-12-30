import React from 'react';
import {AbsoluteFill, Audio, Sequence, staticFile} from 'remotion';
import {TransitionSeries, linearTiming} from '@remotion/transitions';
import {fade} from '@remotion/transitions/fade';
import {slide} from '@remotion/transitions/slide';
import {wipe} from '@remotion/transitions/wipe';
import {EndScene, ImageScene, QuoteScene, TitleScene} from './Scenes';
import {normalise, Spec} from './spec';

const presentation = (kind: 'slide' | 'wipe' | 'fade') => {
  if (kind === 'wipe') return wipe({direction: 'from-right'});
  if (kind === 'fade') return fade();
  return slide({direction: 'from-bottom'});
};

export const NoraReel: React.FC<Spec> = (spec) => {
  const {scenes, transition, transitionFrames, sfx} = normalise(spec);

  // frame where each scene starts, so sound effects land on the cuts
  const starts: number[] = [];
  let cursor = 0;
  scenes.forEach((s, i) => {
    starts.push(cursor);
    cursor += s.frames - (i < scenes.length - 1 ? transitionFrames : 0);
  });

  return (
    <AbsoluteFill style={{backgroundColor: '#06101F'}}>
      {sfx ? (
        <>
          <Audio src={staticFile('sfx/riser.mp3')} volume={0.3} />
          <Sequence from={Math.min(8, Math.max(0, starts[0] + 8))}>
            <Audio src={staticFile('sfx/pop.mp3')} volume={0.5} />
          </Sequence>
          {starts.slice(1).map((start, i) => (
            <Sequence key={`w${i}`} from={Math.max(0, start - 4)}>
              <Audio src={staticFile('sfx/whoosh.mp3')} volume={0.5} />
            </Sequence>
          ))}
          {scenes.length > 0 && scenes[scenes.length - 1].type === 'end' ? (
            <Sequence from={Math.max(0, starts[starts.length - 1])}>
              <Audio src={staticFile('sfx/impact.mp3')} volume={0.45} />
            </Sequence>
          ) : null}
        </>
      ) : null}

      <TransitionSeries>
        {scenes.flatMap((scene, i) => {
          const node = (
            <TransitionSeries.Sequence key={`s${i}`} durationInFrames={scene.frames}>
              {scene.type === 'title' ? <TitleScene title={scene.title} subtitle={scene.subtitle} /> : null}
              {scene.type === 'image' ? <ImageScene image={scene.image} caption={scene.caption} /> : null}
              {scene.type === 'quote' ? <QuoteScene text={scene.text} source={scene.source} /> : null}
              {scene.type === 'end' ? <EndScene badge={scene.badge} title={scene.title} subtitle={scene.subtitle} /> : null}
            </TransitionSeries.Sequence>
          );
          if (i === scenes.length - 1) return [node];
          return [
            node,
            <TransitionSeries.Transition
              key={`t${i}`}
              presentation={presentation(transition)}
              timing={linearTiming({durationInFrames: transitionFrames})}
            />,
          ];
        })}
      </TransitionSeries>
    </AbsoluteFill>
  );
};
