package br.com.cuiudo.desafio.service;

import java.util.List;

import org.springframework.stereotype.Service;

import br.com.cuiudo.desafio.dto.admin.AuditLogResponse;
import br.com.cuiudo.desafio.repository.AuditRepository;

@Service
public class AdminAuditService {

    private final AuditRepository auditRepository;

    public AdminAuditService(AuditRepository auditRepository) {
        this.auditRepository = auditRepository;
    }

    public List<AuditLogResponse> listAuditLogs(int page, int size) {
        int normalizedPage = Math.max(0, page);
        int normalizedSize = size >= 1 && size <= 100 ? size : 50;
        long calculatedOffset = (long) normalizedPage * normalizedSize;
        int offset = (int) Math.min(Integer.MAX_VALUE, calculatedOffset);
        return auditRepository.findAuditLogsPaginated(normalizedSize, offset);
    }
}
