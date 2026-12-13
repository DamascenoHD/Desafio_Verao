"use client";

import { useState } from "react";
import useSWR from "swr";
import { AlertCircle, LoaderCircle } from "lucide-react";
import { toast } from "sonner";
import { Card } from "@/components/ui/card";
import { HourBankAndTopContents } from "@/components/home/HourBankAndTopContents";
import { OffensiveCalendar } from "@/components/home/OffensiveCalendar";
import { OnlineStudentsSection } from "@/components/home/OnlineStudentsSection";
import { StartStudyModal } from "@/components/home/StartStudyModal";
import { StatusBanners } from "@/components/home/StatusBanners";
import { apiClient } from "@/lib/api-client";
import type { ActiveSession, DashboardData, OnlineStudent } from "@/types/api";

export default function HomePage() {
  const now = new Date();
  const [year, setYear] = useState(now.getFullYear());
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [sessionOverride, setSessionOverride] = useState<ActiveSession | null | undefined>(undefined);
  const [modalOpen, setModalOpen] = useState(false);
  const [stopping, setStopping] = useState(false);
  const { data, error, isLoading } = useSWR<DashboardData>(["dashboard", year, month], () => apiClient.dashboard.get(year, month));

  const activeSession = sessionOverride === undefined ? (data?.sessaoAtiva ?? null) : sessionOverride;
  const students: OnlineStudent[] = data
    ? [
        ...(activeSession
          ? [{
              sessaoId: activeSession.id,
              usuarioId: data.usuario.id,
              nomeExibicao: data.usuario.nomeExibicao,
              conteudoNome: activeSession.conteudoNome,
              iniciadaEm: activeSession.iniciadaEm,
              minutosDecorridos: activeSession.minutosDecorridos,
              tempoFormatado: activeSession.tempoFormatado,
            }]
          : []),
        ...data.alunosOnline.filter((student) => student.usuarioId !== data.usuario.id),
      ]
    : [];

  async function handleStopStudy() {
    setStopping(true);
    try {
      const response = await apiClient.studies.stop();
      setSessionOverride(null);
      toast.success(response.mensagem || "Estudo finalizado com sucesso.");
    } catch (requestError) {
      toast.error(requestError instanceof Error ? requestError.message : "Não foi possível finalizar o estudo.");
    } finally {
      setStopping(false);
    }
  }

  function handleStarted(session: ActiveSession) {
    setSessionOverride(session);
  }

  function changeMonth(nextYear: number, nextMonth: number) {
    setYear(nextYear);
    setMonth(nextMonth);
  }

  if (isLoading) {
    return <div className="flex min-h-[55vh] items-center justify-center gap-2 text-sm text-slate-500"><LoaderCircle className="h-5 w-5 animate-spin" />Carregando seu painel...</div>;
  }

  if (error || !data) {
    return <div role="alert" className="flex items-start gap-3 rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-800"><AlertCircle className="mt-0.5 h-5 w-5 shrink-0" /><div><p className="font-semibold">Não foi possível carregar o painel.</p><p className="mt-1">{error instanceof Error ? error.message : "Tente novamente em instantes."}</p></div></div>;
  }

  return (
    <>
      <StatusBanners user={data.usuario} activeSession={activeSession} onStopStudy={handleStopStudy} stopping={stopping} />
      <Card className="rounded-xl border-slate-200 bg-white p-4 shadow-sm sm:p-6">
        <div className="grid grid-cols-1 items-start gap-6 md:grid-cols-12">
          <div className="md:col-span-6">
            <OffensiveCalendar calendar={data.calendario} blocks={data.usuario.bloqueios} onMonthChange={changeMonth} />
          </div>
          <div className="md:col-span-6">
            <HourBankAndTopContents balanceMinutes={data.usuario.saldoMinutos} topContents={data.topConteudos} />
          </div>
        </div>
        <div className="my-6 border-t-2 border-dashed border-slate-300" />
        <OnlineStudentsSection
          students={students}
          user={data.usuario}
          activeSession={activeSession}
          onStart={() => setModalOpen(true)}
          onStop={handleStopStudy}
          stopping={stopping}
        />
      </Card>
      <StartStudyModal open={modalOpen} onOpenChange={setModalOpen} onStarted={handleStarted} />
    </>
  );
}
