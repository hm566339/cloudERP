package com.erp.auth_service.service;

import com.erp.auth_service.dto.request.CreateRoleRequest;
import com.erp.auth_service.dto.response.RoleResponse;
import com.erp.auth_service.exception.BadRequestException;
import com.erp.auth_service.mapper.RoleMapper;
import com.erp.auth_service.model.Company;
import com.erp.auth_service.model.Role;
import com.erp.auth_service.repository.*;
import com.erp.auth_service.service.impl.RoleServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoleHierarchyServiceTest {

    @Mock private RoleRepository roleRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private UserRoleRepository userRoleRepository;
    @Mock private RoleMapper roleMapper;
    @Mock private FeaturePermissionRepository featurePermissionRepository;
    @Mock private RolePermissionRepository rolePermissionRepository;
    @Mock private OrganizationMemberRepository organizationMemberRepository;

    @InjectMocks
    private RoleServiceImpl roleService;

    private UUID companyAId;
    private UUID companyBId;
    private Company companyA;
    private Company companyB;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        companyAId = UUID.randomUUID();
        companyBId = UUID.randomUUID();
        companyA = Company.builder().id(companyAId).companyName("Company A").build();
        companyB = Company.builder().id(companyBId).companyName("Company B").build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createRoleWithSameCompanyParentSucceeds() {
        UUID parentId = UUID.randomUUID();
        Role parentRole = Role.builder().id(parentId).name("SALES_HEAD").company(companyA).status(true).build();

        CreateRoleRequest req = new CreateRoleRequest();
        req.setName("SALES_MANAGER");
        req.setStatus(true);
        req.setParentRoleId(parentId);

        when(companyRepository.findById(companyAId)).thenReturn(Optional.of(companyA));
        when(roleRepository.existsByCompany_IdAndNameIgnoreCase(companyAId, "SALES_MANAGER")).thenReturn(false);
        when(roleRepository.findById(parentId)).thenReturn(Optional.of(parentRole));
        when(roleMapper.toRole(req)).thenReturn(Role.builder().name("SALES_MANAGER").status(true).build());
        when(roleRepository.save(any(Role.class))).thenAnswer(inv -> {
            Role r = inv.getArgument(0);
            r.setId(UUID.randomUUID());
            return r;
        });
        when(roleMapper.toRoleResponse(any(Role.class))).thenAnswer(inv -> {
            Role r = inv.getArgument(0);
            return RoleResponse.builder()
                    .id(r.getId())
                    .name(r.getName())
                    .status(r.isStatus())
                    .parentRoleId(r.getParentRole() != null ? r.getParentRole().getId() : null)
                    .parentRoleName(r.getParentRole() != null ? r.getParentRole().getName() : null)
                    .build();
        });

        RoleResponse res = roleService.createRole(companyAId, req);

        assertEquals("SALES_MANAGER", res.getName());
        assertEquals(parentId, res.getParentRoleId());
        assertEquals("SALES_HEAD", res.getParentRoleName());
    }

    @Test
    void createRoleWithCrossCompanyParentIsBlocked() {
        UUID parentInCompanyB = UUID.randomUUID();
        Role foreignParent = Role.builder().id(parentInCompanyB).name("SALES_HEAD").company(companyB).status(true).build();

        CreateRoleRequest req = new CreateRoleRequest();
        req.setName("SALES_MANAGER");
        req.setStatus(true);
        req.setParentRoleId(parentInCompanyB);

        when(companyRepository.findById(companyAId)).thenReturn(Optional.of(companyA));
        when(roleRepository.existsByCompany_IdAndNameIgnoreCase(companyAId, "SALES_MANAGER")).thenReturn(false);
        when(roleRepository.findById(parentInCompanyB)).thenReturn(Optional.of(foreignParent));
        when(roleMapper.toRole(req)).thenReturn(Role.builder().name("SALES_MANAGER").status(true).build());

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> roleService.createRole(companyAId, req));
        assertTrue(ex.getMessage().contains("same company"));
        verify(roleRepository, never()).save(any());
    }

    @Test
    void updateRolePreventsCircularHierarchy() {
        UUID roleAId = UUID.randomUUID();
        UUID roleBId = UUID.randomUUID();
        Role roleA = Role.builder().id(roleAId).name("SALES_HEAD").company(companyA).status(true).build();
        Role roleB = Role.builder().id(roleBId).name("SALES_MANAGER").company(companyA).parentRole(roleA).status(true).build();

        CreateRoleRequest updateReq = new CreateRoleRequest();
        updateReq.setName("SALES_HEAD");
        updateReq.setStatus(true);
        updateReq.setParentRoleId(roleBId);

        when(roleRepository.findById(roleAId)).thenReturn(Optional.of(roleA));
        when(roleRepository.findById(roleBId)).thenReturn(Optional.of(roleB));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> roleService.updateRole(roleAId, updateReq));
        assertTrue(ex.getMessage().contains("Circular"));
        verify(roleRepository, never()).save(any());
    }
}
