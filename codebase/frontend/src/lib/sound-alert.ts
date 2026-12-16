"use client";

let audioContext: AudioContext | null = null;

function getAudioContext(): AudioContext | null {
  if (typeof window === "undefined") return null;

  if (audioContext) return audioContext;

  const browserWindow = window as Window & { webkitAudioContext?: typeof AudioContext };
  const AudioContextConstructor = window.AudioContext ?? browserWindow.webkitAudioContext;
  if (!AudioContextConstructor) return null;

  try {
    audioContext = new AudioContextConstructor();
    return audioContext;
  } catch {
    return null;
  }
}

/** Inicializa ou retoma o áudio durante um gesto explícito do usuário. */
export async function unlockAudioContext(): Promise<boolean> {
  const context = getAudioContext();
  if (!context) return false;

  try {
    if (context.state !== "running") {
      await context.resume();
    }
    return context.state === "running";
  } catch {
    return false;
  }
}

/** Reproduz três bipes curtos; retorna false quando o navegador bloqueia o áudio. */
export async function playTimeoutAlertSound(): Promise<boolean> {
  const context = getAudioContext();
  if (!context) return false;

  try {
    if (context.state !== "running") {
      await context.resume();
    }
    if (context.state !== "running") return false;

    const frequencies = [880, 880, 1174.66];
    const startedAt = context.currentTime + 0.05;
    const durationSeconds = 0.22;
    const intervalSeconds = 0.38;

    frequencies.forEach((frequency, index) => {
      const noteStart = startedAt + index * intervalSeconds;
      const oscillator = context.createOscillator();
      const gain = context.createGain();

      oscillator.type = "sine";
      oscillator.frequency.setValueAtTime(frequency, noteStart);
      gain.gain.setValueAtTime(0.0001, noteStart);
      gain.gain.exponentialRampToValueAtTime(0.25, noteStart + 0.025);
      gain.gain.exponentialRampToValueAtTime(0.0001, noteStart + durationSeconds);

      oscillator.connect(gain);
      gain.connect(context.destination);
      oscillator.start(noteStart);
      oscillator.stop(noteStart + durationSeconds + 0.02);
    });

    return true;
  } catch {
    return false;
  }
}
