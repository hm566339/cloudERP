package com.mark2.hrms.payroll.service;

import com.mark2.hrms.common.code.CodeEntityType;
import com.mark2.hrms.common.code.CodeGeneratorService;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.payroll.dto.request.PayslipRequest;
import com.mark2.hrms.payroll.dto.response.PayslipResponse;
import com.mark2.hrms.payroll.entity.Payslip;
import com.mark2.hrms.payroll.mapper.PayslipMapper;
import com.mark2.hrms.payroll.repository.PayslipRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PayslipService {

    private final PayslipRepository repository;
    private final PayslipMapper mapper;
    private final CodeGeneratorService codeGenerator;

    @Transactional(readOnly = true)
    public Page<PayslipResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing payslips: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyId(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PayslipResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payslip: companyId={}, id={}", companyId, id);
        Payslip entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payslip not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public PayslipResponse create(PayslipRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        boolean isAuto = codeGenerator.shouldAutoGenerate(request.getPayslipNumber(), request.getAutoGenerateCode());
        Payslip saved = codeGenerator.executeWithSavepointRetry(isAuto, "Payslip", () -> {
            String resolvedCode = codeGenerator.resolveCodeForCreate(
                    companyId, CodeEntityType.PAYSLIP, request.getPayslipNumber(), request.getAutoGenerateCode(), null);
            Payslip entity = mapper.toEntity(request);
            entity.setCompanyId(companyId);
            entity.setPayslipNumber(resolvedCode);
            return repository.saveAndFlush(entity);
        });
        log.info("Created payslip: companyId={}, id={}, payslipNumber={}", companyId, saved.getId(), saved.getPayslipNumber());
        return mapper.toResponse(saved);
    }

    @Transactional
    public PayslipResponse update(UUID id, PayslipRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payslip: companyId={}, id={}", companyId, id);
        Payslip entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payslip not found: " + id));
        String immutableNumber = entity.getPayslipNumber();
        mapper.updateEntity(request, entity);
        entity.setPayslipNumber(immutableNumber);
        Payslip saved = repository.save(entity);
        log.info("Updated payslip: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching payslip: companyId={}, id={}", companyId, id);
        Payslip entity = repository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Payslip not found: " + id));
        repository.delete(entity);
        log.info("Deleted payslip: companyId={}, id={}", companyId, id);
    }
}
