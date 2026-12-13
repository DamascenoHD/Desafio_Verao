import { AlertTriangle, Clock3, Skull } from "lucide-react";
import { Button } from "@/components/ui/button";
import type { ActiveSession, UserSummary } from "@/types/api";
import { formatDatePTBR } from "@/lib/formatters";

interface StatusBannersProps {
  user: UserSummary;
  activeSession: ActiveSession | null;
  onStopStudy: () => void;
  stopping?: boolean;
}

export function StatusBanners({ user, activeSession, onStopStudy, stopping = false }: StatusBannersProps) {
  return (
    <div className="space-y-4">
      {user.status === "ELIMINADO" && (
        <section className="mb-6 flex gap-3 rounded-lg border-l-4 border-red-600 bg-slate-900 p-4 text-white" role="status">
          <Skull className="mt-0.5 h-6 w-6 shrink-0 text-red-300" />
          <div>
            <h2 className="font-semibold">Você foi eliminado do desafio</h2>
            <p className="mt-1 text-sm leading-relaxed text-slate-200">
              Seu banco de horas ficou negativo sem bloqueios disponíveis em {formatDatePTBR(user.dataEliminacao ?? new Date().toISOString())}. Você pode continuar acompanhando seu histórico e os colegas estudando, mas não pode mais iniciar novos estudos.
            </p>
          </div>
        </section>
      )}

      {activeSession && (
        <section className="mb-6 flex flex-col gap-4 rounded-lg border border-emerald-300 bg-emerald-50 p-4 sm:flex-row sm:items-center sm:justify-between" aria-live="polite">
          <div className="min-w-0 flex-1">
            <div className="flex flex-wrap items-center gap-2">
              <span className="relative flex h-2.5 w-2.5"><span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-emerald-500 opacity-50" /><span className="relative inline-flex h-2.5 w-2.5 rounded-full bg-emerald-600" /></span>
              <p className="text-sm font-semibold text-emerald-950">Estudando agora: {activeSession.conteudoNome}</p>
              <span className="font-mono text-sm font-bold tabular-nums text-emerald-900">{activeSession.tempoFormatado}</span>
            </div>
            <div className="mt-3 h-2 overflow-hidden rounded-full bg-emerald-100">
              <div className="h-full rounded-full bg-emerald-600 transition-all" style={{ width: `${Math.min((activeSession.minutosDecorridos / 120) * 100, 100)}%` }} />
            </div>
            <p className="mt-1 flex items-center gap-1 text-xs text-emerald-800">
              {activeSession.minutosDecorridos >= 110 ? <AlertTriangle className="h-3.5 w-3.5" /> : <Clock3 className="h-3.5 w-3.5" />}
              {activeSession.minutosDecorridos >= 110 ? "A sessão está próxima do limite de 2 horas." : "Limite demonstrativo da sessão: 02:00."}
            </p>
          </div>
          <Button onClick={onStopStudy} disabled={stopping} className="shrink-0 bg-slate-900 text-white hover:bg-slate-800">
            {stopping ? "Finalizando..." : "Finalizar estudo"}
          </Button>
        </section>
      )}
    </div>
  );
}
