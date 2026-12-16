"use client";

import { useEffect, useState } from "react";

function calculateElapsedMinutes(startedAt: string, limitAt?: string): number {
  const startedAtMillis = Date.parse(startedAt);
  if (Number.isNaN(startedAtMillis)) return 0;

  const elapsed = Math.floor((Date.now() - startedAtMillis) / 60_000);
  const limitMillis = limitAt ? Date.parse(limitAt) : Number.NaN;
  const configuredLimit = Number.isNaN(limitMillis)
    ? 120
    : Math.max(1, Math.ceil((limitMillis - startedAtMillis) / 60_000));
  return Math.min(configuredLimit, Math.max(0, elapsed));
}

export function useElapsedMinutes(startedAt: string, limitAt?: string): number {
  const [minutes, setMinutes] = useState(0);

  useEffect(() => {
    const update = () => setMinutes(calculateElapsedMinutes(startedAt, limitAt));
    update();
    const interval = window.setInterval(update, 10_000);
    return () => window.clearInterval(interval);
  }, [startedAt, limitAt]);

  return minutes;
}
