import React from 'react';
import {AbsoluteFill, Easing, Img, interpolate, useCurrentFrame} from 'remotion';

/**
 * Exact decoded last frame of the LOCKED predecessor at frame 0, then a short release.
 * Reusable by every authored SHOT; scenes that continue the same world should keep `release` short
 * and carry the transition with their own geometry (AT-VIS-0018).
 */
export const PredecessorHandoff: React.FC<{uri?: string; hold?: number; release?: number}> =
  ({uri, hold = 6, release = 14}) => {
    const frame = useCurrentFrame();
    if (!uri || frame >= hold + release) return null;
    const opacity = interpolate(frame, [hold, hold + release], [1, 0],
      {extrapolateLeft: 'clamp', extrapolateRight: 'clamp', easing: Easing.inOut(Easing.cubic)});
    return <AbsoluteFill style={{opacity}}><Img src={uri} style={{width: '100%', height: '100%'}}/></AbsoluteFill>;
  };
