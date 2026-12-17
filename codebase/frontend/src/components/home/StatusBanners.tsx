"use client";

import { useEffect, useRef } from "react";
import { AlertTriangle, Clock3, Skull, Volume2 } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { unlockAudioContext, playTimeoutAlertSound } from "@/lib/sound-alert";
import type { ActiveSession, UserSummary } from "@/types/api";
import { formatDatePTBR, formatDateTimePTBR, formatMinutesToHHMM } from "@/lib/formatters";
import { useElapsedMinutes } from "@/hooks/useElapsedMinutes";

interface StatusBannersProps {
  user: UserSummary;
  activeSession: ActiveSession | null;
  onStopStudy: () => void;
  onRefreshDashboard: () => Promise<unknown>;
  stopping?: boolean;
}

function ActiveStudyBanner({
  activeSession,
  onStopStudy,
  onRefreshDashboard,
  stopping,
}: {
  activeSession: ActiveSession;
  onStopStudy: () => void;
  onRefreshDashboard: () => Promise<unknown>;
  stopping: boolean;
}) {
  const elapsedMinutes = useElapsedMinutes(activeSession.iniciadaEm, activeSession.limiteEm);
  const refreshAttempts = useRef<{ sessionId: number; count: number }>({ sessionId: activeSession.id, count: 0 });
  const refreshCallback = useRef(onRefreshDashboard);
  refreshCallback.current = onRefreshDashboard;

  const limitMillis = Date.parse(activeSession.limiteEm);
  const startedMillis = Date.parse(activeSession.iniciadaEm);
  const durationMillis = limitMillis - startedMillis;
  const progress = Number.isFinite(durationMillis) && durationMillis > 0
    ? Math.max(0, Math.min(((Date.now() - startedMillis) / durationMillis) * 100, 100))
    : 0;
  const remainingMinutes = Number.isFinite(limitMillis)
    ? Math.max(0, Math.ceil((limitMillis - Date.now()) / 60_000))
    : 120;
  const isNearLimit = remainingMinutes < 10;

  useEffect(() => {
    if (refreshAttempts.current.sessionId !== activeSession.id) {
      refreshAttempts.current = { sessionId: activeSession.id, count: 0 };
    }

    let timer: ReturnType<typeof setTimeout> | undefined;
    const refreshAfterLimit = () => {
      if (refreshAttempts.current.count >= 2) return;
      refreshAttempts.current.count += 1;
      void Promise.resolve(refreshCallback.current()).catch(() => undefined).finally(() => {
        if (refreshAttempts.current.count < 2) {
          timer = setTimeout(refreshAfterLimit, 2_000);
        }
      });
    };

    const refreshAt = Date.parse(activeSession.limiteEm) + 1_000;
    const delay = Number.isFinite(refreshAt) ? Math.max(0, refreshAt - Date.now()) : 0;
    timer = setTimeout(refreshAfterLimit, delay);
    return () => {
      if (timer !== undefined) clearTimeout(timer);
    };
  }, [activeSession.id, activeSession.limiteEm]);

  async function handleTestSound() {
    const unlocked = await unlockAudioContext();
    const played = unlocked && await playTimeoutAlertSound();
    if (played) {
      toast.success("Aviso sonoro habilitado para o encerramento de 2 horas.");
    } else {
      toast.error("Não foi possível reproduzir o som. Verifique as permissões de áudio do navegador.");
    }
  }

  return (
    <section className="mb-6 flex flex-col gap-4 rounded-lg border border-emerald-300 bg-emerald-50 p-4 sm:flex-row sm:items-center sm:justify-between" aria-live="polite">
      <div className="min-w-0 flex-1">
        <div className="flex flex-wrap items-center gap-2">
          <span className="relative flex h-2.5 w-2.5">
            <span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-emerald-500 opacity-50" />
            <span className="relative inline-flex h-2.5 w-2.5 rounded-full bg-emerald-600" />
          </span>
          <p className="text-sm font-semibold text-emerald-950">Estudando agora: {activeSession.conteudoNome}</p>
          <span className="font-mono text-sm font-bold tabular-nums text-emerald-900">
            {formatMinutesToHHMM(elapsedMinutes)}
          </span>
        </div>
        <div className={`mt-3 h-2 overflow-hidden rounded-full ${isNearLimit ? "bg-amber-100" : "bg-emerald-100"}`} role="progressbar" aria-label="Progresso da sessão" aria-valuemin={0} aria-valuemax={100} aria-valuenow={Math.round(progress)}>
          <div className={`h-full transition-all ${isNearLimit ? "bg-amber-600" : "bg-emerald-600"}`} style={{ width: `${progress}%` }} />
        </div>
        <p className={`mt-1 flex items-center gap-1 text-xs ${isNearLimit ? "text-amber-900" : "text-emerald-800"}`}>
          {isNearLimit ? <AlertTriangle className="h-3.5 w-3.5" /> : <Clock3 className="h-3.5 w-3.5" />}
          {isNearLimit
            ? `Faltam ${remainingMinutes} min para o encerramento automático de 2h`
            : `Limite da sessão: ${formatDateTimePTBR(activeSession.limiteEm)}.`}
        </p>
        <Button type="button" variant="ghost" size="sm" className="mt-1 h-8 px-2 text-emerald-900 hover:bg-emerald-100 hover:text-emerald-950" onClick={() => void handleTestSound()}>
          <Volume2 className="h-4 w-4" />
          Testar som
        </Button>
      </div>
      <Button onClick={onStopStudy} disabled={stopping} className="shrink-0 bg-slate-900 text-white hover:bg-slate-800">
        {stopping ? "Finalizando..." : "Finalizar estudo"}
      </Button>
    </section>
  );
}

export function StatusBanners({
  user,
  activeSession,
  onStopStudy,
  onRefreshDashboard,
  stopping = false,
}: StatusBannersProps) {
  return (
    <div className="space-y-4">
      {user.status === "ELIMINADO" && (
        <section className="mb-6 flex gap-3 rounded-lg border-l-4 border-red-600 bg-slate-900 p-4 text-white" role="status">
          <Skull className="mt-0.5 h-6 w-6 shrink-0 text-red-300" />
          <div>
            <h2 className="font-semibold">Você foi eliminado do desafio</h2>
            <p className="mt-1 text-sm leading-relaxed text-slate-200">
              Seu banco de horas ficou negativo sem bloqueios disponíveis em {user.dataEliminacao ? formatDatePTBR(user.dataEliminacao) : "data não informada"}. Você pode continuar acompanhando seu histórico e os colegas estudando, mas não pode mais iniciar novos estudos.
            </p>
          </div>
        </section>
      )}

      {activeSession && (
        <ActiveStudyBanner
          activeSession={activeSession}
          onStopStudy={onStopStudy}
          onRefreshDashboard={onRefreshDashboard}
          stopping={stopping}
        />
      )}
    </div>
  );
}
