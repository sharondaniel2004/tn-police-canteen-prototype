import React from 'react';

/**
 * Clean static architectural illustration used when WebGL is unavailable,
 * fails to initialize, or the user prefers reduced motion.
 */
export default function StoryFallback({ stopIndex = 0 }) {
  const readyActive = stopIndex >= 4;
  return (
    <div className="story-fallback" aria-hidden="true">
      <svg viewBox="0 0 800 500" width="100%" height="100%" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="bgGrad" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stopColor="#0E1726" />
            <stop offset="100%" stopColor="#1B2942" />
          </linearGradient>
        </defs>
        <rect width="800" height="500" fill="url(#bgGrad)" />
        {/* Architectural shelf grid */}
        <rect x="110" y="130" width="580" height="10" rx="5" fill="#B59F6B" opacity="0.45" />
        <rect x="110" y="235" width="580" height="10" rx="5" fill="#B59F6B" opacity="0.45" />
        <rect x="110" y="340" width="580" height="12" rx="6" fill="#B59F6B" opacity="0.7" />
        {/* Goods */}
        <rect x="155" y="175" width="60" height="60" rx="8" fill="#F4F1EA" opacity="0.9" />
        <rect x="235" y="162" width="44" height="73" rx="10" fill="#B59F6B" opacity="0.88" />
        <rect x="305" y="182" width="76" height="53" rx="8" fill="#DFD5BC" opacity="0.88" />
        {/* Smart card / Parcel focal silhouette */}
        <rect x="440" y="210" width="210" height="130" rx="14" fill="#F4F1EA" opacity="0.95" />
        <rect x="468" y="242" width="52" height="36" rx="6" fill="#B59F6B" />
        <rect x="468" y="295" width="128" height="10" rx="5" fill="#0E1726" opacity="0.25" />
        <rect x="468" y="313" width="90" height="8" rx="4" fill="#0E1726" opacity="0.18" />
        {/* Indicator ring turns green strictly at Ready stop */}
        <circle
          cx="660"
          cy="145"
          r="34"
          fill="none"
          stroke={readyActive ? '#2FA66A' : '#B59F6B'}
          strokeWidth="6"
          opacity={readyActive ? '1' : '0.5'}
        />
        <circle
          cx="660"
          cy="145"
          r="14"
          fill={readyActive ? '#2FA66A' : '#B59F6B'}
          opacity={readyActive ? '0.95' : '0.4'}
        />
      </svg>
    </div>
  );
}
