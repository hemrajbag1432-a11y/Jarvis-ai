import { useEffect, useRef } from "react";
import { Mic, Square, AudioWaveform } from "lucide-react";
import type { OrbState } from "../types";

interface ArcReactorOrbProps {
  orbState: OrbState;
  audioLevel: number;
  size?: number;
  onClick: () => void;
}

export function ArcReactorOrb({
  orbState,
  audioLevel,
  size = 200,
  onClick,
}: ArcReactorOrbProps) {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const stateRef = useRef({ orbState, audioLevel });

  useEffect(() => {
    stateRef.current = { orbState, audioLevel };
  }, [orbState, audioLevel]);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;

    const prefersReduced =
      typeof window !== "undefined" &&
      window.matchMedia("(prefers-reduced-motion: reduce)").matches;

    let frameId = 0;
    let angleOuter = 0;
    let angleInner = 0;
    let smoothedLevel = 0.08;
    let lastTime = performance.now();

    const draw = (now: number) => {
      const dt = Math.min(0.05, (now - lastTime) / 1000);
      lastTime = now;

      const { orbState: curState, audioLevel: curLevel } = stateRef.current;
      const dpr = window.devicePixelRatio || 1;
      const px = Math.round(size * dpr);
      if (canvas.width !== px || canvas.height !== px) {
        canvas.width = px;
        canvas.height = px;
      }

      ctx.save();
      ctx.scale(dpr, dpr);
      ctx.clearRect(0, 0, size, size);

      const cx = size / 2;
      const cy = size / 2;
      const radius = size / 2 - 4;

      const targetLevel =
        curState === "listening"
          ? Math.max(0.18, Math.min(1, curLevel))
          : curState === "speaking"
            ? 0.48 + 0.25 * Math.sin(now * 0.008)
            : curState === "thinking"
              ? 0.34 + 0.14 * Math.sin(now * 0.006)
              : curState === "wake_standby"
                ? 0.14
                : 0.06;

      smoothedLevel += (targetLevel - smoothedLevel) * 0.16;

      if (!prefersReduced) {
        const speed =
          curState === "thinking"
            ? 1.9
            : curState === "listening" || curState === "speaking"
              ? 1.05
              : 0.38;
        angleOuter = (angleOuter + dt * speed * 0.9) % (Math.PI * 2);
        angleInner = (angleInner - dt * speed * 1.25) % (Math.PI * 2);
      }

      const primary = curState === "thinking" ? "#FFB300" : "#00E5FF";
      const secondary = "#38BDF8";

      // Outer radial glow
      const glow = ctx.createRadialGradient(cx, cy, radius * 0.15, cx, cy, radius);
      glow.addColorStop(
        0,
        curState === "thinking"
          ? `rgba(255, 179, 0, ${0.28 + smoothedLevel * 0.25})`
          : `rgba(0, 229, 255, ${0.26 + smoothedLevel * 0.28})`
      );
      glow.addColorStop(
        0.58,
        curState === "thinking" ? "rgba(255, 179, 0, 0.06)" : "rgba(0, 229, 255, 0.07)"
      );
      glow.addColorStop(1, "rgba(4, 8, 18, 0)");
      ctx.fillStyle = glow;
      ctx.beginPath();
      ctx.arc(cx, cy, radius, 0, Math.PI * 2);
      ctx.fill();

      // Outer precision degree ticks
      const tickOuter = radius * 0.94;
      const tickInner = radius * 0.88;
      for (let i = 0; i < 48; i++) {
        const a = (i * (Math.PI * 2)) / 48 + angleOuter * 0.25;
        const major = i % 4 === 0;
        const rIn = major ? tickInner - 4 : tickInner;
        ctx.strokeStyle = primary;
        ctx.globalAlpha = major ? 0.72 : 0.28;
        ctx.lineWidth = major ? 2 : 1;
        ctx.beginPath();
        ctx.moveTo(cx + Math.cos(a) * rIn, cy + Math.sin(a) * rIn);
        ctx.lineTo(cx + Math.cos(a) * tickOuter, cy + Math.sin(a) * tickOuter);
        ctx.stroke();
      }
      ctx.globalAlpha = 1;

      // Outer 3 orbital arcs
      ctx.strokeStyle = primary;
      ctx.lineWidth = 3.5;
      ctx.lineCap = "round";
      for (let i = 0; i < 3; i++) {
        const start = angleOuter + i * ((Math.PI * 2) / 3) + 0.15;
        ctx.globalAlpha = 0.88;
        ctx.beginPath();
        ctx.arc(cx, cy, radius * 0.8, start, start + 1.45);
        ctx.stroke();
      }

      // Inner counter-rotating 4 arcs
      ctx.strokeStyle = secondary;
      ctx.lineWidth = 2.5;
      for (let i = 0; i < 4; i++) {
        const start = angleInner + i * (Math.PI / 2) + 0.2;
        ctx.globalAlpha = 0.65;
        ctx.beginPath();
        ctx.arc(cx, cy, radius * 0.65, start, start + 0.95);
        ctx.stroke();
      }
      ctx.globalAlpha = 1;

      // Radial audio-reactive equalizer spokes
      const barCount = 24;
      const baseStart = radius * 0.44;
      const maxExtend = radius * 0.17;
      ctx.strokeStyle = primary;
      ctx.lineWidth = 2.4;
      for (let i = 0; i < barCount; i++) {
        const a = (i * Math.PI * 2) / barCount;
        const wave = Math.abs(Math.sin(i * 0.75 + now * 0.005));
        const len = Math.max(3, maxExtend * smoothedLevel * (0.5 + 0.5 * wave));
        ctx.globalAlpha = 0.85;
        ctx.beginPath();
        ctx.moveTo(cx + Math.cos(a) * baseStart, cy + Math.sin(a) * baseStart);
        ctx.lineTo(cx + Math.cos(a) * (baseStart + len), cy + Math.sin(a) * (baseStart + len));
        ctx.stroke();
      }
      ctx.globalAlpha = 1;

      // Central plasma core
      const coreR = radius * (0.37 * (0.96 + smoothedLevel * 0.08));
      const coreGrad = ctx.createRadialGradient(cx, cy, 2, cx, cy, coreR);
      coreGrad.addColorStop(0, primary);
      coreGrad.addColorStop(
        0.72,
        curState === "thinking" ? "rgba(255,179,0,0.35)" : "rgba(0,229,255,0.35)"
      );
      coreGrad.addColorStop(1, "#040812");
      ctx.fillStyle = coreGrad;
      ctx.beginPath();
      ctx.arc(cx, cy, coreR, 0, Math.PI * 2);
      ctx.fill();

      ctx.strokeStyle = primary;
      ctx.lineWidth = 2;
      ctx.beginPath();
      ctx.arc(cx, cy, coreR, 0, Math.PI * 2);
      ctx.stroke();

      ctx.restore();
      frameId = requestAnimationFrame(draw);
    };

    frameId = requestAnimationFrame(draw);
    return () => cancelAnimationFrame(frameId);
  }, [size]);

  const label =
    orbState === "listening"
      ? "Stop listening"
      : orbState === "speaking"
        ? "Stop speaking"
        : orbState === "thinking"
          ? "Baby AI is thinking"
          : "Tap to speak to Baby AI";

  const iconSize = Math.max(18, Math.round(size * 0.2));

  return (
    <button
      type="button"
      onClick={onClick}
      aria-label={label}
      className="relative inline-flex items-center justify-center rounded-full focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-[#00e5ff] transition-transform duration-150 active:scale-95 cursor-pointer"
      style={{ width: size, height: size }}
    >
      <canvas ref={canvasRef} style={{ width: size, height: size }} className="block" />
      <span className="pointer-events-none absolute inset-0 flex items-center justify-center text-[#040812]">
        {orbState === "listening" ? (
          <AudioWaveform size={iconSize} strokeWidth={2.25} />
        ) : orbState === "speaking" ? (
          <Square size={iconSize - 2} fill="currentColor" strokeWidth={2} />
        ) : (
          <Mic size={iconSize} strokeWidth={2.25} />
        )}
      </span>
    </button>
  );
}
