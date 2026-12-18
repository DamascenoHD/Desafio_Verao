import { CheckCircle2, Shield, Skull, Trophy } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Card } from "@/components/ui/card";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { formatDatePTBR } from "@/lib/formatters";
import type { DailyGoalAchiever, EliminatedStudentItem, HourBankRankingItem } from "@/types/api";

interface CommunityTablesSectionProps {
  cuiudosMetaHoje: DailyGoalAchiever[];
  rankingBancoHoras: HourBankRankingItem[];
  cuiudosFracotes: EliminatedStudentItem[];
  currentUserId: number;
}

function CurrentUserTag() {
  return <Badge variant="outline" className="ml-2 border-red-200 bg-red-50 px-2 py-0 text-[10px] font-medium text-red-700">(você)</Badge>;
}

function CommunityTablesSection({
  cuiudosMetaHoje,
  rankingBancoHoras,
  cuiudosFracotes,
  currentUserId,
}: CommunityTablesSectionProps) {
  return (
    <section className="mt-6 space-y-6" aria-label="Tabelas da comunidade">
      <Card className="rounded-xl border-slate-200 bg-white p-5 shadow-sm sm:p-6">
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
          <div className="flex min-w-0 items-center gap-2">
            <CheckCircle2 className="h-5 w-5 shrink-0 text-emerald-600" aria-hidden="true" />
            <h2 className="text-base font-semibold text-slate-900">Cuiudos que já bateram a meta de hoje</h2>
          </div>
          <Badge className="border border-emerald-200 bg-emerald-50 text-emerald-700 hover:bg-emerald-50">
            {cuiudosMetaHoje.length} {cuiudosMetaHoje.length === 1 ? "aluno" : "alunos"}
          </Badge>
        </div>
        <p className="mb-4 text-sm text-slate-600">Alunos que já acumularam 2 horas ou mais de estudo hoje.</p>
        {cuiudosMetaHoje.length === 0 ? (
          <div className="rounded-lg border border-dashed border-slate-200 px-4 py-8 text-center text-sm text-slate-500">
            Nenhum cuiudo bateu a meta de 2 horas hoje ainda. Bora estudar!
          </div>
        ) : (
          <>
            <div className="hidden overflow-hidden rounded-lg border border-slate-200 sm:block">
              <Table>
                <TableHeader>
                  <TableRow className="bg-slate-50 hover:bg-slate-50">
                    <TableHead className="w-16">#</TableHead>
                    <TableHead>Aluno</TableHead>
                    <TableHead className="text-right">Tempo estudado hoje</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {cuiudosMetaHoje.map((student, index) => (
                    <TableRow key={student.usuarioId} className={student.usuarioId === currentUserId ? "bg-emerald-50/40" : undefined}>
                      <TableCell className="font-mono tabular-nums text-slate-500">{index + 1}</TableCell>
                      <TableCell className="font-medium text-slate-900">
                        <div className="inline-flex flex-wrap items-center">{student.nomeExibicao}{student.usuarioId === currentUserId && <CurrentUserTag />}</div>
                        {student.estudandoAgora && <Badge className="ml-2 border border-emerald-200 bg-emerald-50 text-[10px] text-emerald-700 hover:bg-emerald-50">Estudando agora</Badge>}
                      </TableCell>
                      <TableCell className="text-right font-mono font-semibold tabular-nums text-emerald-700">{student.tempoFormatado}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
            <div className="space-y-2 sm:hidden">
              {cuiudosMetaHoje.map((student, index) => (
                <div key={student.usuarioId} className={`flex items-center justify-between gap-3 rounded-lg border p-3 ${student.usuarioId === currentUserId ? "border-emerald-200 bg-emerald-50/40" : "border-slate-200 bg-white"}`}>
                  <div className="min-w-0">
                    <div className="flex flex-wrap items-center gap-y-1 text-sm font-semibold text-slate-900">
                      <span className="mr-1 font-mono tabular-nums text-slate-500">{index + 1}.</span>
                      {student.nomeExibicao}
                      {student.usuarioId === currentUserId && <CurrentUserTag />}
                    </div>
                    {student.estudandoAgora && <Badge className="mt-1 border border-emerald-200 bg-emerald-50 text-[10px] text-emerald-700 hover:bg-emerald-50">Estudando agora</Badge>}
                  </div>
                  <span className="shrink-0 font-mono text-sm font-semibold tabular-nums text-emerald-700">{student.tempoFormatado}</span>
                </div>
              ))}
            </div>
          </>
        )}
      </Card>

      <Card className="rounded-xl border-slate-200 bg-white p-5 shadow-sm sm:p-6">
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
          <div className="flex min-w-0 items-center gap-2">
            <Trophy className="h-5 w-5 shrink-0 text-amber-600" aria-hidden="true" />
            <h2 className="text-base font-semibold text-slate-900">Banco de horas por cuiudo</h2>
          </div>
          <Badge className="border border-amber-200 bg-amber-50 text-amber-800 hover:bg-amber-50">{rankingBancoHoras.length} ativos</Badge>
        </div>
        <p className="mb-4 text-sm text-slate-600">Ranking dos alunos ativos ordenado do maior saldo para o menor.</p>
        {rankingBancoHoras.length === 0 ? (
          <div className="rounded-lg border border-dashed border-slate-200 px-4 py-8 text-center text-sm text-slate-500">
            Nenhum aluno ativo cadastrado no desafio.
          </div>
        ) : (
          <>
            <div className="hidden overflow-hidden rounded-lg border border-slate-200 sm:block">
              <Table>
                <TableHeader>
                  <TableRow className="bg-slate-50 hover:bg-slate-50">
                    <TableHead className="w-16">#</TableHead>
                    <TableHead>Aluno</TableHead>
                    <TableHead className="text-right">Banco de horas</TableHead>
                    <TableHead className="w-28 text-right">Bloqueios</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {rankingBancoHoras.map((student) => (
                    <TableRow key={student.usuarioId} className={student.usuarioId === currentUserId ? "bg-red-50/40" : undefined}>
                      <TableCell>
                        <span className={`inline-flex min-w-8 items-center justify-center rounded-md px-2 py-1 font-mono text-xs font-bold tabular-nums ${student.posicao === 1 ? "bg-amber-100 text-amber-800" : student.posicao === 2 ? "bg-slate-200 text-slate-700" : student.posicao === 3 ? "bg-orange-100 text-orange-800" : "text-slate-500"}`}>
                          {student.posicao}
                        </span>
                      </TableCell>
                      <TableCell className="font-medium text-slate-900">
                        {student.nomeExibicao}{student.usuarioId === currentUserId && <CurrentUserTag />}
                      </TableCell>
                      <TableCell className={`text-right font-mono font-semibold tabular-nums ${student.saldoMinutos < 0 ? "text-red-700" : student.saldoMinutos > 0 ? "text-emerald-700" : "text-slate-700"}`}>
                        {student.saldoFormatado}
                      </TableCell>
                      <TableCell className="text-right">
                        <span className="inline-flex items-center justify-end gap-1.5 font-mono tabular-nums text-slate-700">
                          <Shield className="h-4 w-4 text-red-700" aria-hidden="true" />{student.bloqueios}
                        </span>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
            <div className="space-y-2 sm:hidden">
              {rankingBancoHoras.map((student) => (
                <div key={student.usuarioId} className={`flex items-center justify-between gap-3 rounded-lg border p-3 ${student.usuarioId === currentUserId ? "border-red-200 bg-red-50/40" : "border-slate-200 bg-white"}`}>
                  <div className="min-w-0">
                    <div className="flex flex-wrap items-center gap-2 text-sm font-semibold text-slate-900">
                      <span className="font-mono tabular-nums text-slate-500">#{student.posicao}</span>
                      {student.nomeExibicao}{student.usuarioId === currentUserId && <CurrentUserTag />}
                    </div>
                    <span className="mt-1 inline-flex items-center gap-1 text-xs text-slate-600">
                      <Shield className="h-3.5 w-3.5 text-red-700" aria-hidden="true" />{student.bloqueios} bloqueios
                    </span>
                  </div>
                  <span className={`shrink-0 font-mono text-sm font-semibold tabular-nums ${student.saldoMinutos < 0 ? "text-red-700" : student.saldoMinutos > 0 ? "text-emerald-700" : "text-slate-700"}`}>
                    {student.saldoFormatado}
                  </span>
                </div>
              ))}
            </div>
          </>
        )}
      </Card>

      <Card className="rounded-xl border-slate-200 bg-white p-5 shadow-sm sm:p-6">
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
          <div className="flex min-w-0 items-center gap-2">
            <Skull className="h-5 w-5 shrink-0 text-slate-800" aria-hidden="true" />
            <h2 className="text-base font-semibold text-slate-900">Cuiudos fracotes</h2>
          </div>
          <Badge className="border border-slate-900 bg-slate-900 text-white hover:bg-slate-900">{cuiudosFracotes.length} eliminados</Badge>
        </div>
        <p className="mb-4 text-sm text-slate-600">Alunos que perderam o desafio por ficarem com saldo negativo sem bloqueios disponíveis.</p>
        {cuiudosFracotes.length === 0 ? (
          <div className="rounded-lg border border-dashed border-slate-200 px-4 py-8 text-center text-sm text-slate-500">
            Nenhum cuiudo fracote até o momento! Todos seguem firmes no desafio.
          </div>
        ) : (
          <>
            <div className="hidden overflow-hidden rounded-lg border border-slate-200 sm:block">
              <Table>
                <TableHeader>
                  <TableRow className="bg-slate-50 hover:bg-slate-50">
                    <TableHead>Aluno</TableHead>
                    <TableHead>Data da eliminação</TableHead>
                    <TableHead className="text-right">Saldo final</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {cuiudosFracotes.map((student) => (
                    <TableRow key={student.usuarioId}>
                      <TableCell className="font-medium text-slate-900">
                        <div className="inline-flex flex-wrap items-center gap-2"><Skull className="h-4 w-4 text-slate-700" aria-hidden="true" />{student.nomeExibicao}{student.usuarioId === currentUserId && <CurrentUserTag />}</div>
                      </TableCell>
                      <TableCell className="text-slate-600">{student.dataEliminacao ? formatDatePTBR(student.dataEliminacao) : "—"}</TableCell>
                      <TableCell className="text-right font-mono font-semibold tabular-nums text-red-700">{student.saldoFormatado}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
            <div className="space-y-2 sm:hidden">
              {cuiudosFracotes.map((student) => (
                <div key={student.usuarioId} className="flex items-center justify-between gap-3 rounded-lg border border-slate-200 bg-white p-3">
                  <div className="min-w-0">
                    <div className="flex flex-wrap items-center gap-2 text-sm font-semibold text-slate-900">
                      <Skull className="h-4 w-4 shrink-0 text-slate-700" aria-hidden="true" />
                      {student.nomeExibicao}{student.usuarioId === currentUserId && <CurrentUserTag />}
                    </div>
                    <p className="mt-1 text-xs text-slate-500">{student.dataEliminacao ? formatDatePTBR(student.dataEliminacao) : "—"}</p>
                  </div>
                  <span className="shrink-0 font-mono text-sm font-semibold tabular-nums text-red-700">{student.saldoFormatado}</span>
                </div>
              ))}
            </div>
          </>
        )}
      </Card>
    </section>
  );
}

export { CommunityTablesSection };
