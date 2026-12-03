package com.erp.auth_service.service;

import com.erp.auth_service.dto.platform.CreateSystemPermissionRequest;
import com.erp.auth_service.dto.platform.SystemRoleTemplateRequest;
import com.erp.auth_service.dto.platform.SystemRoleTemplateResponse;
import com.erp.auth_service.dto.platform.SystemRoleTemplateSyncResultResponse;
import com.erp.auth_service.exception.BadRequestException;
import com.erp.auth_service.model.*;
import com.erp.auth_service.repository.*;
import com.erp.auth_service.service.platform.impl.SystemAdminRoleTemplateServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class SystemAdminRoleTemplateServiceTest {

    private Map<UUID, SystemRoleTemplate> templateStore;
    private Map<UUID, SystemRoleTemplatePermission> tplPermStore;
    private Map<UUID, Role> roleStore;
    private Map<UUID, RolePermission> rolePermStore;
    private List<Company> companyStore;
    private List<Feature> featureStore;
    private List<FeaturePermission> featurePermStore;
    private SystemAdminRoleTemplateServiceImpl service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        templateStore = new LinkedHashMap<>();
        tplPermStore = new LinkedHashMap<>();
        roleStore = new LinkedHashMap<>();
        rolePermStore = new LinkedHashMap<>();
        companyStore = new ArrayList<>();
        featureStore = new ArrayList<>();
        featurePermStore = new ArrayList<>();

        Feature salesFeature = Feature.builder().id(UUID.randomUUID()).code("QUOTATIONS").name("Quotations").moduleName("SALES").build();
        Feature dashFeature = Feature.builder().id(UUID.randomUUID()).code("DASHBOARD").name("Dashboard").moduleName("CORE").build();
        featureStore.add(salesFeature);
        featureStore.add(dashFeature);
        featurePermStore.add(FeaturePermission.builder().id(UUID.randomUUID()).feature(dashFeature).action("READ").permissionCode("DASHBOARD:READ").active(true).build());
        featurePermStore.add(FeaturePermission.builder().id(UUID.randomUUID()).feature(salesFeature).action("READ").permissionCode("QUOTATIONS:READ").active(true).build());
        featurePermStore.add(FeaturePermission.builder().id(UUID.randomUUID()).feature(salesFeature).action("APPROVE").permissionCode("QUOTATIONS:APPROVE").active(true).build());

        SystemRoleTemplateRepository templateRepo = (SystemRoleTemplateRepository) Proxy.newProxyInstance(
                SystemRoleTemplateRepository.class.getClassLoader(),
                new Class<?>[]{SystemRoleTemplateRepository.class},
                (proxy, method, args) -> {
                    String m = method.getName();
                    if ("save".equals(m)) {
                        SystemRoleTemplate t = (SystemRoleTemplate) args[0];
                        if (t.getId() == null) t.setId(UUID.randomUUID());
                        templateStore.put(t.getId(), t);
                        return t;
                    }
                    if ("findAllByOrderByCreatedAtAsc".equals(m)) {
                        return new ArrayList<>(templateStore.values());
                    }
                    if ("findByIsActiveTrueOrderByCreatedAtAsc".equals(m)) {
                        return templateStore.values().stream().filter(SystemRoleTemplate::isActive).toList();
                    }
                    if ("findById".equals(m)) {
                        return Optional.ofNullable(templateStore.get(args[0]));
                    }
                    if ("findByTemplateKeyIgnoreCase".equals(m)) {
                        String key = (String) args[0];
                        return templateStore.values().stream()
                                .filter(t -> key.equalsIgnoreCase(t.getTemplateKey()))
                                .findFirst();
                    }
                    if ("existsByTemplateKeyIgnoreCase".equals(m)) {
                        String key = (String) args[0];
                        return templateStore.values().stream().anyMatch(t -> key.equalsIgnoreCase(t.getTemplateKey()));
                    }
                    if ("existsByNameIgnoreCase".equals(m)) {
                        String name = (String) args[0];
                        return templateStore.values().stream().anyMatch(t -> name.equalsIgnoreCase(t.getName()));
                    }
                    if ("existsByNameIgnoreCaseAndIdNot".equals(m)) {
                        String name = (String) args[0];
                        UUID id = (UUID) args[1];
                        return templateStore.values().stream().anyMatch(t -> !id.equals(t.getId()) && name.equalsIgnoreCase(t.getName()));
                    }
                    if ("delete".equals(m)) {
                        SystemRoleTemplate t = (SystemRoleTemplate) args[0];
                        templateStore.remove(t.getId());
                        return null;
                    }
                    return null;
                });

        SystemRoleTemplatePermissionRepository tplPermRepo = (SystemRoleTemplatePermissionRepository) Proxy.newProxyInstance(
                SystemRoleTemplatePermissionRepository.class.getClassLoader(),
                new Class<?>[]{SystemRoleTemplatePermissionRepository.class},
                (proxy, method, args) -> {
                    String m = method.getName();
                    if ("save".equals(m)) {
                        SystemRoleTemplatePermission p = (SystemRoleTemplatePermission) args[0];
                        if (p.getId() == null) p.setId(UUID.randomUUID());
                        tplPermStore.put(p.getId(), p);
                        return p;
                    }
                    if ("findBySystemRoleTemplate_Id".equals(m)) {
                        UUID tid = (UUID) args[0];
                        return tplPermStore.values().stream()
                                .filter(p -> p.getSystemRoleTemplate() != null && tid.equals(p.getSystemRoleTemplate().getId()))
                                .toList();
                    }
                    if ("deleteBySystemRoleTemplate_Id".equals(m)) {
                        UUID tid = (UUID) args[0];
                        tplPermStore.values().removeIf(p -> p.getSystemRoleTemplate() != null && tid.equals(p.getSystemRoleTemplate().getId()));
                        return null;
                    }
                    return null;
                });

        FeaturePermissionRepository fpRepo = (FeaturePermissionRepository) Proxy.newProxyInstance(
                FeaturePermissionRepository.class.getClassLoader(),
                new Class<?>[]{FeaturePermissionRepository.class},
                (proxy, method, args) -> {
                    String m = method.getName();
                    if ("save".equals(m)) {
                        FeaturePermission fp = (FeaturePermission) args[0];
                        if (fp.getId() == null) fp.setId(UUID.randomUUID());
                        featurePermStore.add(fp);
                        return fp;
                    }
                    if ("findByFeature_CodeIgnoreCaseAndActionIgnoreCase".equals(m)) {
                        String fc = (String) args[0];
                        String act = (String) args[1];
                        return featurePermStore.stream()
                                .filter(fp -> fp.getFeature() != null && fc.equalsIgnoreCase(fp.getFeature().getCode())
                                        && act.equalsIgnoreCase(fp.getAction()))
                                .findFirst();
                    }
                    if ("findByPermissionCodeIgnoreCase".equals(m)) {
                        String pc = (String) args[0];
                        return featurePermStore.stream()
                                .filter(fp -> pc.equalsIgnoreCase(fp.getPermissionCode()))
                                .findFirst();
                    }
                    if ("findByActiveTrue".equals(m)) {
                        return featurePermStore;
                    }
                    if ("findAllById".equals(m)) {
                        Iterable<UUID> ids = (Iterable<UUID>) args[0];
                        Set<UUID> set = new HashSet<>();
                        ids.forEach(set::add);
                        return featurePermStore.stream().filter(fp -> set.contains(fp.getId())).toList();
                    }
                    return null;
                });

        CompanyRepository companyRepo = (CompanyRepository) Proxy.newProxyInstance(
                CompanyRepository.class.getClassLoader(),
                new Class<?>[]{CompanyRepository.class},
                (proxy, method, args) -> "findAll".equals(method.getName()) ? companyStore : null);

        RoleRepository roleRepo = (RoleRepository) Proxy.newProxyInstance(
                RoleRepository.class.getClassLoader(),
                new Class<?>[]{RoleRepository.class},
                (proxy, method, args) -> {
                    String m = method.getName();
                    if ("save".equals(m)) {
                        Role r = (Role) args[0];
                        if (r.getId() == null) r.setId(UUID.randomUUID());
                        roleStore.put(r.getId(), r);
                        return r;
                    }
                    if ("findByCompany_IdAndNameIgnoreCase".equals(m)) {
                        UUID cId = (UUID) args[0];
                        String name = (String) args[1];
                        return roleStore.values().stream()
                                .filter(r -> r.getCompany() != null && cId.equals(r.getCompany().getId()) && name.equalsIgnoreCase(r.getName()))
                                .findFirst();
                    }
                    return null;
                });

        RolePermissionRepository rolePermRepo = (RolePermissionRepository) Proxy.newProxyInstance(
                RolePermissionRepository.class.getClassLoader(),
                new Class<?>[]{RolePermissionRepository.class},
                (proxy, method, args) -> {
                    String m = method.getName();
                    if ("save".equals(m)) {
                        RolePermission rp = (RolePermission) args[0];
                        rolePermStore.put(UUID.randomUUID(), rp);
                        return rp;
                    }
                    if ("findByRole_Id".equals(m)) {
                        UUID rId = (UUID) args[0];
                        return rolePermStore.values().stream()
                                .filter(rp -> rp.getRole() != null && rId.equals(rp.getRole().getId()))
                                .toList();
                    }
                    return null;
                });

        FeatureRepository featureRepo = (FeatureRepository) Proxy.newProxyInstance(
                FeatureRepository.class.getClassLoader(),
                new Class<?>[]{FeatureRepository.class},
                (proxy, method, args) -> {
                    String m = method.getName();
                    if ("save".equals(m)) {
                        Feature f = (Feature) args[0];
                        if (f.getId() == null) f.setId(UUID.randomUUID());
                        featureStore.add(f);
                        return f;
                    }
                    if ("findByCodeIgnoreCase".equals(m)) {
                        String code = (String) args[0];
                        return featureStore.stream().filter(f -> code.equalsIgnoreCase(f.getCode())).findFirst();
                    }
                    return null;
                });

        service = new SystemAdminRoleTemplateServiceImpl(
                templateRepo, tplPermRepo, fpRepo, companyRepo, roleRepo, rolePermRepo);
        service.setFeatureRepository(featureRepo);
    }

    @Test
    void seedsBuiltInRoleTemplatesWithHierarchyIdempotently() {
        List<SystemRoleTemplateResponse> first = service.listTemplates();
        assertEquals(13, first.size());

        SystemRoleTemplateResponse salesManager = first.stream()
                .filter(t -> "SALES_MANAGER".equals(t.getTemplateKey()))
                .findFirst()
                .orElseThrow();
        assertEquals("SALES_HEAD", salesManager.getParentTemplateName());
        assertTrue(salesManager.getPermissionCodes().contains("QUOTATIONS:APPROVE"));

        SystemRoleTemplateResponse salesExec = first.stream()
                .filter(t -> "SALES_EXECUTIVE".equals(t.getTemplateKey()))
                .findFirst()
                .orElseThrow();
        assertEquals("SALES_MANAGER", salesExec.getParentTemplateName());
        assertFalse(salesExec.getPermissionCodes().contains("QUOTATIONS:APPROVE"));

        service.seedBuiltInRoleTemplatesIfMissing();
        assertEquals(13, service.listTemplates().size());
    }

    @Test
    void provisionDefaultRolesForCompanyPreservesParentRoleHierarchy() {
        Company comp = Company.builder().id(UUID.randomUUID()).companyName("Kasera Corp").build();
        service.provisionDefaultRolesForCompany(comp);

        List<Role> companyRoles = roleStore.values().stream()
                .filter(r -> comp.getId().equals(r.getCompany().getId()))
                .toList();
        assertEquals(13, companyRoles.size());

        Role salesManager = companyRoles.stream().filter(r -> "SALES_MANAGER".equals(r.getName())).findFirst().orElseThrow();
        Role salesHead = companyRoles.stream().filter(r -> "SALES_HEAD".equals(r.getName())).findFirst().orElseThrow();
        assertNotNull(salesManager.getParentRole());
        assertEquals(salesHead.getId(), salesManager.getParentRole().getId());
    }

    @Test
    void updateTemplatePreventsCircularHierarchy() {
        List<SystemRoleTemplateResponse> list = service.listTemplates();
        SystemRoleTemplateResponse salesHead = list.stream().filter(t -> "SALES_HEAD".equals(t.getTemplateKey())).findFirst().orElseThrow();
        SystemRoleTemplateResponse salesExec = list.stream().filter(t -> "SALES_EXECUTIVE".equals(t.getTemplateKey())).findFirst().orElseThrow();

        SystemRoleTemplateRequest cycleReq = SystemRoleTemplateRequest.builder()
                .name("SALES_HEAD")
                .parentTemplateId(salesExec.getId())
                .build();

        assertThrows(BadRequestException.class, () -> service.updateTemplate(salesHead.getId(), cycleReq));
    }

    @Test
    void syncAllCompaniesIsIdempotentAcrossMultipleTenants() {
        Company c1 = Company.builder().id(UUID.randomUUID()).companyName("Company 1").build();
        Company c2 = Company.builder().id(UUID.randomUUID()).companyName("Company 2").build();
        companyStore.addAll(List.of(c1, c2));

        SystemRoleTemplateSyncResultResponse firstSync = service.syncAllCompanies();
        assertEquals(13, firstSync.getTemplatesEvaluated());
        assertEquals(2, firstSync.getCompaniesTargeted());
        assertEquals(26, firstSync.getRolesCreated());
        assertEquals(24, firstSync.getHierarchiesUpdated()); // 12 child roles * 2 companies

        SystemRoleTemplateSyncResultResponse secondSync = service.syncAllCompanies();
        assertEquals(0, secondSync.getRolesCreated());
        assertEquals(0, secondSync.getHierarchiesUpdated());
        assertEquals(26, secondSync.getSkippedExisting());
    }

    @Test
    void createFeaturePermissionsSupportsBatchAndPreventsDuplicates() {
        service.seedBuiltInRoleTemplatesIfMissing();
        int initialCount = featurePermStore.size();

        List<Map<String, Object>> created = service.createFeaturePermissions(
                CreateSystemPermissionRequest.builder()
                        .moduleCode("SALES")
                        .featureCode("proforma invoices")
                        .actions(List.of("READ", "APPROVE"))
                        .build());

        assertEquals(2, created.size());
        assertEquals(initialCount + 2, featurePermStore.size());
        assertTrue(created.stream().anyMatch(m -> "PROFORMA_INVOICES:READ".equals(m.get("permissionCode"))));
        assertTrue(created.stream().anyMatch(m -> "PROFORMA_INVOICES:APPROVE".equals(m.get("permissionCode"))));

        // Duplicate call returns existing permissions without creating duplicates
        List<Map<String, Object>> repeat = service.createFeaturePermissions(
                CreateSystemPermissionRequest.builder()
                        .moduleCode("SALES")
                        .featureCode("PROFORMA_INVOICES")
                        .action("APPROVE")
                        .build());
        assertEquals(1, repeat.size());
        assertEquals(initialCount + 2, featurePermStore.size());

        // OWNER template automatically includes the new permissions
        SystemRoleTemplateResponse owner = service.listTemplates().stream()
                .filter(t -> "OWNER".equals(t.getTemplateKey()))
                .findFirst()
                .orElseThrow();
        assertTrue(owner.getPermissionCodes().contains("PROFORMA_INVOICES:READ"));
        assertTrue(owner.getPermissionCodes().contains("PROFORMA_INVOICES:APPROVE"));
    }
}
