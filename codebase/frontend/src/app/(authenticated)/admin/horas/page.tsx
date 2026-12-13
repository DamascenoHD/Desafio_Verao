"use client";

import { useState } from "react";
import type { FormEvent } from "react";
import useSWR from "swr";
import { AlertTriangle, Clock3, LoaderCircle, ScrollText } from "lucide-react";
import { toast } from "sonner";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { apiClient } from "@/lib/api-client";
import { formatDateTimePTBR } from "@/lib/formatters";
import type { AdminSession, AuditLogItem, UserSummary } from "@/types/api";

type SessionAction = "force-stop" | "remove-hours";

function SessionStatusBadge({ status }: { status: AdminSession["status"] }) {
  const labels: Record<AdminSession["status"], string> = {
    EM_ANDAMENTO: "Em andamento",
    FINALIZADA_MANUAL: "Manual",
    FINALIZADA_TIMEOUT_2H: "Limite de 2 horas",
    FINALIZADA_ADMIN: "Encerrada pelo administrador",
    AJUSTADA_ADMIN: "Ajustada pelo administrador",
  };
  const classes = status === "EM_ANDAMENTO" ? "border-emerald-200 bg-emerald-50 text-emerald-800" : "border-slate-200 bg-slate-100 text-slate-700";
  return <Badge className={classes}>{labels[status]}</Badge>;
}

function AuditLabel({ log }: { log: AuditLogItem }) {
  const labels: Record<string, string> = {
    ADMIN_GRANT: "Concessão de bloqueios",
    ADMIN_REACTIVATION_RESET: "Reativação de usuário",
    ADMIN_FORCE_STOP: "Encerramento de sessão",
    ADMIN_REMOVE_HOURS: "Remoção de horas",
  };
  return <span>{labels[log.tipoAcao] ?? log.tipoAcao.replace(/_/g, " ")}</span>;
}

export default function AdminHoursPage() {
  const [selectedUserId, setSelectedUserId] = useState("todos");
  const [action, setAction] = useState<SessionAction | null>(null);
  const [selectedSession, setSelectedSession] = useState<AdminSession | null>(null);
  const [minutes, setMinutes] = useState("30");
  const [reason, setReason] = useState("");
  const [saving, setSaving] = useState(false);

  const { data: users } = useSWR<UserSummary[]>("admin-hours-users", () => apiClient.admin.listUsers());
  const userId = selectedUserId === "todos" ? undefined : Number(selectedUserId);
  const { data: sessions, error: sessionsError, isLoading: sessionsLoading, mutate: mutateSessions } = useSWR(
    ["admin-sessions", userId],
    () => apiClient.admin.listSessions({ userId }),
  );
  const { data: auditLogs, error: auditError, isLoading: auditLoading } = useSWR<AuditLogItem[]>("admin-audit-logs", () => apiClient.admin.listAuditLogs());

  function openAction(nextAction: SessionAction, session: AdminSession) {
    setAction(nextAction);
    setSelectedSession(session);
    setMinutes(nextAction === "force-stop" ? "30" : String(Math.max(1, Math.min(session.minutosRemoviveis, 120))));
    setReason("");
  }

  function closeDialog() {
    setAction(null);
    setSelectedSession(null);
    setReason("");
  }

  async function submitAction(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!selectedSession || !action) return;
    const quantity = Number(minutes);
    const max = action === "force-stop" ? 120 : Math.min(selectedSession.minutosRemoviveis, 120);
    if (!Number.isInteger(quantity) || quantity < (action === "force-stop" ? 0 : 1) || quantity > max || reason.trim().length < 3) {
      toast.error(action === "force-stop" ? "Informe minutos entre 0 e 120 e um motivo válido." : `Informe minutos entre 1 e ${max} e um motivo válido.`);
      return;
    }
    setSaving(true);
    try {
      if (action === "force-stop") {
        const response = await apiClient.admin.forceStopSession(selectedSession.sessaoId, { minutosMantidos: quantity, motivo: reason.trim() });
        await mutateSessions((current) => (current ?? []).map((session) => session.sessaoId === selectedSession.sessaoId ? {
          ...session,
          status: "FINALIZADA_ADMIN",
          finalizadaEm: new Date().toISOString(),
          minutosCreditados: quantity,
          minutosRemoviveis: quantity,
        } : session), { revalidate: false });
        toast.success(response.mensagem);
      } else {
        const response = await apiClient.admin.removeHours(selectedSession.sessaoId, { minutosRemover: quantity, motivo: reason.trim() });
        await mutateSessions((current) => (current ?? []).map((session) => session.sessaoId === selectedSession.sessaoId ? {
          ...session,
          status: "AJUSTADA_ADMIN",
          minutosRemovidos: session.minutosRemovidos + quantity,
          minutosRemoviveis: Math.max(0, session.minutosRemoviveis - quantity),
        } : session), { revalidate: false });
        toast.success(response.mensagem);
      }
      closeDialog();
    } catch (requestError) {
      toast.error(requestError instanceof Error ? requestError.message : "Não foi possível concluir o ajuste.");
    } finally {
      setSaving(false);
    }
  }

  const rows = sessions ?? [];

  return (
    <div className="space-y-6">
      <div><h1 className="text-2xl font-bold tracking-tight text-slate-900">Remoção de Horas e Sessões</h1><p className="mt-1 text-sm text-slate-600">Encerre sessões esquecidas abertas ou remova horas creditadas indevidamente.</p></div>

      <Card className="border-slate-200 p-4 shadow-sm">
        <div className="flex flex-col gap-2 sm:max-w-xs"><Label htmlFor="session-user-filter">Filtrar por usuário</Label><Select value={selectedUserId} onValueChange={setSelectedUserId}><SelectTrigger id="session-user-filter"><SelectValue placeholder="Todos os usuários" /></SelectTrigger><SelectContent><SelectItem value="todos">Todos os usuários</SelectItem>{(users ?? []).filter((user) => user.perfil !== "MASTER").map((user) => <SelectItem key={user.id} value={String(user.id)}>{user.nomeExibicao}</SelectItem>)}</SelectContent></Select></div>
      </Card>

      <Card className="overflow-hidden border-slate-200 shadow-sm">
        <div className="flex items-center gap-2 border-b border-slate-100 px-4 py-3"><Clock3 className="h-4 w-4 text-slate-500" /><h2 className="text-sm font-semibold text-slate-900">Sessões de estudo</h2></div>
        {sessionsLoading ? <div className="flex items-center justify-center gap-2 p-10 text-sm text-slate-500"><LoaderCircle className="h-4 w-4 animate-spin" />Carregando sessões...</div> : sessionsError ? <div className="p-6 text-sm text-red-700">{sessionsError.message}</div> : rows.length === 0 ? <div className="p-8 text-center text-sm text-slate-500">Nenhuma sessão encontrada.</div> : (
          <Table>
            <TableHeader><TableRow className="bg-slate-50 hover:bg-slate-50"><TableHead>Aluno / Conteúdo</TableHead><TableHead>Início</TableHead><TableHead>Status</TableHead><TableHead>Creditado</TableHead><TableHead>Removido</TableHead><TableHead>Disponível</TableHead><TableHead className="text-right">Ações</TableHead></TableRow></TableHeader>
            <TableBody>{rows.map((session) => (
              <TableRow key={session.sessaoId} className={session.status === "EM_ANDAMENTO" ? "bg-emerald-50/30" : undefined}>
                <TableCell><p className="font-semibold text-slate-900">{session.usuarioNome}</p><p className="text-xs text-slate-500">{session.conteudoNome}</p></TableCell>
                <TableCell className="whitespace-nowrap text-xs text-slate-600">{formatDateTimePTBR(session.iniciadaEm)}</TableCell>
                <TableCell><SessionStatusBadge status={session.status} /></TableCell>
                <TableCell className="whitespace-nowrap font-mono tabular-nums">{session.minutosCreditados} min</TableCell>
                <TableCell className="whitespace-nowrap font-mono tabular-nums">{session.minutosRemovidos} min</TableCell>
                <TableCell className="whitespace-nowrap font-mono font-semibold tabular-nums">{session.minutosRemoviveis} min</TableCell>
                <TableCell><div className="flex justify-end gap-1.5">{session.status === "EM_ANDAMENTO" ? <Button size="sm" variant="outline" className="border-red-200 text-red-700 hover:bg-red-50" onClick={() => openAction("force-stop", session)}>Encerrar Sessão</Button> : session.minutosRemoviveis > 0 && <Button size="sm" variant="outline" className="border-red-200 text-red-700 hover:bg-red-50" onClick={() => openAction("remove-hours", session)}>Remover Horas</Button>}</div></TableCell>
              </TableRow>
            ))}</TableBody>
          </Table>
        )}
      </Card>

      <Card className="overflow-hidden border-slate-200 shadow-sm">
        <div className="flex items-center gap-2 border-b border-slate-100 px-4 py-3"><ScrollText className="h-4 w-4 text-slate-500" /><h2 className="text-sm font-semibold text-slate-900">Histórico de Ajustes Administrativos</h2></div>
        {auditLoading ? <div className="flex items-center justify-center gap-2 p-8 text-sm text-slate-500"><LoaderCircle className="h-4 w-4 animate-spin" />Carregando histórico...</div> : auditError ? <div className="p-6 text-sm text-red-700">{auditError.message}</div> : (auditLogs ?? []).length === 0 ? <div className="p-8 text-center text-sm text-slate-500">Nenhum ajuste registrado.</div> : (
          <Table>
            <TableHeader><TableRow className="bg-slate-50 hover:bg-slate-50"><TableHead>Data / Hora</TableHead><TableHead>Administrador</TableHead><TableHead>Ação / Usuário alvo</TableHead><TableHead>Variação</TableHead><TableHead>Motivo</TableHead></TableRow></TableHeader>
            <TableBody>{(auditLogs ?? []).map((log) => (
              <TableRow key={log.id}>
                <TableCell className="whitespace-nowrap text-xs text-slate-600">{formatDateTimePTBR(log.criadoEm)}</TableCell>
                <TableCell className="text-sm">{log.adminNome}</TableCell>
                <TableCell><p className="text-sm font-medium text-slate-900"><AuditLabel log={log} /></p><p className="text-xs text-slate-500">{log.usuarioAlvoNome}</p></TableCell>
                <TableCell className="whitespace-nowrap text-xs text-slate-700">{log.deltaMinutos !== 0 ? `${log.deltaMinutos > 0 ? "+" : ""}${log.deltaMinutos} min` : "—"}{log.deltaBloqueios !== 0 ? ` · ${log.deltaBloqueios > 0 ? "+" : ""}${log.deltaBloqueios} bloqueio(s)` : ""}</TableCell>
                <TableCell className="max-w-56 text-xs text-slate-600">{log.motivo}</TableCell>
              </TableRow>
            ))}</TableBody>
          </Table>
        )}
      </Card>

      <Dialog open={Boolean(action)} onOpenChange={(open) => !open && closeDialog()}>
        <DialogContent>
          {action === "force-stop" ? (
            <>
              <DialogHeader><DialogTitle className="flex items-center gap-2"><AlertTriangle className="h-5 w-5 text-red-700" />Encerrar sessão</DialogTitle><DialogDescription>Informe quantos minutos válidos devem ser mantidos para {selectedSession?.usuarioNome} — {selectedSession?.conteudoNome}.</DialogDescription></DialogHeader>
              <form onSubmit={submitAction} className="space-y-4">
                <div className="space-y-1.5"><Label htmlFor="minutes-kept">Minutos válidos a manter (0 a 120)</Label><Input id="minutes-kept" type="number" min={0} max={120} required value={minutes} onChange={(event) => setMinutes(event.target.value)} /></div>
                <div className="space-y-1.5"><Label htmlFor="force-reason">Motivo obrigatório</Label><Input id="force-reason" minLength={3} maxLength={255} required value={reason} onChange={(event) => setReason(event.target.value)} placeholder="Informe a justificativa" /></div>
                <DialogFooter><Button type="button" variant="outline" onClick={closeDialog}>Cancelar</Button><Button type="submit" disabled={saving} className="bg-red-700 text-white hover:bg-red-800">{saving ? "Encerrando..." : "Encerrar sessão"}</Button></DialogFooter>
              </form>
            </>
          ) : action === "remove-hours" ? (
            <>
              <DialogHeader><DialogTitle>Remover horas</DialogTitle><DialogDescription>Esta sessão possui {selectedSession?.minutosRemoviveis} minuto(s) disponíveis para remoção.</DialogDescription></DialogHeader>
              <form onSubmit={submitAction} className="space-y-4">
                <div className="space-y-1.5"><Label htmlFor="minutes-remove">Minutos a remover (1 até {Math.min(selectedSession?.minutosRemoviveis ?? 0, 120)})</Label><Input id="minutes-remove" type="number" min={1} max={Math.min(selectedSession?.minutosRemoviveis ?? 0, 120)} required value={minutes} onChange={(event) => setMinutes(event.target.value)} /></div>
                <div className="space-y-1.5"><Label htmlFor="remove-reason">Motivo obrigatório</Label><Input id="remove-reason" minLength={3} maxLength={255} required value={reason} onChange={(event) => setReason(event.target.value)} placeholder="Informe a justificativa" /></div>
                <DialogFooter><Button type="button" variant="outline" onClick={closeDialog}>Cancelar</Button><Button type="submit" disabled={saving} className="bg-red-700 text-white hover:bg-red-800">{saving ? "Removendo..." : "Remover horas"}</Button></DialogFooter>
              </form>
            </>
          ) : null}
        </DialogContent>
      </Dialog>
    </div>
  );
}
