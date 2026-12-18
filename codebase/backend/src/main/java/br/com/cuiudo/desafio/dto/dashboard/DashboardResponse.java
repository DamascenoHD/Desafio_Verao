package br.com.cuiudo.desafio.dto.dashboard;

import java.util.List;
import br.com.cuiudo.desafio.dto.auth.UserSummaryResponse;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Agregação persistida dos dados necessários para a Home.")
public record DashboardResponse(
        @Schema(description = "Usuário cujos dados são exibidos.") UserSummaryResponse usuario,
        @Schema(description = "Sessão ativa; nula quando não houver sessão em andamento.") ActiveSessionResponse sessaoAtiva,
        @Schema(description = "Alerta de timeout pendente; nulo quando não houver aviso.") TimeoutAlertResponse alertaTimeoutPendente,
        @Schema(description = "Calendário do mês solicitado.") CalendarMonthResponse calendario,
        @Schema(description = "Três conteúdos mais estudados.") List<TopContentResponse> topConteudos,
        @Schema(description = "Alunos atualmente estudando.") List<OnlineStudentResponse> alunosOnline,
        @Schema(description = "Alunos ativos que já cumpriram a meta de estudo de hoje.") List<DailyGoalAchieverResponse> cuiudosMetaHoje,
        @Schema(description = "Ranking dos alunos ativos por saldo de banco de horas.") List<HourBankRankingResponse> rankingBancoHoras,
        @Schema(description = "Alunos atualmente eliminados do desafio.") List<EliminatedStudentResponse> cuiudosFracotes) {
}
