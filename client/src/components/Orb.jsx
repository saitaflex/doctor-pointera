import { useEffect, useRef } from 'react';

/*
 * The assistant orb, ported from Astarte's discovery orb and recoloured for Doctor Pointera:
 * a breathing pine-and-highlighter presence on a 2D canvas. Decorative only (aria-hidden);
 * state changes are announced as text elsewhere. Respects prefers-reduced-motion.
 */
const ENERGY = { idle: 0.28, typing: 0.55, thinking: 1, results: 0.65, error: 0.12 };

function makeParticles(count) {
  return Array.from({ length: count }, (_, i) => ({
    angle: (i / count) * Math.PI * 2 + Math.random() * 0.6,
    radius: 0.42 + Math.random() * 0.5,
    speed: 0.02 + Math.random() * 0.05,
    size: 0.6 + Math.random() * 1.6,
    phase: Math.random() * Math.PI * 2,
    lift: 0.02 + Math.random() * 0.05,
  }));
}

export function Orb({ state = 'idle', className = '' }) {
  const canvasRef = useRef(null);
  const stateRef = useRef(state);
  stateRef.current = state;

  useEffect(() => {
    const canvas = canvasRef.current;
    const ctx = canvas?.getContext('2d');
    if (!ctx) return undefined;

    const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    const particles = makeParticles(window.matchMedia('(max-width: 640px)').matches ? 24 : 44);
    let energy = ENERGY[stateRef.current];
    let pulse = 0;
    let lastState = stateRef.current;
    let visible = true;
    let raf = 0;
    let t = Math.random() * 100;
    let last = performance.now();

    const resize = () => {
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      const { width, height } = canvas.getBoundingClientRect();
      canvas.width = Math.round(width * dpr);
      canvas.height = Math.round(height * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    };
    resize();
    const ro = new ResizeObserver(resize);
    ro.observe(canvas);

    const draw = (dt) => {
      const { width: w, height: h } = canvas.getBoundingClientRect();
      const cx = w / 2, cy = h / 2;
      const R = Math.min(w, h) * 0.22;
      const target = ENERGY[stateRef.current] ?? 0.3;
      energy += (target - energy) * Math.min(1, dt * 2.2);
      if (stateRef.current !== lastState) {
        if (stateRef.current === 'results') pulse = 1;
        lastState = stateRef.current;
      }
      if (stateRef.current === 'thinking' && pulse <= 0.02) pulse = 1;
      pulse = Math.max(0, pulse - dt * 0.7);
      const breathe = 1 + Math.sin(t * 0.8) * 0.025 * (0.6 + energy);
      ctx.clearRect(0, 0, w, h);

      // aura
      const auraR = Math.min(R * (1.9 + energy * 0.35) * breathe, Math.min(w, h) * 0.49);
      const aura = ctx.createRadialGradient(cx, cy, R * 0.4, cx, cy, auraR);
      aura.addColorStop(0, `rgba(60,199,196,${0.30 + energy * 0.16})`);
      aura.addColorStop(0.5, `rgba(20,86,184,${0.10 + energy * 0.08})`);
      aura.addColorStop(1, 'rgba(20,86,184,0)');
      ctx.fillStyle = aura;
      ctx.beginPath(); ctx.arc(cx, cy, auraR, 0, Math.PI * 2); ctx.fill();

      // pulse ring
      if (pulse > 0) {
        ctx.strokeStyle = `rgba(11,46,115,${pulse * 0.35})`;
        ctx.lineWidth = 1.5;
        ctx.beginPath(); ctx.arc(cx, cy, R * (1.1 + (1 - pulse) * 1.9), 0, Math.PI * 2); ctx.stroke();
      }

      // orbit rings
      for (const ring of [
        { rx: 1.75, ry: 0.42, speed: 0.12, tilt: -0.35, alpha: 0.30 },
        { rx: 1.55, ry: 0.62, speed: -0.08, tilt: 0.55, alpha: 0.2 },
        { rx: 2.05, ry: 0.3, speed: 0.05, tilt: 0.12, alpha: 0.14 },
      ]) {
        ctx.save();
        ctx.translate(cx, cy);
        ctx.rotate(ring.tilt + t * ring.speed * (0.5 + energy));
        ctx.strokeStyle = `rgba(11,46,115,${ring.alpha * (0.6 + energy * 0.6)})`;
        ctx.lineWidth = 1;
        ctx.beginPath(); ctx.ellipse(0, 0, R * ring.rx * breathe, R * ring.ry * breathe, 0, 0, Math.PI * 2); ctx.stroke();
        ctx.restore();
      }

      // morphing core
      ctx.beginPath();
      for (let i = 0; i <= 72; i++) {
        const a = (i / 72) * Math.PI * 2;
        const wobble = Math.sin(a * 3 + t * 0.9) * 0.012 + Math.sin(a * 5 - t * 0.6) * 0.008 * (0.5 + energy) + Math.sin(a * 2 + t * 0.35) * 0.01;
        const r = R * breathe * (1 + wobble);
        const x = cx + Math.cos(a) * r, y = cy + Math.sin(a) * r;
        if (i === 0) ctx.moveTo(x, y); else ctx.lineTo(x, y);
      }
      ctx.closePath();
      const core = ctx.createRadialGradient(cx - R * 0.35, cy - R * 0.4, R * 0.05, cx, cy, R * 1.05);
      core.addColorStop(0, '#E8FBFA');
      core.addColorStop(0.3, '#3CC7C4');
      core.addColorStop(0.75, '#1456B8');
      core.addColorStop(1, '#0B2E73');
      ctx.fillStyle = core;
      ctx.shadowColor = 'rgba(60,199,196,0.5)';
      ctx.shadowBlur = R * (0.4 + energy * 0.5);
      ctx.fill();
      ctx.shadowBlur = 0;

      // particles
      for (const p of particles) {
        p.angle += p.speed * dt * (0.4 + energy * 1.6);
        const pr = Math.min(R * (1.2 + p.radius * 1.4) + Math.sin(t * 0.7 + p.phase) * R * p.lift * 4, Math.min(w, h) * 0.47);
        const alpha = 0.25 + 0.45 * (0.5 + 0.5 * Math.sin(t * 1.3 + p.phase));
        ctx.fillStyle = `rgba(20,86,184,${alpha * (0.5 + energy * 0.5)})`;
        ctx.beginPath(); ctx.arc(cx + Math.cos(p.angle) * pr, cy + Math.sin(p.angle) * pr * 0.82, p.size, 0, Math.PI * 2); ctx.fill();
      }
    };

    if (reduced) {
      draw(0);
      const id = window.setInterval(() => draw(1), 400);
      return () => { window.clearInterval(id); ro.disconnect(); };
    }

    const frame = (now) => {
      const dt = Math.min(0.05, (now - last) / 1000);
      last = now;
      t += dt;
      draw(dt);
      if (visible) raf = requestAnimationFrame(frame);
    };
    const start = () => { cancelAnimationFrame(raf); last = performance.now(); raf = requestAnimationFrame(frame); };
    const io = new IntersectionObserver(([e]) => { visible = e.isIntersecting && document.visibilityState === 'visible'; if (visible) start(); });
    io.observe(canvas);
    const onVis = () => { visible = document.visibilityState === 'visible'; if (visible) start(); };
    document.addEventListener('visibilitychange', onVis);
    start();
    return () => { cancelAnimationFrame(raf); io.disconnect(); ro.disconnect(); document.removeEventListener('visibilitychange', onVis); };
  }, []);

  return (
    <div className={`orb ${className}`} aria-hidden="true">
      <canvas ref={canvasRef} data-orb-state={state} />
    </div>
  );
}
