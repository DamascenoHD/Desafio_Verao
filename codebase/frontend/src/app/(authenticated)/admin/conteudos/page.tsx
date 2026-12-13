"use client";

import { useState } from "react";
import type { FormEvent } from "react";
import useSWR from "swr";
import { AlertTriangle, BookOpen, LoaderCircle, Plus, Trash2 } from "lucide-react";
import { toast } from "sonner";
import { AlertDialog, AlertDialogAction, AlertDialogCancel, AlertDialogContent, AlertDialogDescription, AlertDialogFooter, AlertDialogHeader, AlertDialogTitle } from "@/components/ui/alert-dialog";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { apiClient } from "@/lib/api-client";
import { formatDatePTBR } from "@/lib/formatters";
import type { ContentItem } from "@/types/api";

export default function AdminContentsPage() {
  const [name, setName] = useState("");
  const [saving, setSaving] = useState(false);
  const [removeTarget, setRemoveTarget] = useState<ContentItem | null>(null);
  const { data: contents, error, isLoading, mutate } = useSWR("admin-contents", () => apiClient.admin.listContents());

  async function addContent(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const contentName = name.trim();
    if (contentName.length < 2 || contentName.length > 80) {
      toast.error("O nome do conteúdo deve possuir entre 2 e 80 caracteres.");
      return;
    }
    setSaving(true);
    try {
      const created = await apiClient.admin.createContent({ nome: contentName });
      await mutate((current) => [created, ...(current ?? [])], { revalidate: false });
      setName("");
      toast.success("Conteúdo adicionado (modo protótipo).");
    } catch (requestError) {
      toast.error(requestError instanceof Error ? requestError.message : "Não foi possível adicionar o conteúdo.");
    } finally {
      setSaving(false);
    }
  }

  async function removeContent() {
    if (!removeTarget) return;
    try {
      const response = await apiClient.admin.removeContent(removeTarget.id);
      await mutate((current) => (current ?? []).map((item) => item.id === removeTarget.id ? { ...item, ativo: false } : item), { revalidate: false });
      toast.success(response.mensagem);
      setRemoveTarget(null);
    } catch (requestError) {
      toast.error(requestError instanceof Error ? requestError.message : "Não foi possível remover o conteúdo.");
    }
  }

  const rows = contents ?? [];

  return (
    <div className="space-y-6">
      <div><h1 className="text-2xl font-bold tracking-tight text-slate-900">Gestão de Conteúdos</h1><p className="mt-1 text-sm text-slate-600">Adicione ou remova conteúdos disponíveis para registro de estudo.</p></div>

      <Card className="border-slate-200 p-4 shadow-sm sm:p-5">
        <form onSubmit={addContent} className="flex flex-col gap-3 sm:flex-row sm:items-end">
          <div className="flex-1 space-y-1.5"><Label htmlFor="content-name">Nome do novo conteúdo</Label><Input id="content-name" minLength={2} maxLength={80} required value={name} onChange={(event) => setName(event.target.value)} placeholder="Nome do novo conteúdo (ex.: Cálculo I)" /></div>
          <Button type="submit" disabled={saving} className="bg-red-700 text-white hover:bg-red-800"><Plus className="h-4 w-4" />{saving ? "Adicionando..." : "Adicionar conteúdo"}</Button>
        </form>
      </Card>

      <Card className="overflow-hidden border-slate-200 shadow-sm">
        <div className="flex items-center gap-2 border-b border-slate-100 px-4 py-3"><BookOpen className="h-4 w-4 text-slate-500" /><h2 className="text-sm font-semibold text-slate-900">Conteúdos cadastrados</h2><Badge variant="secondary" className="ml-auto">{rows.filter((item) => item.ativo).length} ativos</Badge></div>
        {isLoading ? <div className="flex items-center justify-center gap-2 p-10 text-sm text-slate-500"><LoaderCircle className="h-4 w-4 animate-spin" />Carregando conteúdos...</div> : error ? <div className="p-6 text-sm text-red-700">{error.message}</div> : rows.length === 0 ? <div className="p-8 text-center text-sm text-slate-500">Nenhum conteúdo cadastrado.</div> : (
          <>
            <div className="hidden sm:block">
              <Table>
                <TableHeader><TableRow className="bg-slate-50 hover:bg-slate-50"><TableHead>Nome</TableHead><TableHead>Situação</TableHead><TableHead>Criado em</TableHead><TableHead className="text-right">Ações</TableHead></TableRow></TableHeader>
                <TableBody>{rows.map((item) => (
                  <TableRow key={item.id}>
                    <TableCell className="font-medium text-slate-900">{item.nome}</TableCell>
                    <TableCell>{item.ativo ? <Badge className="border-emerald-200 bg-emerald-50 text-emerald-800">Ativo</Badge> : <Badge variant="secondary">Removido</Badge>}</TableCell>
                    <TableCell className="text-slate-500">{formatDatePTBR(item.criadoEm)}</TableCell>
                    <TableCell className="text-right">{item.ativo && <Button size="sm" variant="outline" className="border-red-200 text-red-700 hover:bg-red-50" onClick={() => setRemoveTarget(item)}><Trash2 className="h-3.5 w-3.5" />Remover</Button>}</TableCell>
                  </TableRow>
                ))}</TableBody>
              </Table>
            </div>
            <div className="divide-y divide-slate-100 sm:hidden">{rows.map((item) => <div key={item.id} className="flex items-center justify-between gap-3 p-4"><div className="min-w-0"><p className="truncate text-sm font-semibold text-slate-900">{item.nome}</p><div className="mt-1 flex items-center gap-2 text-xs text-slate-500">{item.ativo ? <Badge className="border-emerald-200 bg-emerald-50 text-emerald-800">Ativo</Badge> : <Badge variant="secondary">Removido</Badge>}<span>{formatDatePTBR(item.criadoEm)}</span></div></div>{item.ativo && <Button size="sm" variant="outline" onClick={() => setRemoveTarget(item)} aria-label={`Remover ${item.nome}`}><Trash2 className="h-4 w-4" /></Button>}</div>)}</div>
          </>
        )}
      </Card>

      <AlertDialog open={Boolean(removeTarget)} onOpenChange={(open) => !open && setRemoveTarget(null)}>
        <AlertDialogContent>
          <AlertDialogHeader><AlertDialogTitle className="flex items-center gap-2"><AlertTriangle className="h-5 w-5 text-red-700" />Remover conteúdo?</AlertDialogTitle><AlertDialogDescription>O conteúdo “{removeTarget?.nome}” sairá da lista de novos estudos, mas as horas históricas já estudadas pelos alunos serão preservadas. A operação é demonstrativa nesta sprint.</AlertDialogDescription></AlertDialogHeader>
          <AlertDialogFooter><AlertDialogCancel className="rounded-md border border-slate-300 px-4 py-2 text-sm">Cancelar</AlertDialogCancel><AlertDialogAction onClick={removeContent} className="rounded-md bg-red-700 px-4 py-2 text-sm font-semibold text-white hover:bg-red-800">Remover conteúdo</AlertDialogAction></AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
