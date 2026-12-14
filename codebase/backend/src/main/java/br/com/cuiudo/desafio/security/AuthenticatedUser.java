package br.com.cuiudo.desafio.security;

public record AuthenticatedUser(Long id, String username, String displayName, String role, String status) {
}
