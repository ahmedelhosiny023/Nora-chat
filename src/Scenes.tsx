import React from 'react';
import {
  AbsoluteFill, Img, interpolate, spring, staticFile, useCurrentFrame, useVideoConfig,
} from 'remotion';
import {Bidi} from './Bidi';
import {BODY_FONT, CREAM, DARK, GOLD, NAVY, TITLE_FONT} from './theme';

const bgRadial = `radial-gradient(circle at 50% 35%, #16305a 0%, ${DARK} 70%)`;

const srcOf = (image: string) => (/^https?:\/\//.test(image) ? image : staticFile(image));

export const TitleScene: React.FC<{title: string; subtitle?: string}> = ({title, subtitle}) => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const s = spring({frame, fps, config: {damping: 14, mass: 0.8}});
  const lineW = interpolate(frame, [8, 34], [0, 320], {extrapolateRight: 'clamp'});
  const subOp = interpolate(frame, [26, 44], [0, 1], {extrapolateRight: 'clamp'});
  return (
    <AbsoluteFill style={{backgroundColor: NAVY, backgroundImage: bgRadial}}>
      <AbsoluteFill style={{justifyContent: 'center', alignItems: 'center', padding: '0 70px'}}>
        <div style={{transform: `scale(${0.86 + 0.14 * s})`, opacity: s}}>
          <Bidi text={title} style={{fontFamily: TITLE_FONT, fontSize: 118, color: CREAM, fontWeight: 700, textAlign: 'center', lineHeight: 1.35}} />
        </div>
        <div style={{width: lineW, height: 6, backgroundColor: GOLD, borderRadius: 3, marginTop: 26}} />
        {subtitle ? (
          <Bidi text={subtitle} style={{fontFamily: BODY_FONT, fontSize: 40, color: GOLD, marginTop: 30, opacity: subOp, textAlign: 'center'}} />
        ) : null}
      </AbsoluteFill>
    </AbsoluteFill>
  );
};

export const ImageScene: React.FC<{image: string; caption?: string}> = ({image, caption}) => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const s = spring({frame, fps, config: {damping: 18, mass: 1}});
  const zoom = interpolate(frame, [0, 90], [1.02, 1.14], {extrapolateRight: 'clamp'});
  const capOp = interpolate(frame, [18, 36], [0, 1], {extrapolateRight: 'clamp'});
  return (
    <AbsoluteFill style={{backgroundColor: DARK}}>
      <AbsoluteFill style={{justifyContent: 'center', alignItems: 'center'}}>
        <div style={{
          width: 880, height: 1100, borderRadius: 48, overflow: 'hidden',
          transform: `translateY(${(1 - s) * 220}px) scale(${0.94 + 0.06 * s})`,
          boxShadow: '0 40px 120px rgba(0,0,0,0.6)', border: `2px solid ${GOLD}44`,
        }}>
          <Img src={srcOf(image)} style={{width: '100%', height: '100%', objectFit: 'cover', transform: `scale(${zoom})`}} />
        </div>
        {caption ? (
          <div style={{position: 'absolute', bottom: 240, opacity: capOp, backgroundColor: '#00000088', padding: '18px 40px', borderRadius: 999}}>
            <Bidi text={caption} style={{fontFamily: BODY_FONT, fontSize: 44, color: CREAM}} />
          </div>
        ) : null}
      </AbsoluteFill>
    </AbsoluteFill>
  );
};

export const QuoteScene: React.FC<{text: string; source?: string}> = ({text, source}) => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const op = interpolate(frame, [0, 20], [0, 1], {extrapolateRight: 'clamp'});
  const y = interpolate(frame, [0, 25], [40, 0], {extrapolateRight: 'clamp'});
  const srcOp = interpolate(frame, [20, 40], [0, 1], {extrapolateRight: 'clamp'});
  return (
    <AbsoluteFill style={{backgroundColor: NAVY, backgroundImage: bgRadial}}>
      <AbsoluteFill style={{justifyContent: 'center', alignItems: 'center', padding: '0 90px'}}>
        <div style={{transform: `translateY(${y}px)`, opacity: op}}>
          <Bidi text={text} style={{fontFamily: TITLE_FONT, fontSize: 76, color: CREAM, textAlign: 'center', lineHeight: 1.7}} />
        </div>
        {source ? (
          <Bidi text={source} style={{fontFamily: BODY_FONT, fontSize: 36, color: GOLD, marginTop: 44, opacity: srcOp, textAlign: 'center'}} />
        ) : null}
      </AbsoluteFill>
    </AbsoluteFill>
  );
};

export const EndScene: React.FC<{badge?: string; title: string; subtitle?: string}> = ({badge, title, subtitle}) => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const s = spring({frame, fps, config: {damping: 12}});
  const ring = interpolate(frame, [0, 45], [0.6, 1.5], {extrapolateRight: 'clamp'});
  const ringOp = interpolate(frame, [0, 45], [0.55, 0], {extrapolateRight: 'clamp'});
  const txtOp = interpolate(frame, [14, 32], [0, 1], {extrapolateRight: 'clamp'});
  return (
    <AbsoluteFill style={{backgroundColor: NAVY, backgroundImage: `radial-gradient(circle at 50% 60%, #16305a 0%, ${DARK} 75%)`}}>
      <AbsoluteFill style={{justifyContent: 'center', alignItems: 'center', padding: '0 80px'}}>
        <div style={{position: 'relative', width: 220, height: 220, display: 'flex', alignItems: 'center', justifyContent: 'center'}}>
          <div style={{position: 'absolute', width: 220, height: 220, borderRadius: '50%', border: `4px solid ${GOLD}`, transform: `scale(${ring})`, opacity: ringOp}} />
          <div style={{width: 220, height: 220, borderRadius: '50%', backgroundColor: GOLD, transform: `scale(${s})`, display: 'flex', alignItems: 'center', justifyContent: 'center'}}>
            <Bidi text={badge ?? ''} style={{fontFamily: TITLE_FONT, fontSize: 60, color: NAVY, fontWeight: 700}} />
          </div>
        </div>
        <div style={{marginTop: 56, opacity: txtOp}}>
          <Bidi text={title} style={{fontFamily: TITLE_FONT, fontSize: 74, color: CREAM, textAlign: 'center', lineHeight: 1.4}} />
        </div>
        {subtitle ? (
          <div style={{marginTop: 18, opacity: txtOp}}>
            <Bidi text={subtitle} style={{fontFamily: BODY_FONT, fontSize: 36, color: GOLD, textAlign: 'center'}} />
          </div>
        ) : null}
      </AbsoluteFill>
    </AbsoluteFill>
  );
};
