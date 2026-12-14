package com.mark2.hrms.leave.service;

import com.mark2.hrms.common.code.CodeEntityType;
import com.mark2.hrms.common.code.CodeGeneratorService;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.leave.dto.request.LeaveTypeRequest;
import com.mark2.hrms.leave.dto.response.LeaveTypeResponse;
import com.mark2.hrms.leave.entity.LeaveType;
import com.mark2.hrms.leave.mapper.LeaveTypeMapper;
import com.mark2.hrms.leave.repository.LeaveTypeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class LeaveTypeService {

    private final LeaveTypeRepository repository;
    private final LeaveTypeMapper mapper;
    private final CodeGeneratorService codeGenerator;

    @Transactional(readOnly = true)
    public Page<LeaveTypeResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing leave types: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public LeaveTypeResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching leave type: companyId={}, id={}", companyId, id);
        LeaveType entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public LeaveTypeResponse create(LeaveTypeRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        boolean isAuto = codeGenerator.shouldAutoGenerate(request.getCode(), request.getAutoGenerateCode());
        LeaveType saved = codeGenerator.executeWithSavepointRetry(isAuto, "Leave type", () -> {
            String resolvedCode = codeGenerator.resolveCodeForCreate(
                    companyId, CodeEntityType.LEAVE_TYPE, request.getCode(), request.getAutoGenerateCode(), null);
            LeaveType entity = mapper.toEntity(request);
            entity.setCompanyId(companyId);
            entity.setCode(resolvedCode);
            return repository.saveAndFlush(entity);
        });
        log.info("Created leave type: companyId={}, id={}, code={}", companyId, saved.getId(), saved.getCode());
        return mapper.toResponse(saved);
    }

    @Transactional
    public LeaveTypeResponse update(UUID id, LeaveTypeRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching leave type: companyId={}, id={}", companyId, id);
        LeaveType entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found: " + id));
        String immutableCode = entity.getCode();
        mapper.updateEntity(request, entity);
        entity.setCode(immutableCode);
        LeaveType saved = repository.save(entity);
        log.info("Updated leave type: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching leave type: companyId={}, id={}", companyId, id);
        LeaveType entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted leave type: companyId={}, id={}", companyId, id);
    }
}
