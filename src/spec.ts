export type Scene =
  | {type: 'title'; title: string; subtitle?: string; duration?: number}
  | {type: 'image'; image: string; caption?: string; duration?: number}
  | {type: 'quote'; text: string; source?: string; duration?: number}
  | {type: 'end'; badge?: string; title: string; subtitle?: string; duration?: number};

export type Spec = {
  fps?: number;
  transition?: 'slide' | 'wipe' | 'fade';
  transitionFrames?: number;
  sfx?: boolean;
  scenes: Scene[];
};

export const DEFAULT_SCENE_FRAMES = 75;
export const DEFAULT_TRANSITION_FRAMES = 15;

export const normalise = (spec: Spec) => {
  const fps = spec.fps ?? 30;
  const transitionFrames = Math.min(spec.transitionFrames ?? DEFAULT_TRANSITION_FRAMES, 30);
  const transition = spec.transition ?? 'slide';
  const scenes = (spec.scenes ?? []).map((s) => ({
    ...s,
    frames: Math.max(30, Math.round(s.duration ?? DEFAULT_SCENE_FRAMES)),
  }));
  const total =
    scenes.reduce((sum, s) => sum + s.frames, 0) - Math.max(0, scenes.length - 1) * transitionFrames;
  return {fps, transition, transitionFrames, scenes, total: Math.max(total, 30), sfx: spec.sfx !== false};
};
