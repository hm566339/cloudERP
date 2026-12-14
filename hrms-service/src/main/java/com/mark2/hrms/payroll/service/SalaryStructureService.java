package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.code.CodeEntityType;
import com.mark2.hrms.common.code.CodeGeneratorService;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.payroll.dto.request.SalaryStructureRequest;
import com.mark2.hrms.payroll.dto.response.SalaryStructureResponse;
import com.mark2.hrms.payroll.entity.SalaryStructure;
import com.mark2.hrms.payroll.mapper.SalaryStructureMapper;
import com.mark2.hrms.payroll.repository.SalaryStructureRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SalaryStructureService {

    private final SalaryStructureRepository repository;
    private final SalaryStructureMapper mapper;
    private final CodeGeneratorService codeGenerator;

    @Transactional(readOnly = true)
    public Page<SalaryStructureResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing salary structures: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public SalaryStructureResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching salary structure: companyId={}, id={}", companyId, id);
        SalaryStructure entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary structure not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public SalaryStructureResponse create(SalaryStructureRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        boolean isAuto = codeGenerator.shouldAutoGenerate(request.getCode(), request.getAutoGenerateCode());
        SalaryStructure saved = codeGenerator.executeWithSavepointRetry(isAuto, "Salary structure", () -> {
            String resolvedCode = codeGenerator.resolveCodeForCreate(
                    companyId, CodeEntityType.SALARY_STRUCTURE, request.getCode(), request.getAutoGenerateCode(), null);
            SalaryStructure entity = mapper.toEntity(request);
            entity.setCompanyId(companyId);
            entity.setCode(resolvedCode);
            return repository.saveAndFlush(entity);
        });
        log.info("Created salary structure: companyId={}, id={}, code={}", companyId, saved.getId(), saved.getCode());
        return mapper.toResponse(saved);
    }

    @Transactional
    public SalaryStructureResponse update(UUID id, SalaryStructureRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching salary structure: companyId={}, id={}", companyId, id);
        SalaryStructure entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary structure not found: " + id));
        String immutableCode = entity.getCode();
        mapper.updateEntity(request, entity);
        entity.setCode(immutableCode);
        SalaryStructure saved = repository.save(entity);
        log.info("Updated salary structure: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching salary structure: companyId={}, id={}", companyId, id);
        SalaryStructure entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary structure not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted salary structure: companyId={}, id={}", companyId, id);
    }
}
