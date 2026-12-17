"use client";

import { useEffect, useState } from "react";
import useSWR from "swr";
import { AlertCircle, LoaderCircle } from "lucide-react";
import { toast } from "sonner";
import { Card } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { HourBankAndTopContents } from "@/components/home/HourBankAndTopContents";
import { OffensiveCalendar } from "@/components/home/OffensiveCalendar";
import { OnlineStudentsSection } from "@/components/home/OnlineStudentsSection";
import { StartStudyModal } from "@/components/home/StartStudyModal";
import { StatusBanners } from "@/components/home/StatusBanners";
import { TimeoutAlertModal } from "@/components/home/TimeoutAlertModal";
import { useAuth } from "@/contexts/AuthContext";
import { apiClient } from "@/lib/api-client";
import type { DashboardData } from "@/types/api";

export default function HomePage() {
  const now = new Date();
  const [year, setYear] = useState(now.getFullYear());
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [modalOpen, setModalOpen] = useState(false);
  const [stopping, setStopping] = useState(false);
  const { user: authUser, refreshUser, syncUser } = useAuth();
  const { data, error, isLoading, mutate } = useSWR<DashboardData>(
    ["dashboard", year, month],
    () => apiClient.dashboard.get(year, month),
    { refreshInterval: 15_000, revalidateOnFocus: true },
  );

  useEffect(() => {
    if (!data?.usuario || !authUser || authUser.id !== data.usuario.id) return;
    if (authUser.status !== data.usuario.status || authUser.bloqueios !== data.usuario.bloqueios) {
      syncUser(data.usuario);
    }
  }, [data?.usuario, authUser, syncUser]);

  async function handleStopStudy() {
    setStopping(true);
    try {
      const response = await apiClient.studies.stop();
      toast.success(response.mensagem);
      await mutate();
      try {
        await refreshUser();
      } catch {
        // O dashboard já foi atualizado; falha de sincronização do resumo não desfaz o encerramento.
      }
    } catch (requestError) {
      toast.error(requestError instanceof Error ? requestError.message : "Não foi possível finalizar o estudo.");
      await mutate().catch(() => undefined);
    } finally {
      setStopping(false);
    }
  }

  async function refreshDashboard() {
    return mutate();
  }

  function changeMonth(nextYear: number, nextMonth: number) {
    setYear(nextYear);
    setMonth(nextMonth);
  }

  if (isLoading) {
    return <div className="flex min-h-[55vh] items-center justify-center gap-2 text-sm text-slate-500"><LoaderCircle className="h-5 w-5 animate-spin" />Carregando seu painel...</div>;
  }

  if (error || !data) {
    return (
      <div role="alert" className="flex items-start gap-3 rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-800">
        <AlertCircle className="mt-0.5 h-5 w-5 shrink-0" />
        <div className="flex-1">
          <p className="font-semibold">Não foi possível carregar o painel.</p>
          <p className="mt-1">{error instanceof Error ? error.message : "Tente novamente em instantes."}</p>
          <Button type="button" variant="outline" size="sm" className="mt-3" onClick={() => void mutate()}>Tentar novamente</Button>
        </div>
      </div>
    );
  }

  const activeSession = data.sessaoAtiva;
  const students = data.alunosOnline;

  return (
    <>
      <StatusBanners user={data.usuario} activeSession={activeSession} onStopStudy={handleStopStudy} onRefreshDashboard={refreshDashboard} stopping={stopping} />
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
      <StartStudyModal open={modalOpen} onOpenChange={setModalOpen} onRefreshDashboard={refreshDashboard} />
      <TimeoutAlertModal alerta={data.alertaTimeoutPendente} onConfirmed={refreshDashboard} />
    </>
  );
}
