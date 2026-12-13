package br.com.cuiudo.desafio.dto;

import java.time.Instant;

public record HealthResponse(String status, String bancoDados, Instant timestamp) {
}
