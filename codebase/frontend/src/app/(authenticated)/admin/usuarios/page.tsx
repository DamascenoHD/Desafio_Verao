"use client";

import { useState } from "react";
import type { FormEvent } from "react";
import useSWR from "swr";
import { AlertTriangle, LoaderCircle, Plus, Search, Skull, ShieldPlus } from "lucide-react";
import { toast } from "sonner";
import { AlertDialog, AlertDialogAction, AlertDialogCancel, AlertDialogContent, AlertDialogDescription, AlertDialogFooter, AlertDialogHeader, AlertDialogTitle } from "@/components/ui/alert-dialog";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { apiClient } from "@/lib/api-client";
import { formatMinutesToHoursMinutes } from "@/lib/formatters";
import type { UserSummary } from "@/types/api";

type StatusFilter = "TODOS" | "ATIVO" | "ELIMINADO";
type UserDialog = { kind: "new" } | { kind: "blocks" | "reactivate"; user: UserSummary } | null;

function UserStatus({ status }: { status: UserSummary["status"] }) {
  if (status === "ELIMINADO") return <Badge className="border-slate-700 bg-slate-800 text-white"><Skull className="mr-1 h-3 w-3" />Eliminado</Badge>;
  if (status === "REMOVIDO") return <Badge variant="secondary">Removido</Badge>;
  return <Badge className="border-emerald-200 bg-emerald-50 text-emerald-800"><span className="mr-1 h-1.5 w-1.5 rounded-full bg-emerald-600" />Ativo</Badge>;
}

export default function AdminUsersPage() {
  const [statusFilter, setStatusFilter] = useState<StatusFilter>("TODOS");
  const [search, setSearch] = useState("");
  const [dialog, setDialog] = useState<UserDialog>(null);
  const [deleteTarget, setDeleteTarget] = useState<UserSummary | null>(null);
  const [saving, setSaving] = useState(false);
  const [newUsername, setNewUsername] = useState("");
  const [newDisplayName, setNewDisplayName] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [blocksAmount, setBlocksAmount] = useState("1");
  const [extraBlocks, setExtraBlocks] = useState("0");
  const [reason, setReason] = useState("");
  const statusParam = statusFilter === "TODOS" ? undefined : statusFilter;
  const { data: users, error, isLoading, mutate } = useSWR(
    ["admin-users", statusParam, search],
    () => apiClient.admin.listUsers({ status: statusParam, busca: search.trim() || undefined }),
  );

  function resetDialog() {
    setDialog(null);
    setReason("");
    setBlocksAmount("1");
    setExtraBlocks("0");
    setNewUsername("");
    setNewDisplayName("");
    setNewPassword("");
  }

  async function handleDialogSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!dialog) return;
    setSaving(true);
    try {
      if (dialog.kind === "new") {
        const created = await apiClient.admin.createUser({ username: newUsername.trim(), nomeExibicao: newDisplayName.trim(), password: newPassword });
        await mutate((current) => [...(current ?? []), created], { revalidate: false });
        toast.success("Usuário criado (modo protótipo).");
      } else if (dialog.kind === "blocks") {
        const quantity = Number(blocksAmount);
        const response = await apiClient.admin.grantBlocks(dialog.user.id, { quantidade: quantity, motivo: reason.trim() });
        await mutate((current) => (current ?? []).map((user) => user.id === dialog.user.id ? { ...user, bloqueios: response.bloqueiosAtuais } : user), { revalidate: false });
        toast.success(response.mensagem);
      } else {
        const response = await apiClient.admin.reactivateUser(dialog.user.id, { bloqueiosExtras: Number(extraBlocks), motivo: reason.trim() });
        await mutate((current) => (current ?? []).map((user) => user.id === dialog.user.id ? {
          ...user,
          status: "ATIVO",
          saldoMinutos: 0,
          saldoFormatado: "0h 00min",
          bloqueios: response.usuario.bloqueios,
          dataEliminacao: null,
        } : user), { revalidate: false });
        toast.success(response.mensagem);
      }
      resetDialog();
    } catch (requestError) {
      toast.error(requestError instanceof Error ? requestError.message : "Não foi possível concluir a operação.");
    } finally {
      setSaving(false);
    }
  }

  async function handleDelete() {
    if (!deleteTarget) return;
    try {
      const response = await apiClient.admin.removeUser(deleteTarget.id);
      await mutate((current) => (current ?? []).filter((user) => user.id !== deleteTarget.id), { revalidate: false });
      toast.success(response.mensagem);
      setDeleteTarget(null);
    } catch (requestError) {
      toast.error(requestError instanceof Error ? requestError.message : "Não foi possível remover o usuário.");
    }
  }

  const rows = users ?? [];

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div><h1 className="text-2xl font-bold tracking-tight text-slate-900">Gestão de Usuários</h1><p className="mt-1 text-sm text-slate-600">Adicione, remova, reative usuários eliminados e distribua cartas de bloqueio.</p></div>
        <Button className="shrink-0 bg-red-700 text-white hover:bg-red-800" onClick={() => setDialog({ kind: "new" })}><Plus className="h-4 w-4" />Novo Usuário</Button>
      </div>

      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div className="relative w-full sm:max-w-sm"><Search className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" /><Input value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Buscar por nome ou usuário..." className="pl-9" /></div>
        <div className="flex gap-1 rounded-lg bg-slate-100 p-1" aria-label="Filtrar usuários">
          {(["TODOS", "ATIVO", "ELIMINADO"] as StatusFilter[]).map((filter) => (
            <button key={filter} type="button" onClick={() => setStatusFilter(filter)} className={`rounded-md px-3 py-1.5 text-xs font-medium transition ${statusFilter === filter ? "bg-white text-slate-900 shadow-sm" : "text-slate-600 hover:text-slate-900"}`}>
              {filter === "TODOS" ? "Todos" : filter === "ATIVO" ? "Ativos" : "Eliminados"}
            </button>
          ))}
        </div>
      </div>

      <Card className="overflow-hidden border-slate-200 shadow-sm">
        {isLoading ? <div className="flex items-center justify-center gap-2 p-10 text-sm text-slate-500"><LoaderCircle className="h-4 w-4 animate-spin" />Carregando usuários...</div> : error ? <div className="p-6 text-sm text-red-700">{error.message}</div> : rows.length === 0 ? <div className="p-8 text-center text-sm text-slate-500">Nenhum usuário encontrado.</div> : (
          <>
            <div className="hidden md:block">
              <Table>
                <TableHeader><TableRow className="bg-slate-50 hover:bg-slate-50"><TableHead>Nome</TableHead><TableHead>Usuário</TableHead><TableHead>Status</TableHead><TableHead>Banco de Horas</TableHead><TableHead>Bloqueios</TableHead><TableHead className="text-right">Ações</TableHead></TableRow></TableHeader>
                <TableBody>{rows.map((user) => (
                  <TableRow key={user.id}>
                    <TableCell className="font-semibold text-slate-900">{user.nomeExibicao}</TableCell>
                    <TableCell className="text-slate-500">@{user.username}</TableCell>
                    <TableCell><UserStatus status={user.status} /></TableCell>
                    <TableCell className={`font-mono tabular-nums ${user.saldoMinutos < 0 ? "text-red-700" : "text-slate-700"}`}>{formatMinutesToHoursMinutes(user.saldoMinutos)}</TableCell>
                    <TableCell className="font-mono tabular-nums">{user.bloqueios}</TableCell>
                    <TableCell><div className="flex justify-end gap-1.5">
                      {user.perfil !== "MASTER" && user.status !== "REMOVIDO" && <>
                        <Button size="sm" variant="outline" className="border-red-200 text-red-800 hover:bg-red-50" onClick={() => setDialog({ kind: "blocks", user })}><ShieldPlus className="h-3.5 w-3.5" />Distribuir Bloqueios</Button>
                        {user.status === "ELIMINADO" && <Button size="sm" variant="outline" className="border-emerald-200 text-emerald-800 hover:bg-emerald-50" onClick={() => setDialog({ kind: "reactivate", user })}>Reativar</Button>}
                        <Button size="sm" variant="outline" className="border-red-200 text-red-700 hover:bg-red-50" onClick={() => setDeleteTarget(user)}>Remover</Button>
                      </>}
                    </div></TableCell>
                  </TableRow>
                ))}</TableBody>
              </Table>
            </div>
            <div className="divide-y divide-slate-100 md:hidden">
              {rows.map((user) => (
                <div key={user.id} className="space-y-3 p-4">
                  <div className="flex items-start justify-between gap-3"><div><p className="font-semibold text-slate-900">{user.nomeExibicao}</p><p className="text-xs text-slate-500">@{user.username}</p></div><UserStatus status={user.status} /></div>
                  <div className="grid grid-cols-2 gap-2 text-xs"><div><span className="text-slate-500">Banco de Horas</span><p className="mt-0.5 font-mono font-semibold">{formatMinutesToHoursMinutes(user.saldoMinutos)}</p></div><div><span className="text-slate-500">Bloqueios</span><p className="mt-0.5 font-mono font-semibold">{user.bloqueios}</p></div></div>
                  {user.perfil !== "MASTER" && user.status !== "REMOVIDO" && <div className="flex flex-wrap gap-2"><Button size="sm" variant="outline" onClick={() => setDialog({ kind: "blocks", user })}>Distribuir Bloqueios</Button>{user.status === "ELIMINADO" && <Button size="sm" variant="outline" onClick={() => setDialog({ kind: "reactivate", user })}>Reativar</Button>}<Button size="sm" variant="outline" onClick={() => setDeleteTarget(user)}>Remover</Button></div>}
                </div>
              ))}
            </div>
          </>
        )}
      </Card>

      <Dialog open={Boolean(dialog)} onOpenChange={(open) => !open && resetDialog()}>
        <DialogContent>
          {dialog?.kind === "new" ? (
            <>
              <DialogHeader><DialogTitle>Novo Usuário</DialogTitle><DialogDescription>Crie uma conta de estudante para o protótipo.</DialogDescription></DialogHeader>
              <form onSubmit={handleDialogSubmit} className="space-y-4">
                <div className="space-y-1.5"><Label htmlFor="new-username">Usuário</Label><Input id="new-username" required minLength={3} maxLength={40} pattern="[A-Za-z0-9._]+" value={newUsername} onChange={(event) => setNewUsername(event.target.value)} /></div>
                <div className="space-y-1.5"><Label htmlFor="new-display-name">Nome de exibição</Label><Input id="new-display-name" required minLength={3} maxLength={80} value={newDisplayName} onChange={(event) => setNewDisplayName(event.target.value)} /></div>
                <div className="space-y-1.5"><Label htmlFor="new-password">Senha</Label><Input id="new-password" type="password" required minLength={6} maxLength={100} value={newPassword} onChange={(event) => setNewPassword(event.target.value)} /></div>
                <DialogFooter><Button type="button" variant="outline" onClick={resetDialog}>Cancelar</Button><Button type="submit" disabled={saving} className="bg-red-700 text-white hover:bg-red-800">{saving ? "Criando..." : "Criar usuário"}</Button></DialogFooter>
              </form>
            </>
          ) : dialog?.kind === "blocks" ? (
            <>
              <DialogHeader><DialogTitle>Distribuir Bloqueios</DialogTitle><DialogDescription>Conceda cartas de bloqueio para {dialog.user.nomeExibicao}.</DialogDescription></DialogHeader>
              <form onSubmit={handleDialogSubmit} className="space-y-4">
                <div className="space-y-1.5"><Label htmlFor="blocks-amount">Quantidade (+N)</Label><Input id="blocks-amount" type="number" min={1} step={1} required value={blocksAmount} onChange={(event) => setBlocksAmount(event.target.value)} /></div>
                <div className="space-y-1.5"><Label htmlFor="blocks-reason">Motivo</Label><Input id="blocks-reason" minLength={3} maxLength={255} required value={reason} onChange={(event) => setReason(event.target.value)} placeholder="Informe a justificativa" /></div>
                <DialogFooter><Button type="button" variant="outline" onClick={resetDialog}>Cancelar</Button><Button type="submit" disabled={saving} className="bg-red-700 text-white hover:bg-red-800">{saving ? "Enviando..." : "Conceder bloqueios"}</Button></DialogFooter>
              </form>
            </>
          ) : dialog?.kind === "reactivate" ? (
            <>
              <DialogHeader><DialogTitle>Reativar usuário</DialogTitle><DialogDescription>O saldo negativo de {dialog.user.nomeExibicao} será zerado para 0h 00min. O próximo desconto ocorrerá no próximo dia útil.</DialogDescription></DialogHeader>
              <form onSubmit={handleDialogSubmit} className="space-y-4">
                <div className="space-y-1.5"><Label htmlFor="extra-blocks">Bloqueios extras</Label><Input id="extra-blocks" type="number" min={0} step={1} required value={extraBlocks} onChange={(event) => setExtraBlocks(event.target.value)} /></div>
                <div className="space-y-1.5"><Label htmlFor="reactivate-reason">Motivo</Label><Input id="reactivate-reason" minLength={3} maxLength={255} required value={reason} onChange={(event) => setReason(event.target.value)} placeholder="Informe a justificativa" /></div>
                <DialogFooter><Button type="button" variant="outline" onClick={resetDialog}>Cancelar</Button><Button type="submit" disabled={saving} className="bg-red-700 text-white hover:bg-red-800">{saving ? "Reativando..." : "Reativar usuário"}</Button></DialogFooter>
              </form>
            </>
          ) : null}
        </DialogContent>
      </Dialog>

      <AlertDialog open={Boolean(deleteTarget)} onOpenChange={(open) => !open && setDeleteTarget(null)}>
        <AlertDialogContent>
          <AlertDialogHeader><AlertDialogTitle className="flex items-center gap-2"><AlertTriangle className="h-5 w-5 text-red-700" />Remover usuário?</AlertDialogTitle><AlertDialogDescription>Tem certeza que deseja remover {deleteTarget?.nomeExibicao}? Ele perderá o acesso ao sistema. Esta é uma ação demonstrativa nesta sprint.</AlertDialogDescription></AlertDialogHeader>
          <AlertDialogFooter><AlertDialogCancel className="rounded-md border border-slate-300 px-4 py-2 text-sm">Cancelar</AlertDialogCancel><AlertDialogAction onClick={handleDelete} className="rounded-md bg-red-700 px-4 py-2 text-sm font-semibold text-white hover:bg-red-800">Remover</AlertDialogAction></AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
