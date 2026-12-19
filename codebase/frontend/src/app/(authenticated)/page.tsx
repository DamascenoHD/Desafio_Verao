"use client";

import { useEffect, useState } from "react";
import useSWR from "swr";
import { AlertCircle } from "lucide-react";
import { toast } from "sonner";
import { Card } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { CommunityTablesSection } from "@/components/home/CommunityTablesSection";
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
    {
      refreshInterval: 60_000,
      refreshWhenHidden: false,
      refreshWhenOffline: false,
      revalidateOnFocus: true,
    },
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
    return (
      <main className="space-y-6" aria-busy="true" aria-label="Carregando painel">
        <p className="sr-only">Carregando seu painel...</p>
        <Card className="animate-pulse rounded-xl border-slate-200 bg-white p-4 shadow-sm sm:p-6">
          <div className="grid grid-cols-1 gap-6 md:grid-cols-2">
            <div className="space-y-4">
              <div className="h-6 w-40 rounded bg-slate-200" />
              <div className="grid grid-cols-7 gap-2">
                {Array.from({ length: 35 }, (_, index) => <div key={index} className="aspect-square rounded bg-slate-100" />)}
              </div>
            </div>
            <div className="space-y-4">
              <div className="h-4 w-32 rounded bg-slate-200" />
              <div className="h-24 rounded-lg bg-slate-100" />
              <div className="h-4 w-48 rounded bg-slate-200" />
              <div className="space-y-2">
                <div className="h-10 rounded bg-slate-100" />
                <div className="h-10 rounded bg-slate-100" />
                <div className="h-10 rounded bg-slate-100" />
              </div>
            </div>
          </div>
          <div className="my-6 border-t-2 border-dashed border-slate-200" />
          <div className="space-y-3">
            <div className="h-6 w-48 rounded bg-slate-200" />
            <div className="h-12 rounded-lg bg-slate-100" />
            <div className="h-12 rounded-lg bg-slate-100" />
          </div>
        </Card>
        <div className="space-y-6">
          {Array.from({ length: 3 }, (_, index) => (
            <Card key={index} className="animate-pulse rounded-xl border-slate-200 bg-white p-5 shadow-sm sm:p-6">
              <div className="mb-4 flex items-center justify-between gap-3">
                <div className="h-6 w-64 max-w-[70%] rounded bg-slate-200" />
                <div className="h-6 w-20 rounded-full bg-slate-100" />
              </div>
              <div className="mb-4 h-4 w-72 max-w-full rounded bg-slate-100" />
              <div className="space-y-2">
                <div className="h-11 rounded bg-slate-100" />
                <div className="h-11 rounded bg-slate-100" />
                <div className="h-11 rounded bg-slate-100" />
              </div>
            </Card>
          ))}
        </div>
      </main>
    );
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
      <CommunityTablesSection
        cuiudosMetaHoje={data.cuiudosMetaHoje}
        rankingBancoHoras={data.rankingBancoHoras}
        cuiudosFracotes={data.cuiudosFracotes}
        currentUserId={data.usuario.id}
      />
      <StartStudyModal open={modalOpen} onOpenChange={setModalOpen} onRefreshDashboard={refreshDashboard} />
      <TimeoutAlertModal alerta={data.alertaTimeoutPendente} onConfirmed={refreshDashboard} />
    </>
  );
}
