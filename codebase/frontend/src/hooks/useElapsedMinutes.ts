"use client";

import { useEffect, useState } from "react";

const MAX_SESSION_MINUTES = 120;

function calculateElapsedMinutes(startedAt: string): number {
  const startedAtMillis = Date.parse(startedAt);
  if (Number.isNaN(startedAtMillis)) return 0;
  const elapsed = Math.floor((Date.now() - startedAtMillis) / 60_000);
  return Math.min(MAX_SESSION_MINUTES, Math.max(0, elapsed));
}

export function useElapsedMinutes(startedAt: string): number {
  const [minutes, setMinutes] = useState(0);

  useEffect(() => {
    const update = () => setMinutes(calculateElapsedMinutes(startedAt));
    update();
    const interval = window.setInterval(update, 10_000);
    return () => window.clearInterval(interval);
  }, [startedAt]);

  return minutes;
}
