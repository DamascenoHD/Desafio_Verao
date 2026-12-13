import { Award } from "lucide-react";
import { formatMinutesToHoursMinutes } from "@/lib/formatters";
import type { TopContent } from "@/types/api";

interface HourBankAndTopContentsProps {
  balanceMinutes: number;
  topContents: TopContent[];
}

const medalClasses = ["bg-amber-100 text-amber-800", "bg-slate-200 text-slate-700", "bg-orange-100 text-orange-800"];

export function HourBankAndTopContents({ balanceMinutes, topContents }: HourBankAndTopContentsProps) {
  return (
    <div className="space-y-5">
      <section className="rounded-lg border border-slate-200 bg-slate-50 p-4">
        <p className="text-xs font-semibold tracking-wider text-slate-500">BANCO DE HORAS</p>
        <p className={`mt-1 font-mono text-3xl font-bold tabular-nums ${balanceMinutes < 0 ? "text-red-700" : "text-slate-900"}`}>
          {formatMinutesToHoursMinutes(balanceMinutes)}
        </p>
        <p className="mt-1 text-xs leading-relaxed text-slate-500">Desconto automático de 2h em dias úteis às 23:59:59.</p>
      </section>

      <section>
        <h2 className="mb-3 text-base font-semibold text-slate-900">Conteúdos mais estudados:</h2>
        {topContents.length === 0 ? (
          <p className="rounded-lg border border-dashed border-slate-200 p-4 text-sm text-slate-500">Você ainda não registrou horas de estudo.</p>
        ) : (
          <ol className="space-y-2">
            {topContents.slice(0, 3).map((item, index) => (
              <li key={`${item.posicao}-${item.conteudoId}`} className="flex items-center gap-3 rounded-lg border border-slate-200 bg-white px-3 py-2.5">
                <span className={`flex h-7 w-7 shrink-0 items-center justify-center rounded-full ${medalClasses[index] ?? "bg-slate-100 text-slate-600"}`}><Award className="h-4 w-4" /></span>
                <div className="min-w-0 flex-1">
                  <p className="text-xs text-slate-500">{item.posicao}º Lugar</p>
                  <p className="truncate text-sm font-semibold text-slate-900">{item.conteudoNome}</p>
                </div>
                <span className="shrink-0 font-mono text-sm font-medium tabular-nums text-slate-700">{item.tempoFormatado || formatMinutesToHoursMinutes(item.minutosTotais)}</span>
              </li>
            ))}
          </ol>
        )}
      </section>
    </div>
  );
}
