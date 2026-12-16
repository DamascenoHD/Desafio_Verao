"use client";

import { Play, Square } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { useElapsedMinutes } from "@/hooks/useElapsedMinutes";
import { formatMinutesToHHMM } from "@/lib/formatters";
import type { ActiveSession, OnlineStudent, UserSummary } from "@/types/api";

interface OnlineStudentsSectionProps {
  students: OnlineStudent[];
  user: UserSummary;
  activeSession: ActiveSession | null;
  onStart: () => void;
  onStop: () => void;
  stopping?: boolean;
}

function LiveElapsed({ startedAt }: { startedAt: string }) {
  const elapsedMinutes = useElapsedMinutes(startedAt);
  return <span className="font-mono tabular-nums text-slate-700">{formatMinutesToHHMM(elapsedMinutes)}</span>;
}

export function OnlineStudentsSection({ students, user, activeSession, onStart, onStop, stopping = false }: OnlineStudentsSectionProps) {
  const canStart = user.status === "ATIVO" && !activeSession;
  const canStop = user.status === "ATIVO" && Boolean(activeSession);

  return (
    <section>
      <div className="mb-4 flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div className="flex items-center gap-2">
          <span className="relative flex h-2.5 w-2.5"><span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-emerald-500 opacity-50" /><span className="relative inline-flex h-2.5 w-2.5 rounded-full bg-emerald-600" /></span>
          <h2 className="text-lg font-semibold text-slate-900">Cuiudos estudando</h2>
          <Badge variant="secondary" className="border-emerald-200 bg-emerald-50 text-emerald-800">{students.length} online</Badge>
        </div>
        {canStart && <Button className="h-10 bg-red-700 px-5 text-white hover:bg-red-800" onClick={onStart}><Play className="h-4 w-4" />Iniciar estudo</Button>}
        {canStop && <Button className="h-10 bg-slate-900 px-5 text-white hover:bg-slate-800" onClick={onStop} disabled={stopping}><Square className="h-4 w-4" />{stopping ? "Finalizando..." : "Finalizar estudo"}</Button>}
      </div>

      {students.length === 0 ? (
        <div className="rounded-lg border border-dashed border-slate-200 px-4 py-8 text-center text-sm text-slate-500">Nenhum cuiudo estudando no momento. Seja o primeiro a começar!</div>
      ) : (
        <>
          <div className="hidden overflow-hidden rounded-lg border border-slate-200 sm:block">
            <Table>
              <TableHeader><TableRow className="bg-slate-50 hover:bg-slate-50"><TableHead>Aluno</TableHead><TableHead>Conteúdo</TableHead><TableHead className="text-right">Tempo estudando</TableHead></TableRow></TableHeader>
              <TableBody>
                {students.map((student) => (
                  <TableRow key={student.sessaoId}>
                    <TableCell className="font-medium text-slate-900">{student.nomeExibicao}</TableCell>
                    <TableCell><Badge variant="outline" className="border-slate-200 bg-slate-50">{student.conteudoNome}</Badge></TableCell>
                    <TableCell className="text-right"><LiveElapsed startedAt={student.iniciadaEm} /></TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>
          <div className="space-y-2 sm:hidden">
            {students.map((student) => (
              <div key={student.sessaoId} className="flex items-center justify-between gap-3 rounded-lg border border-slate-200 bg-white p-3">
                <div className="min-w-0"><p className="truncate text-sm font-semibold text-slate-900">{student.nomeExibicao}</p><Badge variant="outline" className="mt-1">{student.conteudoNome}</Badge></div>
                <span className="shrink-0"><LiveElapsed startedAt={student.iniciadaEm} /></span>
              </div>
            ))}
          </div>
        </>
      )}
    </section>
  );
}
