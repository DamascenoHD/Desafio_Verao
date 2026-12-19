export type UserRole = "MASTER" | "STUDENT";
export type UserStatus = "ATIVO" | "ELIMINADO" | "REMOVIDO";
export type CalendarDayStatus =
  | "VERDE"
  | "AMARELO"
  | "VERMELHO"
  | "CAVEIRA"
  | "NEUTRO"
  | "EM_ABERTO";
export type SessionStatus =
  | "EM_ANDAMENTO"
  | "FINALIZADA_MANUAL"
  | "FINALIZADA_TIMEOUT_2H"
  | "FINALIZADA_ADMIN"
  | "AJUSTADA_ADMIN";

export interface UserSummary {
  id: number;
  username: string;
  nomeExibicao: string;
  perfil: UserRole;
  status: UserStatus;
  isentoDesafio: boolean;
  saldoMinutos: number;
  saldoFormatado: string;
  bloqueios: number;
  dataEliminacao: string | null;
}

export interface LoginRequest {
  username: string;
  password: string;
}
export interface LoginResponse {
  token: string | null;
  usuario: UserSummary;
}
export interface RegisterRequest {
  username: string;
  nomeExibicao: string;
  password: string;
}
export interface RegisterResponse {
  id: number;
  username: string;
  nomeExibicao: string;
  mensagem: string;
}
export interface MessageResponse {
  mensagem: string;
}

export interface ActiveSession {
  id: number;
  conteudoId: number;
  conteudoNome: string;
  iniciadaEm: string;
  limiteEm: string;
  minutosDecorridos: number;
  tempoFormatado: string;
}
export interface TimeoutAlert {
  sessaoId: number;
  conteudoNome: string;
  minutosCreditados: number;
  mensagem: string;
}
export interface CalendarDay {
  data: string;
  status: CalendarDayStatus;
  minutosEstudados: number;
  bloqueioGasto: boolean;
}
export interface CalendarMonth {
  ano: number;
  mes: number;
  dias: CalendarDay[];
}
export interface TopContent {
  posicao: number;
  conteudoId: number;
  conteudoNome: string;
  minutosTotais: number;
  tempoFormatado: string;
}
export interface OnlineStudent {
  sessaoId: number;
  usuarioId: number;
  nomeExibicao: string;
  conteudoNome: string;
  iniciadaEm: string;
  minutosDecorridos: number;
  tempoFormatado: string;
}
export interface DailyGoalAchiever {
  usuarioId: number;
  nomeExibicao: string;
  minutosEstudadosHoje: number;
  tempoFormatado: string;
  estudandoAgora: boolean;
}
export interface HourBankRankingItem {
  posicao: number;
  usuarioId: number;
  nomeExibicao: string;
  saldoMinutos: number;
  saldoFormatado: string;
  bloqueios: number;
}
export interface EliminatedStudentItem {
  usuarioId: number;
  nomeExibicao: string;
  dataEliminacao: string | null;
  saldoMinutos: number;
  saldoFormatado: string;
}
export interface DashboardData {
  usuario: UserSummary;
  sessaoAtiva: ActiveSession | null;
  alertaTimeoutPendente: TimeoutAlert | null;
  calendario: CalendarMonth;
  topConteudos: TopContent[];
  alunosOnline: OnlineStudent[];
  cuiudosMetaHoje: DailyGoalAchiever[];
  rankingBancoHoras: HourBankRankingItem[];
  cuiudosFracotes: EliminatedStudentItem[];
}
export interface ContentItem {
  id: number;
  nome: string;
  ativo: boolean;
  criadoEm: string;
}
export interface StartStudyRequest {
  contentId: number;
}
export interface StartStudyResponse {
  sessaoId: number;
  conteudoId: number;
  conteudoNome: string;
  iniciadaEm: string;
  limiteEm: string;
}
export interface StopStudyResponse {
  sessaoId: number;
  status: SessionStatus;
  minutosCreditados: number;
  saldoAtualMinutos: number;
  mensagem: string;
}

export interface AdminCreateUserRequest {
  username: string;
  nomeExibicao: string;
  password: string;
}
export interface ReactivateUserRequest {
  bloqueiosExtras: number;
  motivo: string;
}
export interface ReactivateUserResponse {
  mensagem: string;
  usuario: UserSummary;
}
export interface GrantBlocksRequest {
  quantidade: number;
  motivo: string;
}
export interface GrantBlocksResponse {
  mensagem: string;
  bloqueiosAtuais: number;
}
export interface CreateContentRequest {
  nome: string;
}
export interface AdminSession {
  sessaoId: number;
  usuarioId: number;
  usuarioNome: string;
  conteudoNome: string;
  iniciadaEm: string;
  finalizadaEm: string | null;
  status: SessionStatus;
  minutosCreditados: number;
  minutosRemovidos: number;
  minutosRemoviveis: number;
}
export interface ForceStopSessionRequest {
  minutosMantidos: number;
  motivo: string;
}
export interface RemoveHoursRequest {
  minutosRemover: number;
  motivo: string;
}
export interface RemoveHoursResponse {
  mensagem: string;
  saldoAtualUsuarioMinutos: number;
}
export interface AuditLogItem {
  id: number;
  adminNome: string;
  usuarioAlvoNome: string;
  tipoAcao: string;
  sessaoId: number | null;
  conteudoId: number | null;
  deltaMinutos: number;
  deltaBloqueios: number;
  motivo: string;
  criadoEm: string;
}
export interface ApiErrorResponse {
  timestamp: string;
  status: number;
  erro: string;
  mensagem: string;
  caminho: string;
  correlationId: string | null;
  detalhes: FieldErrorDetail[];
}
export interface FieldErrorDetail {
  campo: string;
  mensagem: string;
}
