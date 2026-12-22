package com.erp.auth_service.service.platform.impl;

import com.erp.auth_service.dto.platform.CreateSystemPermissionRequest;
import com.erp.auth_service.dto.platform.SystemRoleTemplateRequest;
import com.erp.auth_service.dto.platform.SystemRoleTemplateResponse;
import com.erp.auth_service.dto.platform.SystemRoleTemplateSyncResultResponse;
import com.erp.auth_service.exception.BadRequestException;
import com.erp.auth_service.exception.ResourceNotFoundException;
import com.erp.auth_service.model.*;
import com.erp.auth_service.repository.*;
import com.erp.auth_service.service.PermissionService;
import com.erp.auth_service.service.platform.SystemAdminRoleTemplateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SystemAdminRoleTemplateServiceImpl implements SystemAdminRoleTemplateService {

    private final SystemRoleTemplateRepository templateRepository;
    private final SystemRoleTemplatePermissionRepository templatePermissionRepository;
    private final FeaturePermissionRepository featurePermissionRepository;
    private final CompanyRepository companyRepository;
    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;

    @Autowired(required = false)
    private FeatureRepository featureRepository;

    @Autowired(required = false)
    private PermissionService permissionService;

    @Autowired(required = false)
    private CompanyModuleRepository companyModuleRepository;

    public void setFeatureRepository(FeatureRepository featureRepository) {
        this.featureRepository = featureRepository;
    }

    private final AtomicBoolean builtInSeeded = new AtomicBoolean(false);

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        try {
            seedBuiltInRoleTemplatesIfMissing();
        } catch (Exception ex) {
            log.warn("SystemAdmin role template startup seed skipped/deferred: {}", ex.getMessage());
        }
    }

    @Override
    @Transactional
    public void seedBuiltInRoleTemplatesIfMissing() {
        List<FeaturePermission> allPerms = featurePermissionRepository.findByActiveTrue();
        if (allPerms == null) {
            allPerms = Collections.emptyList();
        }

        SystemRoleTemplate owner = seedRole("OWNER", "Company Owner",
                "Top-level tenant owner with universal access and approval override authority across all modules.",
                null, allPerms, fp -> true);

        seedRole("ADMIN", "Company Admin",
                "Company administrator with full operational, user management, and approval override access.",
                owner, allPerms, fp -> true);

        // Sales hierarchy: SALES_HEAD -> SALES_MANAGER -> SALES_EXECUTIVE
        SystemRoleTemplate salesHead = seedRole("SALES_HEAD", "Sales Head",
                "Head of Sales & CRM with approval authority over Sales Managers and Sales Executives.",
                owner, allPerms, fp -> isSalesOrCore(fp, true));
        SystemRoleTemplate salesManager = seedRole("SALES_MANAGER", "Sales Manager",
                "Sales Manager with quotation/order approval authority and team oversight.",
                salesHead, allPerms, fp -> isSalesOrCore(fp, true));
        seedRole("SALES_EXECUTIVE", "Sales Executive",
                "Frontline sales representative handling leads, customers, quotations, and orders.",
                salesManager, allPerms, fp -> isSalesOrCore(fp, false));

        // Finance hierarchy: FINANCE_HEAD -> FINANCE_MANAGER -> ACCOUNTANT
        SystemRoleTemplate financeHead = seedRole("FINANCE_HEAD", "Finance Head",
                "Head of Finance with approval authority over Finance Managers and Accountants.",
                owner, allPerms, fp -> isFinanceOrCore(fp, true));
        SystemRoleTemplate financeManager = seedRole("FINANCE_MANAGER", "Finance Manager",
                "Finance Manager with invoice, payment, and voucher approval authority.",
                financeHead, allPerms, fp -> isFinanceOrCore(fp, true));
        seedRole("ACCOUNTANT", "Accountant",
                "Accounting specialist handling ledgers, vouchers, invoices, and tax compliance.",
                financeManager, allPerms, fp -> isFinanceOrCore(fp, false));

        // Purchase hierarchy: PURCHASE_HEAD -> PURCHASE_MANAGER -> PURCHASE_EXECUTIVE
        SystemRoleTemplate purchaseHead = seedRole("PURCHASE_HEAD", "Purchase Head",
                "Head of Procurement with approval authority over Purchase Managers and Executives.",
                owner, allPerms, fp -> isPurchaseOrCore(fp, true));
        SystemRoleTemplate purchaseManager = seedRole("PURCHASE_MANAGER", "Purchase Manager",
                "Procurement Manager with PO, PR, and vendor bill approval authority.",
                purchaseHead, allPerms, fp -> isPurchaseOrCore(fp, true));
        seedRole("PURCHASE_EXECUTIVE", "Purchase Executive",
                "Procurement executive raising purchase requisitions, RFQs, and purchase orders.",
                purchaseManager, allPerms, fp -> isPurchaseOrCore(fp, false));

        // Inventory & HR
        seedRole("INVENTORY_MANAGER", "Inventory Manager",
                "Warehouse & inventory manager controlling stock, GRNs, items, and transfers.",
                owner, allPerms, this::isInventoryOrCore);
        seedRole("HR_MANAGER", "HR Manager",
                "Human resources manager handling employees, payroll, attendance, and leave approvals.",
                owner, allPerms, this::isHrOrCore);
        seedRole("DEPARTMENT_HEAD", "Department Head",
                "Department head with team attendance visibility, leave approvals, and employee self-service.",
                owner, allPerms, this::isDepartmentHeadOrCore);

        builtInSeeded.set(true);
    }

    private SystemRoleTemplate seedRole(String key, String descriptionLabel, String description,
                                        SystemRoleTemplate parent, List<FeaturePermission> allPerms,
                                        Predicate<FeaturePermission> matcher) {
        Optional<SystemRoleTemplate> existing = templateRepository.findByTemplateKeyIgnoreCase(key);
        if (existing.isPresent()) {
            SystemRoleTemplate tpl = existing.get();
            if ("OWNER".equalsIgnoreCase(key) || "HR_MANAGER".equalsIgnoreCase(key)) {
                List<SystemRoleTemplatePermission> existingPerms = templatePermissionRepository
                        .findBySystemRoleTemplate_Id(tpl.getId());
                Set<UUID> existingPermIds = existingPerms.stream()
                        .filter(p -> p.getPermission() != null)
                        .map(p -> p.getPermission().getId())
                        .collect(Collectors.toSet());
                for (FeaturePermission fp : allPerms) {
                    if (fp != null && fp.isActive() && matcher.test(fp) && !existingPermIds.contains(fp.getId())) {
                        templatePermissionRepository.save(SystemRoleTemplatePermission.builder()
                                .systemRoleTemplate(tpl)
                                .permission(fp)
                                .build());
                    }
                }
            }
            return tpl;
        }
        SystemRoleTemplate template = SystemRoleTemplate.builder()
                .templateKey(key)
                .name(key)
                .description(description)
                .parentTemplate(parent)
                .isSystemTemplate(true)
                .isActive(true)
                .createdByUsername("system-seed")
                .build();
        SystemRoleTemplate saved = templateRepository.save(template);

        List<SystemRoleTemplatePermission> perms = new ArrayList<>();
        for (FeaturePermission fp : allPerms) {
            if (fp != null && matcher.test(fp)) {
                perms.add(SystemRoleTemplatePermission.builder()
                        .systemRoleTemplate(saved)
                        .permission(fp)
                        .build());
            }
        }
        if (!perms.isEmpty()) {
            perms.forEach(templatePermissionRepository::save);
            saved.setPermissions(perms);
        }
        log.info("Seeded SystemRoleTemplate: key={}, parent={}, permissions={}",
                key, parent != null ? parent.getTemplateKey() : "NONE", perms.size());
        return saved;
    }

    private void ensureBuiltInSeededOnce() {
        if (!builtInSeeded.get()) {
            seedBuiltInRoleTemplatesIfMissing();
        }
    }

    @Override
    @Transactional
    public List<SystemRoleTemplateResponse> listTemplates() {
        ensureBuiltInSeededOnce();
        return templateRepository.findAllByOrderByCreatedAtAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listAvailablePermissions() {
        return featurePermissionRepository.findByActiveTrue().stream()
                .map(this::toPermissionMap)
                .toList();
    }

    @Override
    @Transactional
    public List<Map<String, Object>> createFeaturePermissions(CreateSystemPermissionRequest request) {
        if (request == null) {
            throw new BadRequestException("Permission creation request is required");
        }
        if (featureRepository == null) {
            throw new BadRequestException("Feature repository is not available");
        }

        String rawFeatureCode = request.getFeatureCode();
        List<String> requestedActions = new ArrayList<>();
        if (request.getActions() != null) {
            requestedActions.addAll(request.getActions());
        }
        if (StringUtils.hasText(request.getAction())) {
            requestedActions.add(request.getAction());
        }

        // Support permissionCode like "PROFORMA_INVOICES:APPROVE" if featureCode/action were omitted
        if (StringUtils.hasText(request.getPermissionCode()) && request.getPermissionCode().contains(":")) {
            String[] parts = request.getPermissionCode().split(":", 2);
            if (!StringUtils.hasText(rawFeatureCode)) {
                rawFeatureCode = parts[0];
            }
            if (requestedActions.isEmpty() && parts.length > 1 && StringUtils.hasText(parts[1])) {
                requestedActions.add(parts[1]);
            }
        }

        if (!StringUtils.hasText(rawFeatureCode)) {
            throw new BadRequestException("featureCode is required");
        }
        String featureCode = normalizeRoleKey(rawFeatureCode);
        if (featureCode.length() > 50) {
            featureCode = featureCode.substring(0, 50);
        }

        String moduleCode = StringUtils.hasText(request.getModuleCode())
                ? normalizeRoleKey(request.getModuleCode())
                : "CORE";
        if (moduleCode.length() > 50) {
            moduleCode = moduleCode.substring(0, 50);
        }

        List<String> normalizedActions = requestedActions.stream()
                .filter(StringUtils::hasText)
                .map(this::normalizeRoleKey)
                .map(a -> a.length() > 20 ? a.substring(0, 20) : a)
                .distinct()
                .toList();
        if (normalizedActions.isEmpty()) {
            throw new BadRequestException("At least one action (e.g. READ, CREATE, APPROVE) is required");
        }

        String finalFeatureCode = featureCode;
        String finalModuleCode = moduleCode;
        Feature feature = featureRepository.findByCodeIgnoreCase(finalFeatureCode)
                .orElseGet(() -> {
                    String displayName = StringUtils.hasText(request.getFeatureName())
                            ? request.getFeatureName().trim()
                            : humanizeCode(finalFeatureCode);
                    return featureRepository.save(Feature.builder()
                            .code(finalFeatureCode)
                            .name(displayName.length() > 100 ? displayName.substring(0, 100) : displayName)
                            .moduleName(finalModuleCode)
                            .description(StringUtils.hasText(request.getDescription())
                                    ? request.getDescription().trim()
                                    : "Custom feature " + finalFeatureCode + " under " + finalModuleCode)
                            .active(true)
                            .build());
                });

        List<FeaturePermission> createdOrExisting = new ArrayList<>();
        Optional<SystemRoleTemplate> ownerTplOpt = templateRepository.findByTemplateKeyIgnoreCase("OWNER");

        for (String action : normalizedActions) {
            String permCode = finalFeatureCode + ":" + action;
            if (permCode.length() > 80) {
                permCode = permCode.substring(0, 80);
            }
            String finalPermCode = permCode;

            FeaturePermission fp = featurePermissionRepository
                    .findByFeature_CodeIgnoreCaseAndActionIgnoreCase(finalFeatureCode, action)
                    .or(() -> featurePermissionRepository.findByPermissionCodeIgnoreCase(finalPermCode))
                    .orElseGet(() -> featurePermissionRepository.save(FeaturePermission.builder()
                            .feature(feature)
                            .action(action)
                            .permissionCode(finalPermCode)
                            .description(StringUtils.hasText(request.getDescription())
                                    ? request.getDescription().trim()
                                    : action + " access for " + feature.getName())
                            .active(true)
                            .build()));

            createdOrExisting.add(fp);

            // Keep OWNER SystemRoleTemplate in sync with newly created permissions
            if (ownerTplOpt.isPresent()) {
                SystemRoleTemplate ownerTpl = ownerTplOpt.get();
                List<SystemRoleTemplatePermission> existingOwnerPerms =
                        templatePermissionRepository.findBySystemRoleTemplate_Id(ownerTpl.getId());
                boolean alreadyLinked = existingOwnerPerms.stream()
                        .anyMatch(tp -> tp.getPermission() != null && fp.getId().equals(tp.getPermission().getId()));
                if (!alreadyLinked) {
                    templatePermissionRepository.save(SystemRoleTemplatePermission.builder()
                            .systemRoleTemplate(ownerTpl)
                            .permission(fp)
                            .build());
                }
            }
        }

        return createdOrExisting.stream().map(this::toPermissionMap).toList();
    }

    private Map<String, Object> toPermissionMap(FeaturePermission fp) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", fp.getId());
        m.put("permissionCode", fp.getPermissionCode());
        m.put("action", fp.getAction());
        m.put("featureCode", fp.getFeature() != null ? fp.getFeature().getCode() : null);
        m.put("featureName", fp.getFeature() != null ? fp.getFeature().getName() : null);
        m.put("moduleName", fp.getFeature() != null ? fp.getFeature().getModuleName() : null);
        m.put("moduleCode", fp.getFeature() != null ? fp.getFeature().getModuleName() : null);
        m.put("code", fp.getPermissionCode());
        m.put("name", fp.getFeature() != null ? fp.getFeature().getName() : fp.getPermissionCode());
        return m;
    }

    private String humanizeCode(String code) {
        return Arrays.stream(code.split("_"))
                .filter(StringUtils::hasText)
                .map(w -> w.charAt(0) + w.substring(1).toLowerCase(Locale.ROOT))
                .collect(Collectors.joining(" "));
    }

    @Override
    @Transactional
    public SystemRoleTemplateResponse createTemplate(SystemRoleTemplateRequest request, String actingUsername) {
        if (request == null || !StringUtils.hasText(request.getName())) {
            throw new BadRequestException("Role template name is required");
        }
        String normalizedKey = normalizeRoleKey(
                StringUtils.hasText(request.getTemplateKey()) ? request.getTemplateKey() : request.getName());
        if (templateRepository.existsByTemplateKeyIgnoreCase(normalizedKey)
                || templateRepository.existsByNameIgnoreCase(normalizedKey)) {
            throw new BadRequestException("System role template '" + normalizedKey + "' already exists");
        }

        SystemRoleTemplate parent = resolveValidatedParent(null, request.getParentTemplateId());
        SystemRoleTemplate saved = templateRepository.save(SystemRoleTemplate.builder()
                .templateKey(normalizedKey)
                .name(normalizedKey)
                .description(request.getDescription())
                .parentTemplate(parent)
                .isSystemTemplate(true)
                .isActive(request.getIsActive() == null || Boolean.TRUE.equals(request.getIsActive()))
                .createdByUsername(StringUtils.hasText(actingUsername) ? actingUsername : "system_admin")
                .build());

        syncTemplatePermissions(saved, request);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public SystemRoleTemplateResponse updateTemplate(UUID id, SystemRoleTemplateRequest request) {
        SystemRoleTemplate existing = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("System role template not found"));

        if (request != null && StringUtils.hasText(request.getName())) {
            String normalizedName = normalizeRoleKey(request.getName());
            if (!normalizedName.equalsIgnoreCase(existing.getName())
                    && templateRepository.existsByNameIgnoreCaseAndIdNot(normalizedName, id)) {
                throw new BadRequestException("Role template name '" + normalizedName + "' already exists");
            }
            existing.setName(normalizedName);
            if (!StringUtils.hasText(existing.getTemplateKey())) {
                existing.setTemplateKey(normalizedName);
            }
        }
        if (request != null && request.getDescription() != null) {
            existing.setDescription(request.getDescription());
        }
        if (request != null && request.getIsActive() != null) {
            existing.setActive(request.getIsActive());
        }
        if (request != null) {
            existing.setParentTemplate(resolveValidatedParent(id, request.getParentTemplateId()));
        }

        SystemRoleTemplate saved = templateRepository.save(existing);
        if (request != null && (request.getPermissionCodes() != null || request.getPermissionIds() != null)) {
            syncTemplatePermissions(saved, request);
        }
        return toResponse(saved);
    }

    @Override
    @Transactional
    public SystemRoleTemplateResponse toggleActive(UUID id) {
        SystemRoleTemplate existing = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("System role template not found"));
        existing.setActive(!existing.isActive());
        return toResponse(templateRepository.save(existing));
    }

    @Override
    @Transactional
    public void deleteTemplate(UUID id) {
        SystemRoleTemplate existing = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("System role template not found"));
        if ("OWNER".equalsIgnoreCase(existing.getTemplateKey())) {
            throw new BadRequestException("Core OWNER role template cannot be deleted");
        }
        templateRepository.delete(existing);
    }

    @Override
    @Transactional
    public void provisionDefaultRolesForCompany(Company company) {
        if (company == null || company.getId() == null) {
            return;
        }
        ensureBuiltInSeededOnce();
        List<SystemRoleTemplate> activeTemplates = templateRepository.findByIsActiveTrueOrderByCreatedAtAsc();
        syncTemplatesToCompany(company, activeTemplates, new SyncCounters());
    }

    @Override
    @Transactional
    public SystemRoleTemplateSyncResultResponse syncAllCompanies() {
        ensureBuiltInSeededOnce();
        List<SystemRoleTemplate> activeTemplates = templateRepository.findByIsActiveTrueOrderByCreatedAtAsc();
        List<Company> companies = companyRepository.findAll();
        SyncCounters counters = new SyncCounters();
        for (Company company : companies) {
            if (company != null && company.getId() != null) {
                syncTemplatesToCompany(company, activeTemplates, counters);
            }
        }
        return SystemRoleTemplateSyncResultResponse.builder()
                .templatesEvaluated(activeTemplates.size())
                .companiesTargeted(companies.size())
                .rolesCreated(counters.rolesCreated)
                .hierarchiesUpdated(counters.hierarchiesUpdated)
                .permissionsAssigned(counters.permissionsAssigned)
                .skippedExisting(counters.skippedExisting)
                .build();
    }

    private void syncTemplatesToCompany(Company company, List<SystemRoleTemplate> activeTemplates, SyncCounters counters) {
        Map<UUID, Role> clonedByTemplateId = new LinkedHashMap<>();

        // Pass 1: Create missing roles and add missing baseline permissions without overwriting custom tenant edits
        for (SystemRoleTemplate tpl : activeTemplates) {
            String roleName = StringUtils.hasText(tpl.getName()) ? tpl.getName().trim() : tpl.getTemplateKey();
            Optional<Role> existingRoleOpt = roleRepository.findByCompany_IdAndNameIgnoreCase(company.getId(), roleName);
            Role companyRole;
            if (existingRoleOpt.isPresent()) {
                companyRole = existingRoleOpt.get();
                counters.skippedExisting++;
            } else {
                companyRole = roleRepository.save(Role.builder()
                        .company(company)
                        .name(roleName)
                        .status(true)
                        .build());
                counters.rolesCreated++;
            }
            clonedByTemplateId.put(tpl.getId(), companyRole);

            List<SystemRoleTemplatePermission> tplPerms = templatePermissionRepository.findBySystemRoleTemplate_Id(tpl.getId());
            if (tplPerms != null && !tplPerms.isEmpty()) {
                Set<UUID> existingPermIds = rolePermissionRepository.findByRole_Id(companyRole.getId()).stream()
                        .filter(rp -> rp.getPermission() != null && rp.getPermission().getId() != null)
                        .map(rp -> rp.getPermission().getId())
                        .collect(Collectors.toSet());
                for (SystemRoleTemplatePermission tp : tplPerms) {
                    if (tp.getPermission() != null && tp.getPermission().getId() != null
                            && !existingPermIds.contains(tp.getPermission().getId())) {
                        rolePermissionRepository.save(RolePermission.builder()
                                .role(companyRole)
                                .permission(tp.getPermission())
                                .build());
                        existingPermIds.add(tp.getPermission().getId());
                        counters.permissionsAssigned++;
                    }
                }
            }

            // Ensure OWNER role also picks up any newly created permissions for enabled company modules
            if ("OWNER".equalsIgnoreCase(roleName) && permissionService != null && companyModuleRepository != null) {
                try {
                    List<String> enabledModules = companyModuleRepository.findByCompany_IdAndActiveTrue(company.getId())
                            .stream()
                            .filter(cm -> cm.getModule() != null && Boolean.TRUE.equals(cm.getModule().getModuleStatus()))
                            .map(cm -> cm.getModule().getName())
                            .toList();
                    permissionService.assignOwnerRolePermissions(companyRole, enabledModules, null);
                } catch (Exception ex) {
                    log.warn("Non-blocking OWNER permission refresh failed for company {}: {}", company.getId(), ex.getMessage());
                }
            }
        }

        // Pass 2: Wire parent_role_id hierarchy if not already set on company role
        for (SystemRoleTemplate tpl : activeTemplates) {
            if (tpl.getParentTemplate() == null) continue;
            Role childRole = clonedByTemplateId.get(tpl.getId());
            Role parentRole = clonedByTemplateId.get(tpl.getParentTemplate().getId());
            if (childRole != null && parentRole != null
                    && !childRole.getId().equals(parentRole.getId())
                    && childRole.getParentRole() == null) {
                childRole.setParentRole(parentRole);
                roleRepository.save(childRole);
                counters.hierarchiesUpdated++;
            }
        }
    }

    private SystemRoleTemplate resolveValidatedParent(UUID currentId, UUID parentId) {
        if (parentId == null) {
            return null;
        }
        if (currentId != null && currentId.equals(parentId)) {
            throw new BadRequestException("A role template cannot be its own parent");
        }
        SystemRoleTemplate parent = templateRepository.findById(parentId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent system role template not found"));
        Set<UUID> visited = new HashSet<>();
        if (currentId != null) {
            visited.add(currentId);
        }
        SystemRoleTemplate cursor = parent;
        while (cursor != null) {
            if (!visited.add(cursor.getId())) {
                throw new BadRequestException("Circular parent role template hierarchy is not allowed");
            }
            cursor = cursor.getParentTemplate();
        }
        return parent;
    }

    private void syncTemplatePermissions(SystemRoleTemplate template, SystemRoleTemplateRequest request) {
        templatePermissionRepository.deleteBySystemRoleTemplate_Id(template.getId());
        List<FeaturePermission> resolved = new ArrayList<>();
        if (request.getPermissionIds() != null && !request.getPermissionIds().isEmpty()) {
            resolved.addAll(featurePermissionRepository.findAllById(request.getPermissionIds()));
        } else if (request.getPermissionCodes() != null && !request.getPermissionCodes().isEmpty()) {
            for (String code : request.getPermissionCodes()) {
                if (StringUtils.hasText(code)) {
                    featurePermissionRepository.findByPermissionCodeIgnoreCase(code.trim()).ifPresent(resolved::add);
                }
            }
        }
        List<SystemRoleTemplatePermission> saved = new ArrayList<>();
        Set<UUID> seen = new HashSet<>();
        for (FeaturePermission fp : resolved) {
            if (fp != null && fp.getId() != null && seen.add(fp.getId())) {
                saved.add(templatePermissionRepository.save(SystemRoleTemplatePermission.builder()
                        .systemRoleTemplate(template)
                        .permission(fp)
                        .build()));
            }
        }
        template.setPermissions(saved);
    }

    private SystemRoleTemplateResponse toResponse(SystemRoleTemplate tpl) {
        List<SystemRoleTemplatePermission> repoPerms = templatePermissionRepository.findBySystemRoleTemplate_Id(tpl.getId());
        List<SystemRoleTemplatePermission> perms = (repoPerms != null && !repoPerms.isEmpty())
                ? repoPerms
                : (tpl.getPermissions() != null ? tpl.getPermissions() : Collections.emptyList());
        List<String> codes = perms.stream()
                .filter(p -> p.getPermission() != null && p.getPermission().getPermissionCode() != null)
                .map(p -> p.getPermission().getPermissionCode())
                .sorted()
                .toList();
        List<UUID> permIds = perms.stream()
                .filter(p -> p.getPermission() != null && p.getPermission().getId() != null)
                .map(p -> p.getPermission().getId())
                .toList();
        return SystemRoleTemplateResponse.builder()
                .id(tpl.getId())
                .templateKey(tpl.getTemplateKey())
                .name(tpl.getName())
                .description(tpl.getDescription())
                .parentTemplateId(tpl.getParentTemplate() != null ? tpl.getParentTemplate().getId() : null)
                .parentTemplateName(tpl.getParentTemplate() != null ? tpl.getParentTemplate().getName() : null)
                .isSystemTemplate(tpl.isSystemTemplate())
                .isActive(tpl.isActive())
                .createdByUsername(tpl.getCreatedByUsername())
                .permissionCodes(codes)
                .permissionIds(permIds)
                .permissionCount(codes.size())
                .createdAt(tpl.getCreatedAt())
                .updatedAt(tpl.getUpdatedAt())
                .build();
    }

    private String normalizeRoleKey(String raw) {
        String cleaned = raw.trim().toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (!StringUtils.hasText(cleaned)) {
            throw new BadRequestException("Role key must contain alphanumeric characters");
        }
        return cleaned;
    }

    private boolean isCoreBaseline(FeaturePermission fp) {
        String code = fp.getPermissionCode() != null ? fp.getPermissionCode().toUpperCase(Locale.ROOT) : "";
        return "DASHBOARD:READ".equals(code) || "ORGANIZATION_APPEARANCE:READ".equals(code);
    }

    private boolean isSalesOrCore(FeaturePermission fp, boolean includeApproval) {
        if (isCoreBaseline(fp)) return true;
        String mod = fp.getFeature() != null && fp.getFeature().getModuleName() != null
                ? fp.getFeature().getModuleName().toUpperCase(Locale.ROOT) : "";
        String feat = fp.getFeature() != null && fp.getFeature().getCode() != null
                ? fp.getFeature().getCode().toUpperCase(Locale.ROOT) : "";
        String action = fp.getAction() != null ? fp.getAction().toUpperCase(Locale.ROOT) : "";
        boolean isSalesDomain = mod.contains("SALE") || mod.contains("CRM")
                || feat.contains("CUSTOMER") || feat.contains("QUOTATION") || feat.contains("ORDER")
                || feat.contains("PROFORMA") || feat.contains("DELIVERY") || feat.contains("INVOICE");
        if (includeApproval && mod.contains("WORKFLOW")) {
            return action.equals("READ") || action.equals("VIEW") || action.equals("APPROVE") || action.equals("REJECT");
        }
        if (!isSalesDomain) return false;
        if (!includeApproval) {
            return !action.equals("APPROVE") && !action.equals("REJECT") && !action.equals("DELETE");
        }
        return true;
    }

    private boolean isFinanceOrCore(FeaturePermission fp, boolean includeApproval) {
        if (isCoreBaseline(fp) || isHrSelfService(fp)) return true;
        String mod = fp.getFeature() != null && fp.getFeature().getModuleName() != null
                ? fp.getFeature().getModuleName().toUpperCase(Locale.ROOT) : "";
        String feat = fp.getFeature() != null && fp.getFeature().getCode() != null
                ? fp.getFeature().getCode().toUpperCase(Locale.ROOT) : "";
        String action = fp.getAction() != null ? fp.getAction().toUpperCase(Locale.ROOT) : "";
        if ("READ".equals(action) && ("PAYROLL".equals(feat) || "HR_REPORTS".equals(feat) || "PAYSLIPS".equals(feat))) {
            return true;
        }
        boolean isFinanceDomain = mod.contains("ACCOUNT") || mod.contains("FINANCE")
                || feat.contains("INVOICE") || feat.contains("PAYMENT") || feat.contains("RECEIPT")
                || feat.contains("VOUCHER") || feat.contains("LEDGER") || feat.contains("TAX") || feat.contains("HSN");
        if (!isFinanceDomain) return false;
        if (!includeApproval) {
            return !action.equals("APPROVE") && !action.equals("REJECT") && !action.equals("DELETE");
        }
        return true;
    }

    private boolean isHrSelfService(FeaturePermission fp) {
        String feat = fp.getFeature() != null && fp.getFeature().getCode() != null
                ? fp.getFeature().getCode().toUpperCase(Locale.ROOT) : "";
        String action = fp.getAction() != null ? fp.getAction().toUpperCase(Locale.ROOT) : "";
        if ("ESS".equals(feat)) {
            return "READ".equals(action) || "CREATE".equals(action) || "UPDATE".equals(action) || "WRITE".equals(action);
        }
        if ("LEAVE".equals(feat)) {
            return "READ".equals(action) || "CREATE".equals(action) || "WRITE".equals(action);
        }
        if ("PAYSLIPS".equals(feat) || "HOLIDAYS".equals(feat) || "ATTENDANCE".equals(feat)) {
            return "READ".equals(action);
        }
        return false;
    }

    private boolean isDepartmentHeadOrCore(FeaturePermission fp) {
        if (isCoreBaseline(fp) || isHrSelfService(fp)) return true;
        String feat = fp.getFeature() != null && fp.getFeature().getCode() != null
                ? fp.getFeature().getCode().toUpperCase(Locale.ROOT) : "";
        String action = fp.getAction() != null ? fp.getAction().toUpperCase(Locale.ROOT) : "";
        if ("EMPLOYEES".equals(feat)) return "READ".equals(action);
        if ("ATTENDANCE".equals(feat)) return "READ".equals(action) || "UPDATE".equals(action);
        if ("LEAVE".equals(feat)) return "READ".equals(action) || "APPROVE".equals(action) || "REJECT".equals(action);
        return false;
    }

    private boolean isPurchaseOrCore(FeaturePermission fp, boolean includeApproval) {
        if (isCoreBaseline(fp)) return true;
        String mod = fp.getFeature() != null && fp.getFeature().getModuleName() != null
                ? fp.getFeature().getModuleName().toUpperCase(Locale.ROOT) : "";
        String feat = fp.getFeature() != null && fp.getFeature().getCode() != null
                ? fp.getFeature().getCode().toUpperCase(Locale.ROOT) : "";
        String action = fp.getAction() != null ? fp.getAction().toUpperCase(Locale.ROOT) : "";
        boolean isPurchaseDomain = mod.contains("PURCHASE") || mod.contains("PROCUREMENT")
                || feat.contains("VENDOR") || feat.contains("PO") || feat.contains("BILL") || feat.contains("GRN");
        if (!isPurchaseDomain) return false;
        if (!includeApproval) {
            return !action.equals("APPROVE") && !action.equals("REJECT") && !action.equals("DELETE");
        }
        return true;
    }

    private boolean isInventoryOrCore(FeaturePermission fp) {
        if (isCoreBaseline(fp)) return true;
        String mod = fp.getFeature() != null && fp.getFeature().getModuleName() != null
                ? fp.getFeature().getModuleName().toUpperCase(Locale.ROOT) : "";
        String feat = fp.getFeature() != null && fp.getFeature().getCode() != null
                ? fp.getFeature().getCode().toUpperCase(Locale.ROOT) : "";
        return mod.contains("INVENTORY") || mod.contains("STOCK")
                || feat.contains("ITEM") || feat.contains("WAREHOUSE") || feat.contains("PRODUCT") || feat.contains("TRANSFER");
    }

    private boolean isHrOrCore(FeaturePermission fp) {
        if (isCoreBaseline(fp)) return true;
        String mod = fp.getFeature() != null && fp.getFeature().getModuleName() != null
                ? fp.getFeature().getModuleName().toUpperCase(Locale.ROOT) : "";
        String feat = fp.getFeature() != null && fp.getFeature().getCode() != null
                ? fp.getFeature().getCode().toUpperCase(Locale.ROOT) : "";
        return mod.contains("HR") || mod.contains("EMPLOYEE")
                || feat.contains("PAYROLL") || feat.contains("ATTENDANCE") || feat.contains("LEAVE");
    }

    private static class SyncCounters {
        int rolesCreated;
        int hierarchiesUpdated;
        int permissionsAssigned;
        int skippedExisting;
    }
}
