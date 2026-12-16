package br.com.cuiudo.desafio.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.cuiudo.desafio.domain.StudyContent;
import br.com.cuiudo.desafio.dto.admin.CreateContentRequest;
import br.com.cuiudo.desafio.dto.common.MessageResponse;
import br.com.cuiudo.desafio.dto.content.ContentResponse;
import br.com.cuiudo.desafio.exception.DomainBadRequestException;
import br.com.cuiudo.desafio.exception.DomainConflictException;
import br.com.cuiudo.desafio.exception.DomainNotFoundException;
import br.com.cuiudo.desafio.repository.AuditRepository;
import br.com.cuiudo.desafio.repository.ContentRepository;

@Service
public class AdminContentService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AdminContentService.class);
    private static final String CONTENT_REQUIRED_MESSAGE = "O nome do conteúdo é obrigatório.";
    private static final String CONTENT_SIZE_MESSAGE =
            "O nome do conteúdo deve possuir entre 2 e 80 caracteres.";
    private static final String DUPLICATE_CONTENT_MESSAGE = "Já existe um conteúdo ativo com este nome.";
    private static final String CONTENT_NOT_FOUND_MESSAGE = "Conteúdo não encontrado ou já removido.";

    private final ContentRepository contentRepository;
    private final AuditRepository auditRepository;
    private final Clock clock;

    public AdminContentService(ContentRepository contentRepository, AuditRepository auditRepository, Clock clock) {
        this.contentRepository = contentRepository;
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ContentResponse> listAllContents() {
        return contentRepository.findAllOrdered().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ContentResponse createContent(CreateContentRequest request, Long adminUserId) {
        String normalizedName = request == null || request.nome() == null ? "" : request.nome().trim();
        if (normalizedName.isEmpty()) {
            throw new DomainBadRequestException(CONTENT_REQUIRED_MESSAGE);
        }
        if (normalizedName.length() < 2 || normalizedName.length() > 80) {
            throw new DomainBadRequestException(CONTENT_SIZE_MESSAGE);
        }
        if (contentRepository.existsActiveByNameIgnoreCase(normalizedName)) {
            throw new DomainConflictException(DUPLICATE_CONTENT_MESSAGE);
        }

        Instant createdAt = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS);
        String nowUtc = createdAt.toString();
        Long contentId;
        try {
            contentId = contentRepository.insertReturningId(normalizedName, adminUserId, nowUtc);
        } catch (DataIntegrityViolationException exception) {
            // O índice parcial é a proteção definitiva contra duplicidade concorrente.
            throw new DomainConflictException(DUPLICATE_CONTENT_MESSAGE);
        }

        auditRepository.insertAdminAdjustment(
                adminUserId,
                adminUserId,
                "CREATE_CONTENT",
                null,
                contentId,
                null,
                null,
                "Conteúdo adicionado ao catálogo: " + normalizedName,
                nowUtc);

        LOGGER.info("Conteúdo adicionado ao catálogo. adminUserId={} contentId={} name={}",
                adminUserId, contentId, normalizedName);
        return new ContentResponse(contentId, normalizedName, true, createdAt);
    }

    @Transactional
    public MessageResponse deleteContent(Long contentId, Long adminUserId) {
        StudyContent content = contentRepository.findActiveById(contentId)
                .orElseThrow(() -> new DomainNotFoundException(CONTENT_NOT_FOUND_MESSAGE));

        String deletedAtIso = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS).toString();
        int affectedRows = contentRepository.softDelete(contentId, deletedAtIso);
        if (affectedRows == 0) {
            throw new DomainNotFoundException(CONTENT_NOT_FOUND_MESSAGE);
        }

        auditRepository.insertAdminAdjustment(
                adminUserId,
                adminUserId,
                "DELETE_CONTENT",
                null,
                contentId,
                null,
                null,
                "Conteúdo removido do catálogo: " + content.name(),
                deletedAtIso);

        LOGGER.info("Conteúdo removido do catálogo. adminUserId={} contentId={}", adminUserId, contentId);
        return new MessageResponse(
                "Conteúdo removido com sucesso. O histórico de horas já estudadas foi preservado.");
    }

    private ContentResponse toResponse(StudyContent content) {
        return new ContentResponse(
                content.id(),
                content.name(),
                content.active(),
                Instant.parse(content.createdAt()));
    }
}
