"use client";

import { useEffect, useState } from "react";
import useSWR from "swr";
import { Clock3, LoaderCircle } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { apiClient, ApiClientError } from "@/lib/api-client";
import { unlockAudioContext } from "@/lib/sound-alert";
import type { ContentItem } from "@/types/api";

interface StartStudyModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  onRefreshDashboard: () => Promise<unknown>;
}

export function StartStudyModal({ open, onOpenChange, onRefreshDashboard }: StartStudyModalProps) {
  const [selectedContentId, setSelectedContentId] = useState<string>("");
  const [submitting, setSubmitting] = useState(false);
  const [refreshingOnOpen, setRefreshingOnOpen] = useState(false);
  const { data, error, isLoading, mutate: refreshContents } = useSWR<ContentItem[]>(
    open ? "study-contents" : null,
    () => apiClient.contents.list(),
    { revalidateOnMount: true },
  );
  const contents = (data ?? []).filter((item) => item.ativo);

  useEffect(() => {
    if (!open) return;
    let isCurrentOpen = true;
    setRefreshingOnOpen(true);
    void refreshContents()
      .catch(() => undefined)
      .finally(() => {
        if (isCurrentOpen) setRefreshingOnOpen(false);
      });
    return () => {
      isCurrentOpen = false;
    };
  }, [open, refreshContents]);

  function handleOpenChange(nextOpen: boolean) {
    if (!nextOpen && !submitting) {
      setSelectedContentId("");
    }
    onOpenChange(nextOpen);
  }

  async function handleStart() {
    const contentId = Number(selectedContentId);
    if (!contentId) {
      toast.error("Selecione um conteúdo para iniciar o estudo.");
      return;
    }
    // O desbloqueio precisa ocorrer diretamente no gesto do clique do usuário.
    void unlockAudioContext();
    setSubmitting(true);
    try {
      await apiClient.studies.start({ contentId });
      setSelectedContentId("");
      onOpenChange(false);
      toast.success("Sessão de estudo iniciada!");
      await onRefreshDashboard().catch(() => undefined);
    } catch (requestError) {
      toast.error(requestError instanceof Error ? requestError.message : "Não foi possível iniciar o estudo.");
      if (requestError instanceof ApiClientError && (requestError.status === 403 || requestError.status === 409)) {
        await onRefreshDashboard().catch(() => undefined);
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Dialog open={open} onOpenChange={handleOpenChange}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Iniciar nova sessão de estudo</DialogTitle>
          <DialogDescription>Selecione o conteúdo que você irá estudar agora.</DialogDescription>
        </DialogHeader>

        {isLoading || refreshingOnOpen ? (
          <div className="flex items-center justify-center gap-2 py-8 text-sm text-slate-500"><LoaderCircle className="h-4 w-4 animate-spin" />Carregando conteúdos...</div>
        ) : error ? (
          <div className="space-y-2 rounded-md border border-red-200 bg-red-50 p-3 text-sm text-red-700">
            <p>{error.message}</p>
            <Button type="button" variant="outline" size="sm" onClick={() => void refreshContents()}>Tentar novamente</Button>
          </div>
        ) : contents.length === 0 ? (
          <div className="rounded-md border border-dashed border-slate-200 p-4 text-sm text-slate-600">Nenhum conteúdo cadastrado ainda. Solicite ao administrador.</div>
        ) : (
          <div className="space-y-2">
            {contents.map((content) => (
              <button key={content.id} type="button" onClick={() => setSelectedContentId(String(content.id))} className={`flex w-full items-center gap-3 rounded-lg border p-3 text-left text-sm transition ${selectedContentId === String(content.id) ? "border-red-700 bg-red-50 text-red-900 ring-1 ring-red-700" : "border-slate-200 bg-white text-slate-800 hover:border-slate-300 hover:bg-slate-50"}`}>
                <span className={`flex h-4 w-4 items-center justify-center rounded-full border ${selectedContentId === String(content.id) ? "border-red-700" : "border-slate-400"}`}>{selectedContentId === String(content.id) && <span className="h-2 w-2 rounded-full bg-red-700" />}</span>
                <span className="font-medium">{content.nome}</span>
              </button>
            ))}
          </div>
        )}

        <div className="flex gap-2 rounded-md border border-amber-200 bg-amber-50 p-3 text-xs leading-relaxed text-amber-900">
          <Clock3 className="mt-0.5 h-4 w-4 shrink-0" />
          <p>Sessões são encerradas automaticamente após 2 horas contínuas com aviso visual e sonoro.</p>
        </div>
        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>Cancelar</Button>
          <Button type="button" className="bg-red-700 text-white hover:bg-red-800" onClick={handleStart} disabled={!selectedContentId || contents.length === 0 || submitting || isLoading}>
            {submitting && <LoaderCircle className="h-4 w-4 animate-spin" />}
            {submitting ? "Iniciando..." : "Confirmar início"}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
