"use client";

import { useEffect, useRef, useState } from "react";
import { BellRing, Volume2 } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { apiClient } from "@/lib/api-client";
import { playTimeoutAlertSound, unlockAudioContext } from "@/lib/sound-alert";
import { formatMinutesToHoursMinutes } from "@/lib/formatters";
import type { TimeoutAlert } from "@/types/api";

interface TimeoutAlertModalProps {
  alerta: TimeoutAlert | null;
  onConfirmed: () => void | Promise<unknown>;
}

export function TimeoutAlertModal({ alerta, onConfirmed }: TimeoutAlertModalProps) {
  const playedSessionId = useRef<number | null>(null);
  const [soundBlocked, setSoundBlocked] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [acknowledgedSessionId, setAcknowledgedSessionId] = useState<number | null>(null);
  const alertSessionId = alerta?.sessaoId ?? null;
  const isOpen = alerta !== null && acknowledgedSessionId !== alerta.sessaoId;

  useEffect(() => {
    if (alertSessionId === null) return;

    document.title = "[TEMPO ESGOTADO] Desafio Cuiudo";
    return () => {
      document.title = "Desafio Cuiudo";
    };
  }, [alertSessionId]);

  useEffect(() => {
    if (alertSessionId === null || playedSessionId.current === alertSessionId) return;

    playedSessionId.current = alertSessionId;
    let isCurrent = true;
    void playTimeoutAlertSound().then((played) => {
      if (isCurrent) setSoundBlocked(!played);
    });

    return () => {
      isCurrent = false;
    };
  }, [alertSessionId]);

  async function handlePlaySound() {
    const unlocked = await unlockAudioContext();
    const played = unlocked && await playTimeoutAlertSound();
    setSoundBlocked(!played);
  }

  async function handleConfirm() {
    if (!alerta || confirming) return;

    setConfirming(true);
    try {
      await apiClient.studies.acknowledgeTimeout(alerta.sessaoId);
      setAcknowledgedSessionId(alerta.sessaoId);
      document.title = "Desafio Cuiudo";
      toast.success("Aviso confirmado. Você já pode iniciar uma nova sessão se desejar.");
      await Promise.resolve(onConfirmed()).catch(() => undefined);
    } catch (error) {
      toast.error(error instanceof Error ? error.message : "Não foi possível confirmar o aviso.");
    } finally {
      setConfirming(false);
    }
  }

  if (!alerta) return null;

  const messageParts = alerta.mensagem.split(alerta.conteudoNome);

  return (
    <Dialog open={isOpen}>
      <DialogContent
        className="border-red-200 shadow-2xl [&>button:last-child]:hidden"
        onPointerDownOutside={(event) => event.preventDefault()}
        onEscapeKeyDown={(event) => event.preventDefault()}
      >
        <DialogHeader className="items-center text-center">
          <div className="mb-1 flex h-14 w-14 items-center justify-center rounded-full bg-red-100 p-3 text-red-700">
            <BellRing className="h-7 w-7" />
          </div>
          <DialogTitle className="text-center text-xl text-red-800">
            Sessão encerrada automaticamente (2 horas)
          </DialogTitle>
          <DialogDescription className="text-center">
            Seu estudo foi encerrado para respeitar o limite máximo de tempo contínuo.
          </DialogDescription>
        </DialogHeader>

        <div className="space-y-3 rounded-lg border border-red-100 bg-red-50 p-4 text-sm leading-relaxed text-slate-800">
          <p>
            {messageParts.length > 1 ? (
              <>{messageParts[0]}<strong className="font-semibold text-slate-950">{alerta.conteudoNome}</strong>{messageParts.slice(1).join(alerta.conteudoNome)}</>
            ) : alerta.mensagem}
          </p>
          <p>Tempo creditado no banco de horas: <strong className="font-semibold text-slate-950">{formatMinutesToHoursMinutes(alerta.minutosCreditados)}</strong>.</p>
          <p className="font-medium text-slate-900">Caso deseje continuar estudando, inicie uma nova sessão pelo botão “Iniciar estudo”.</p>
        </div>

        {soundBlocked && (
          <div className="flex flex-col gap-2 rounded-md border border-amber-200 bg-amber-50 p-3 text-sm text-amber-900 sm:flex-row sm:items-center sm:justify-between">
            <span>Som bloqueado pelo navegador — clique para ouvir.</span>
            <Button type="button" variant="outline" size="sm" onClick={() => void handlePlaySound()}>
              <Volume2 className="h-4 w-4" />
              Ouvir alerta sonoro
            </Button>
          </div>
        )}

        <DialogFooter>
          <Button
            type="button"
            className="w-full bg-red-700 text-white hover:bg-red-800 sm:w-full"
            onClick={() => void handleConfirm()}
            disabled={confirming}
          >
            {confirming ? "Confirmando..." : "Entendi"}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
