"use client";

import { useState } from "react";
import useSWR from "swr";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { AlertTriangle, BookOpen, LoaderCircle, Plus, Trash2 } from "lucide-react";
import { toast } from "sonner";
import { AlertDialog, AlertDialogAction, AlertDialogCancel, AlertDialogContent, AlertDialogDescription, AlertDialogFooter, AlertDialogHeader, AlertDialogTitle } from "@/components/ui/alert-dialog";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { ApiClientError, apiClient } from "@/lib/api-client";
import { formatDatePTBR } from "@/lib/formatters";
import type { ContentItem } from "@/types/api";

const contentSchema = z.object({
  nome: z.string()
    .trim()
    .min(2, "O nome do conteúdo deve possuir pelo menos 2 caracteres.")
    .max(80, "O nome do conteúdo deve possuir no máximo 80 caracteres."),
});
type ContentFormValues = z.infer<typeof contentSchema>;

export default function AdminContentsPage() {
  const [removeTarget, setRemoveTarget] = useState<ContentItem | null>(null);
  const [deleting, setDeleting] = useState(false);
  const { data: contents, error, isLoading, mutate } = useSWR<ContentItem[]>(
    "/admin/contents",
    () => apiClient.admin.listContents(),
  );
  const {
    register,
    handleSubmit,
    reset,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<ContentFormValues>({
    resolver: zodResolver(contentSchema),
    defaultValues: { nome: "" },
  });

  async function addContent(values: ContentFormValues) {
    try {
      await apiClient.admin.createContent({ nome: values.nome });
      reset({ nome: "" });
      toast.success("Conteúdo adicionado com sucesso!");
      await mutate().catch(() => undefined);
    } catch (requestError) {
      const fieldMessage = requestError instanceof ApiClientError
        ? requestError.detalhes.find((detail) => detail.campo === "nome")?.mensagem
        : undefined;
      const message = fieldMessage ?? (requestError instanceof Error
        ? requestError.message
        : "Não foi possível adicionar o conteúdo.");
      if (requestError instanceof ApiClientError && (requestError.status === 400 || requestError.status === 409)) {
        setError("nome", { type: "server", message });
      }
      toast.error(message);
    }
  }

  async function removeContent() {
    if (!removeTarget || deleting) return;
    setDeleting(true);
    try {
      const response = await apiClient.admin.removeContent(removeTarget.id);
      setRemoveTarget(null);
      toast.success(response.mensagem);
      await mutate().catch(() => undefined);
    } catch (requestError) {
      toast.error(requestError instanceof Error ? requestError.message : "Não foi possível remover o conteúdo.");
    } finally {
      setDeleting(false);
    }
  }

  const rows = contents ?? [];
  const activeCount = rows.filter((item) => item.ativo).length;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Gestão de Conteúdos</h1>
        <p className="mt-1 text-sm text-slate-600">Adicione ou remova conteúdos disponíveis para registro de estudo.</p>
      </div>

      <Card className="border-slate-200 p-4 shadow-sm sm:p-5">
        <form onSubmit={handleSubmit(addContent)} noValidate className="flex flex-col gap-3 sm:flex-row sm:items-end">
          <div className="flex-1 space-y-1.5">
            <Label htmlFor="content-name">Nome do novo conteúdo</Label>
            <Input
              id="content-name"
              maxLength={80}
              placeholder="Nome do novo conteúdo (ex.: Cálculo I)"
              aria-invalid={Boolean(errors.nome)}
              {...register("nome")}
            />
            {errors.nome && <p className="text-xs text-red-700">{errors.nome.message}</p>}
          </div>
          <Button type="submit" disabled={isSubmitting} className="bg-red-700 text-white hover:bg-red-800">
            {isSubmitting ? <LoaderCircle className="h-4 w-4 animate-spin" /> : <Plus className="h-4 w-4" />}
            {isSubmitting ? "Adicionando..." : "Adicionar conteúdo"}
          </Button>
        </form>
      </Card>

      <Card className="overflow-hidden border-slate-200 shadow-sm">
        <div className="flex items-center gap-2 border-b border-slate-100 px-4 py-3">
          <BookOpen className="h-4 w-4 text-slate-500" />
          <h2 className="text-sm font-semibold text-slate-900">Conteúdos cadastrados</h2>
          <Badge variant="secondary" className="ml-auto">{activeCount} ativos</Badge>
        </div>
        {!isLoading && !error && rows.length > 0 && activeCount === 0 && (
          <p className="border-b border-slate-100 bg-slate-50 px-4 py-3 text-sm text-slate-600">
            Todos os conteúdos cadastrados estão removidos. Adicione um novo conteúdo para disponibilizá-lo aos alunos.
          </p>
        )}
        {isLoading ? (
          <div className="flex items-center justify-center gap-2 p-10 text-sm text-slate-500">
            <LoaderCircle className="h-4 w-4 animate-spin" />Carregando conteúdos...
          </div>
        ) : error ? (
          <div className="p-6 text-sm text-red-700">{error.message}</div>
        ) : rows.length === 0 ? (
          <div className="p-8 text-center text-sm text-slate-500">
            Nenhum conteúdo cadastrado. Adicione o primeiro conteúdo usando o formulário acima.
          </div>
        ) : (
          <>
            <div className="hidden sm:block">
              <Table>
                <TableHeader>
                  <TableRow className="bg-slate-50 hover:bg-slate-50">
                    <TableHead>Nome</TableHead>
                    <TableHead>Situação</TableHead>
                    <TableHead>Criado em</TableHead>
                    <TableHead className="text-right">Ações</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {rows.map((item) => (
                    <TableRow key={item.id}>
                      <TableCell className="font-medium text-slate-900">{item.nome}</TableCell>
                      <TableCell>
                        {item.ativo
                          ? <Badge className="border-emerald-200 bg-emerald-50 text-emerald-800">Ativo</Badge>
                          : <Badge variant="secondary">Removido</Badge>}
                      </TableCell>
                      <TableCell className="text-slate-500">{formatDatePTBR(item.criadoEm)}</TableCell>
                      <TableCell className="text-right">
                        {item.ativo ? (
                          <Button
                            size="sm"
                            variant="outline"
                            className="border-red-200 text-red-700 hover:bg-red-50"
                            onClick={() => setRemoveTarget(item)}
                          >
                            <Trash2 className="h-3.5 w-3.5" />Remover
                          </Button>
                        ) : <span className="text-sm text-slate-400">—</span>}
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
            <div className="divide-y divide-slate-100 sm:hidden">
              {rows.map((item) => (
                <div key={item.id} className="flex items-center justify-between gap-3 p-4">
                  <div className="min-w-0">
                    <p className="truncate text-sm font-semibold text-slate-900">{item.nome}</p>
                    <div className="mt-1 flex items-center gap-2 text-xs text-slate-500">
                      {item.ativo
                        ? <Badge className="border-emerald-200 bg-emerald-50 text-emerald-800">Ativo</Badge>
                        : <Badge variant="secondary">Removido</Badge>}
                      <span>{formatDatePTBR(item.criadoEm)}</span>
                    </div>
                  </div>
                  {item.ativo ? (
                    <Button size="sm" variant="outline" onClick={() => setRemoveTarget(item)} aria-label={`Remover ${item.nome}`}>
                      <Trash2 className="h-4 w-4" />
                    </Button>
                  ) : <span className="text-sm text-slate-400">—</span>}
                </div>
              ))}
            </div>
          </>
        )}
      </Card>

      <AlertDialog open={Boolean(removeTarget)} onOpenChange={(open) => !open && !deleting && setRemoveTarget(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle className="flex items-center gap-2">
              <AlertTriangle className="h-5 w-5 text-red-700" />Remover conteúdo?
            </AlertDialogTitle>
            <AlertDialogDescription>
              Este conteúdo deixará de aparecer para novos estudos, mas todas as horas já registradas pelos alunos no histórico e no ranking serão preservadas.
              {removeTarget && <span className="mt-2 block font-medium text-slate-800">Conteúdo: {removeTarget.nome}</span>}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting} className="rounded-md border border-slate-300 px-4 py-2 text-sm">
              Cancelar
            </AlertDialogCancel>
            <AlertDialogAction
              onClick={removeContent}
              disabled={deleting}
              className="rounded-md bg-red-700 px-4 py-2 text-sm font-semibold text-white hover:bg-red-800"
            >
              {deleting ? "Removendo..." : "Remover conteúdo"}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
