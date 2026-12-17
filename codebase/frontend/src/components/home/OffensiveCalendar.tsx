import { useMemo } from "react";
import { Check, ChevronLeft, ChevronRight, ShieldAlert, Skull } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Tooltip, TooltipContent, TooltipTrigger } from "@/components/ui/tooltip";
import { formatDatePTBR, formatMinutesToHoursMinutes, formatMonthYearPTBR } from "@/lib/formatters";
import type { CalendarDay, CalendarMonth, CalendarDayStatus } from "@/types/api";

interface OffensiveCalendarProps {
  calendar: CalendarMonth;
  blocks: number;
  onMonthChange: (year: number, month: number) => void;
}

const weekdays = ["Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"];
const statusClasses: Record<CalendarDayStatus, string> = {
  VERDE: "border-green-600 bg-green-100 text-green-900",
  AMARELO: "border-yellow-600 bg-yellow-100 text-yellow-900",
  VERMELHO: "border-red-600 bg-red-100 text-red-900",
  CAVEIRA: "border-slate-900 bg-slate-800 text-slate-50",
  NEUTRO: "border-slate-200 bg-slate-100 text-slate-500",
  EM_ABERTO: "border-2 border-dashed border-red-700 bg-white font-bold text-slate-900",
};

function tooltipDescription(day: CalendarDay): string {
  const studied = formatMinutesToHoursMinutes(day.minutosEstudados);
  switch (day.status) {
    case "VERDE":
      return `Meta cumprida: ${studied} estudados`;
    case "AMARELO":
      return `Coberto pelo banco de horas (${studied} estudados)`;
    case "VERMELHO":
      return "Bloqueio de ofensiva gasto (-2h sem saldo)";
    case "CAVEIRA":
      return "Desafio perdido neste dia (saldo negativo sem bloqueio)";
    case "NEUTRO":
      return "Dia sem desconto (fim de semana / pré-início)";
    case "EM_ABERTO":
      return `Dia atual em andamento (${studied} até agora)`;
  }
}

function statusIcon(day: CalendarDay) {
  if (day.status === "VERDE") return <Check className="h-3 w-3" />;
  if (day.status === "VERMELHO") return <ShieldAlert className="h-3 w-3" />;
  if (day.status === "CAVEIRA") return <Skull className="h-3 w-3" />;
  return null;
}

export function OffensiveCalendar({ calendar, blocks, onMonthChange }: OffensiveCalendarProps) {
  const cells = useMemo(() => {
    const firstWeekday = new Date(calendar.ano, calendar.mes - 1, 1).getDay();
    const daysInMonth = new Date(calendar.ano, calendar.mes, 0).getDate();
    const byDay = new Map(calendar.dias.map((day) => [Number(day.data.slice(8, 10)), day]));
    return [
      ...Array.from({ length: firstWeekday }, () => null),
      ...Array.from({ length: daysInMonth }, (_, index) => ({
        number: index + 1,
        data: byDay.get(index + 1) ?? null,
      })),
    ];
  }, [calendar]);

  function moveMonth(delta: number) {
    const next = new Date(calendar.ano, calendar.mes - 1 + delta, 1);
    onMonthChange(next.getFullYear(), next.getMonth() + 1);
  }

  return (
    <section aria-label="Calendário mensal de ofensiva">
      <div className="mb-4 flex items-center justify-between gap-3">
        <h2 className="text-lg font-semibold text-slate-900">{formatMonthYearPTBR(calendar.ano, calendar.mes)}</h2>
        <div className="flex gap-1">
          <Button type="button" variant="outline" size="icon" className="h-8 w-8" aria-label="Mês anterior" onClick={() => moveMonth(-1)}><ChevronLeft className="h-4 w-4" /></Button>
          <Button type="button" variant="outline" size="icon" className="h-8 w-8" aria-label="Próximo mês" onClick={() => moveMonth(1)}><ChevronRight className="h-4 w-4" /></Button>
        </div>
      </div>

      <div className="grid grid-cols-7 gap-1.5 text-center">
        {weekdays.map((day) => <div key={day} className="py-1 text-xs font-medium text-slate-500">{day}</div>)}
        {cells.map((cell, index) => {
          if (!cell) return <div key={`blank-${index}`} aria-hidden="true" className="min-h-10" />;
          const dayData = cell.data;
          const status = dayData?.status ?? "NEUTRO";
          const dateString = `${calendar.ano}-${String(calendar.mes).padStart(2, "0")}-${String(cell.number).padStart(2, "0")}`;
          const detail = dayData
            ? `${formatDatePTBR(dayData.data)} · ${tooltipDescription(dayData)}`
            : `${formatDatePTBR(dateString)} · Sem registro de estudo`;
          return (
            <Tooltip key={dateString}>
              <TooltipTrigger asChild>
                <button type="button" title={detail} aria-label={detail} className={`relative flex min-h-10 items-center justify-center gap-0.5 rounded-lg border text-sm transition hover:brightness-[0.98] ${statusClasses[status]}`}>
                  <span>{cell.number}</span>
                  {dayData && statusIcon(dayData)}
                </button>
              </TooltipTrigger>
              <TooltipContent>{detail}</TooltipContent>
            </Tooltip>
          );
        })}
      </div>

      <div className="mt-4 flex flex-wrap gap-x-3 gap-y-2 text-[11px] text-slate-500">
        <span className="inline-flex items-center gap-1"><i className="h-2 w-2 rounded-full bg-green-600" />Verde: ≥ 2h</span>
        <span className="inline-flex items-center gap-1"><i className="h-2 w-2 rounded-full bg-yellow-500" />Amarelo: Banco</span>
        <span className="inline-flex items-center gap-1"><i className="h-2 w-2 rounded-full bg-red-600" />Vermelho: Bloqueio</span>
        <span className="inline-flex items-center gap-1"><i className="h-2 w-2 rounded-full bg-slate-800" />Caveira: Derrota</span>
      </div>
      <div className="mt-4 flex items-center gap-2 border-t border-slate-100 pt-3 text-sm font-semibold text-red-800">
        <ShieldAlert className="h-4 w-4" /> Bloqueios de Ofensiva: {blocks}
      </div>
    </section>
  );
}
