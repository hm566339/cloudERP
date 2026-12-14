package com.mark2.hrms.employee.service;

import com.mark2.hrms.common.audit.HrmsAuditLogWriter;
import com.mark2.hrms.common.code.CodeEntityType;
import com.mark2.hrms.common.code.CodeGeneratorService;
import com.mark2.hrms.common.enums.EmployeeStatus;
import com.mark2.hrms.common.enums.EmploymentType;
import com.mark2.hrms.common.security.HrmsCryptoService;
import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.ConflictException;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.config.security.CurrentUserContext;
import com.mark2.hrms.employee.dto.request.EmployeeRequest;
import com.mark2.hrms.employee.dto.response.EmployeeResponse;
import com.mark2.hrms.employee.entity.Employee;
import com.mark2.hrms.employee.mapper.EmployeeMapper;
import com.mark2.hrms.employee.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EmployeeService {

    private final EmployeeRepository repository;
    private final EmployeeMapper mapper;
    private final HrmsCryptoService cryptoService;
    private final CodeGeneratorService codeGenerator;
    private final HrmsAuditLogWriter auditLogWriter;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public Page<EmployeeResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(this::toMaskedResponse);
    }

    @Transactional(readOnly = true)
    public EmployeeResponse getCurrentEmployee() {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        UUID userId = CurrentUserContext.getUserId();
        if (userId != null) {
            var byAuth = repository.findFirstByCompanyIdAndAuthUserIdAndIsDeletedFalse(companyId, userId);
            if (byAuth.isPresent()) {
                return toMaskedResponse(byAuth.get());
            }
        }
        String username = CurrentUserContext.getUsername();
        if (StringUtils.hasText(username)) {
            var byEmail = repository.findFirstByCompanyIdAndWorkEmailIgnoreCaseAndIsDeletedFalse(companyId, username);
            if (byEmail.isPresent()) {
                return toMaskedResponse(byEmail.get());
            }
        }
        throw new ResourceNotFoundException("No employee profile linked to current user");
    }

    @Transactional(readOnly = true)
    public EmployeeResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        Employee entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found: " + id));
        return toMaskedResponse(entity);
    }

    @Transactional
    public EmployeeResponse create(EmployeeRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        UUID actorId = CurrentUserContext.getUserId();
        if (StringUtils.hasText(request.getWorkEmail())
                && repository.findFirstByCompanyIdAndWorkEmailIgnoreCaseAndIsDeletedFalse(
                        companyId, request.getWorkEmail().trim()).isPresent()) {
            throw new ConflictException("Work email already exists: " + request.getWorkEmail().trim());
        }

        boolean isAuto = codeGenerator.shouldAutoGenerate(request.getEmployeeCode(), request.getAutoGenerateCode());
        Employee saved = codeGenerator.executeWithSavepointRetry(isAuto, "Employee", () -> {
            String resolvedCode = codeGenerator.resolveCodeForCreate(
                    companyId, CodeEntityType.EMPLOYEE, request.getEmployeeCode(), request.getAutoGenerateCode(), null);
            if (!isAuto && repository.existsByCompanyIdAndEmployeeCodeAndIsDeletedFalse(companyId, resolvedCode)) {
                throw new ConflictException("Employee code already exists: " + resolvedCode);
            }
            Employee entity = mapper.toEntity(request);
            entity.setCompanyId(companyId);
            entity.setEmployeeCode(resolvedCode);
            entity.setCreatedBy(actorId);
            entity.setUpdatedBy(actorId);
            if (entity.getEmploymentType() == null) {
                entity.setEmploymentType(EmploymentType.FULL_TIME);
            }
            if (entity.getStatus() == null) {
                entity.setStatus(EmployeeStatus.ACTIVE);
            }
            if (entity.getGeofenceExempt() == null) {
                entity.setGeofenceExempt(false);
            }
            if (!StringUtils.hasText(entity.getFullName())) {
                entity.setFullName(StringUtils.hasText(request.getLastName())
                        ? request.getFirstName() + " " + request.getLastName()
                        : request.getFirstName());
            }
            applyEncryptedFields(request, entity);
            return repository.saveAndFlush(entity);
        });
        EmployeeResponse response = toMaskedResponse(saved);
        auditLogWriter.record(companyId, actorId, "EMPLOYEES", "employees", saved.getId(),
                "CREATE", null, objectMapper.valueToTree(response), null);
        return response;
    }

    @Transactional
    public EmployeeResponse update(UUID id, EmployeeRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        UUID actorId = CurrentUserContext.getUserId();
        Employee entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found: " + id));
        JsonNode oldValue = objectMapper.valueToTree(toMaskedResponse(entity));
        String immutableCode = entity.getEmployeeCode();
        mapper.updateEntity(request, entity);
        entity.setEmployeeCode(immutableCode);
        entity.setUpdatedBy(actorId);
        applyEncryptedFields(request, entity);
        EmployeeResponse response = toMaskedResponse(repository.save(entity));
        auditLogWriter.record(companyId, actorId, "EMPLOYEES", "employees", entity.getId(),
                "UPDATE", oldValue, objectMapper.valueToTree(response), null);
        return response;
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        UUID actorId = CurrentUserContext.getUserId();
        Employee entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found: " + id));
        JsonNode oldValue = objectMapper.valueToTree(toMaskedResponse(entity));
        entity.setIsDeleted(true);
        entity.setUpdatedBy(actorId);
        repository.save(entity);
        auditLogWriter.record(companyId, actorId, "EMPLOYEES", "employees", entity.getId(),
                "DELETE", oldValue, null, null);
    }

    private void applyEncryptedFields(EmployeeRequest request, Employee entity) {
        if (StringUtils.hasText(request.getPan())) {
            entity.setPanEncrypted(cryptoService.encrypt(request.getPan()));
        }
        if (StringUtils.hasText(request.getBankAccount())) {
            entity.setBankAccountEncrypted(cryptoService.encrypt(request.getBankAccount()));
        }
    }

    private EmployeeResponse toMaskedResponse(Employee entity) {
        EmployeeResponse resp = mapper.toResponse(entity);
        resp.setPanMasked(maskTail(cryptoService.decrypt(entity.getPanEncrypted()), 4));
        resp.setBankAccountMasked(maskTail(cryptoService.decrypt(entity.getBankAccountEncrypted()), 4));
        return resp;
    }

    private String maskTail(String value, int visibleChars) {
        if (!StringUtils.hasText(value)) return null;
        if (value.length() <= visibleChars) return "*".repeat(value.length());
        return "*".repeat(value.length() - visibleChars) + value.substring(value.length() - visibleChars);
    }
}
