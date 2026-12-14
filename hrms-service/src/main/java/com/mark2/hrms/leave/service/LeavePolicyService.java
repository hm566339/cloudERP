package com.mark2.hrms.leave.service;

import com.mark2.hrms.common.code.CodeEntityType;
import com.mark2.hrms.common.code.CodeGeneratorService;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.leave.dto.request.LeavePolicyRequest;
import com.mark2.hrms.leave.dto.response.LeavePolicyResponse;
import com.mark2.hrms.leave.entity.LeavePolicy;
import com.mark2.hrms.leave.mapper.LeavePolicyMapper;
import com.mark2.hrms.leave.repository.LeavePolicyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class LeavePolicyService {

    private final LeavePolicyRepository repository;
    private final LeavePolicyMapper mapper;
    private final CodeGeneratorService codeGenerator;

    @Transactional(readOnly = true)
    public Page<LeavePolicyResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing leave policies: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public LeavePolicyResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching leave policy: companyId={}, id={}", companyId, id);
        LeavePolicy entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave policy not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public LeavePolicyResponse create(LeavePolicyRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        boolean isAuto = codeGenerator.shouldAutoGenerate(request.getCode(), request.getAutoGenerateCode());
        LeavePolicy saved = codeGenerator.executeWithSavepointRetry(isAuto, "Leave policy", () -> {
            String resolvedCode = codeGenerator.resolveCodeForCreate(
                    companyId, CodeEntityType.LEAVE_POLICY, request.getCode(), request.getAutoGenerateCode(), null);
            LeavePolicy entity = mapper.toEntity(request);
            entity.setCompanyId(companyId);
            entity.setCode(resolvedCode);
            return repository.saveAndFlush(entity);
        });
        log.info("Created leave policy: companyId={}, id={}, code={}", companyId, saved.getId(), saved.getCode());
        return mapper.toResponse(saved);
    }

    @Transactional
    public LeavePolicyResponse update(UUID id, LeavePolicyRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching leave policy: companyId={}, id={}", companyId, id);
        LeavePolicy entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave policy not found: " + id));
        String immutableCode = entity.getCode();
        mapper.updateEntity(request, entity);
        entity.setCode(immutableCode);
        LeavePolicy saved = repository.save(entity);
        log.info("Updated leave policy: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching leave policy: companyId={}, id={}", companyId, id);
        LeavePolicy entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave policy not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted leave policy: companyId={}, id={}", companyId, id);
    }
}
