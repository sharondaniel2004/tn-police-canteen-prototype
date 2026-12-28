import React, { Suspense, lazy, useEffect, useMemo, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import gsap from 'gsap';
import { ScrollTrigger } from 'gsap/ScrollTrigger';
import Lenis from 'lenis';
import { motion } from 'motion/react';
import { useI18n } from '../../i18n/I18nContext.jsx';
import StoryFallback from '../../scene/StoryFallback.jsx';
import WebGLErrorBoundary, { canUseWebGL, prefersReducedMotion } from '../../scene/WebGLErrorBoundary.jsx';

gsap.registerPlugin(ScrollTrigger);

const CanteenStoryScene = lazy(() => import('../../scene/CanteenStoryScene.jsx'));

export default function HomePage() {
  const { t } = useI18n();
  const trackRef = useRef(null);
  const progressRef = useRef(0);
  const [activeStop, setActiveStop] = useState(0);
  const [enable3D, setEnable3D] = useState(false);

  useEffect(() => {
    setEnable3D(canUseWebGL() && !prefersReducedMotion());
  }, []);

  const stops = useMemo(
    () => [
      { id: 'shelf', badge: t('storyStop1Tag'), title: t('homeHeadline'), body: t('storyStop1Body') },
      { id: 'basket', badge: t('storyStop2Tag'), title: t('storyStop2Title'), body: t('storyStop2Body') },
      { id: 'card', badge: t('storyStop3Tag'), title: t('storyStop3Title'), body: t('storyStop3Body') },
      { id: 'packing', badge: t('storyStop4Tag'), title: t('storyStop4Title'), body: t('storyStop4Body') },
      { id: 'ready', badge: t('storyStop5Tag'), title: t('storyStop5Title'), body: t('storyStop5Body'), isReady: true },
    ],
    [t]
  );

  useEffect(() => {
    const el = trackRef.current;
    if (!el) return undefined;

    let lenis = null;
    const reduced = prefersReducedMotion();

    if (!reduced) {
      lenis = new Lenis({ duration: 1.05, smoothWheel: true });
      lenis.on('scroll', ScrollTrigger.update);
      const tick = (time) => {
        lenis.raf(time * 1000);
      };
      gsap.ticker.add(tick);
      gsap.ticker.lagSmoothing(0);

      const trigger = ScrollTrigger.create({
        trigger: el,
        start: 'top top',
        end: 'bottom bottom',
        scrub: 0.4,
        onUpdate: (self) => {
          progressRef.current = self.progress;
          const idx = Math.min(4, Math.floor(self.progress * 5));
          setActiveStop((prev) => (prev === idx ? prev : idx));
        },
      });

      return () => {
        trigger.kill();
        gsap.ticker.remove(tick);
        lenis.destroy();
      };
    }

    // Reduced-motion fallback: update stop index on regular scroll without smooth hijacking
    const onScroll = () => {
      const rect = el.getBoundingClientRect();
      const max = Math.max(1, el.offsetHeight - window.innerHeight);
      const p = Math.max(0, Math.min(1, -rect.top / max));
      progressRef.current = p;
      setActiveStop(Math.min(4, Math.floor(p * 5)));
    };
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  const current = stops[activeStop];

  const jumpToStop = (idx) => {
    const el = trackRef.current;
    if (!el) return;
    const max = Math.max(0, el.offsetHeight - window.innerHeight);
    const targetY = el.offsetTop + (idx / 4) * max;
    window.scrollTo({ top: targetY, behavior: prefersReducedMotion() ? 'auto' : 'smooth' });
  };

  return (
    <main className="story-page">
      <div ref={trackRef} className="story-track">
        <div className="story-sticky">
          <div className="story-canvas-layer">
            {enable3D ? (
              <WebGLErrorBoundary fallback={<StoryFallback stopIndex={activeStop} />}>
                <Suspense fallback={<StoryFallback stopIndex={activeStop} />}>
                  <CanteenStoryScene progressRef={progressRef} />
                </Suspense>
              </WebGLErrorBoundary>
            ) : (
              <StoryFallback stopIndex={activeStop} />
            )}
          </div>

          <div className="story-scrim" />

          {/* Persistent overlay content */}
          <div className="story-overlay">
            <div className="story-content-wrap">
              <motion.div
                key={current.id}
                className="story-copy"
                initial={{ opacity: 0, y: 14 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ duration: 0.35, ease: 'easeOut' }}
              >
                <span className={`story-tag${current.isReady ? ' ready' : ''}`}>
                  {current.badge}
                </span>
                <h1 className="story-title">{current.title}</h1>
                <p className="story-body">{current.body}</p>

                <div className="btn-row">
                  <Link
                    to="/login"
                    className={`btn ${current.isReady ? 'btn-ready' : 'btn-primary'}`}
                  >
                    {t('login')}
                  </Link>
                  {(activeStop === 0 || activeStop === 4) && (
                    <Link to="/register" className="btn btn-outline">
                      {t('register')}
                    </Link>
                  )}
                </div>

                {activeStop === 0 && (
                  <div className="story-scroll-hint">{t('storyScrollHint')}</div>
                )}
              </motion.div>

              <nav className="story-dots" aria-label="Story stops">
                {stops.map((s, idx) => (
                  <button
                    key={s.id}
                    type="button"
                    aria-label={s.badge}
                    className={`story-dot${idx === activeStop ? ' active' : ''}${s.isReady && idx === activeStop ? ' ready' : ''}`}
                    onClick={() => jumpToStop(idx)}
                  />
                ))}
              </nav>
            </div>
          </div>
        </div>
      </div>

      {/* Compact clean summary below the 3D story */}
      <section className="story-after">
        <div className="main-container wide">
          <div className="status-steps">
            <div className="step-box">
              <div className="step-num">{t('step1Title')}</div>
              <div className="step-desc">{t('step1Desc')}</div>
            </div>
            <div className="step-box">
              <div className="step-num">{t('step2Title')}</div>
              <div className="step-desc">{t('step2Desc')}</div>
            </div>
            <div className="step-box">
              <div className="step-num">{t('step3Title')}</div>
              <div className="step-desc">{t('step3Desc')}</div>
            </div>
            <div className="step-box">
              <div className="step-num">{t('step4Title')}</div>
              <div className="step-desc">{t('step4Desc')}</div>
            </div>
          </div>
        </div>
      </section>
    </main>
  );
}
