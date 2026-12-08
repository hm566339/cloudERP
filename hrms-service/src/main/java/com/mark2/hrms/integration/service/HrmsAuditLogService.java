package com.mark2.hrms.integration.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.integration.dto.response.HrmsAuditLogResponse;
import com.mark2.hrms.integration.entity.HrmsAuditLog;
import com.mark2.hrms.integration.mapper.HrmsAuditLogMapper;
import com.mark2.hrms.integration.repository.HrmsAuditLogRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class HrmsAuditLogService {

    private final HrmsAuditLogRepository repository;
    private final HrmsAuditLogMapper mapper;

    @Transactional(readOnly = true)
    public Page<HrmsAuditLogResponse> list(
            int page,
            int size,
            String moduleName,
            String entityName,
            UUID entityId,
            String actionType,
            UUID actorUserId,
            OffsetDateTime from,
            OffsetDateTime to) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing HRMS audit logs: companyId={}, page={}, size={}, entityName={}, actionType={}",
                companyId, page, size, entityName, actionType);

        var pageable = PaginationMeta.toPageable(page, size);
        PageRequest sortedPageable = PageRequest.of(
                pageable.getPageNumber(),
                pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "performedAt"));

        Specification<HrmsAuditLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("companyId"), companyId));
            if (StringUtils.hasText(moduleName)) {
                predicates.add(cb.equal(cb.upper(root.get("moduleName")), moduleName.trim().toUpperCase()));
            }
            if (StringUtils.hasText(entityName)) {
                predicates.add(cb.equal(cb.upper(root.get("entityName")), entityName.trim().toUpperCase()));
            }
            if (entityId != null) {
                predicates.add(cb.equal(root.get("entityId"), entityId));
            }
            if (StringUtils.hasText(actionType)) {
                predicates.add(cb.equal(cb.upper(root.get("actionType")), actionType.trim().toUpperCase()));
            }
            if (actorUserId != null) {
                predicates.add(cb.equal(root.get("actorUserId"), actorUserId));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("performedAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("performedAt"), to));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return repository.findAll(spec, sortedPageable).map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public HrmsAuditLogResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching HRMS audit log: companyId={}, id={}", companyId, id);
        HrmsAuditLog entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("HRMS audit log not found: " + id));
        return mapper.toResponse(entity);
    }
}
