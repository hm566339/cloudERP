package com.erp.auth_service.service;

import com.erp.auth_service.dto.user_manual.*;
import com.erp.auth_service.model.Company;
import com.erp.auth_service.model.UserManualFile;
import com.erp.auth_service.model.UserManualFolder;
import com.erp.auth_service.repository.CompanyRepository;
import com.erp.auth_service.repository.UserManualFileRepository;
import com.erp.auth_service.repository.UserManualFolderRepository;
import com.erp.auth_service.service.impl.UserManualServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserManualServiceImplTest {

    @Mock
    private UserManualFolderRepository folderRepository;
    @Mock
    private UserManualFileRepository fileRepository;
    @Mock
    private CompanyRepository companyRepository;

    private UserManualServiceImpl service;

    private final List<UserManualFolder> folderStore = new ArrayList<>();
    private final List<UserManualFile> fileStore = new ArrayList<>();

    @BeforeEach
    void setUp() {
        service = new UserManualServiceImpl(folderRepository, fileRepository, companyRepository);

        when(folderRepository.save(any(UserManualFolder.class))).thenAnswer(inv -> {
            UserManualFolder f = inv.getArgument(0);
            if (f.getId() == null) f.setId(UUID.randomUUID());
            folderStore.removeIf(x -> x.getId().equals(f.getId()));
            folderStore.add(f);
            return f;
        });
        when(fileRepository.save(any(UserManualFile.class))).thenAnswer(inv -> {
            UserManualFile f = inv.getArgument(0);
            if (f.getId() == null) f.setId(UUID.randomUUID());
            fileStore.removeIf(x -> x.getId().equals(f.getId()));
            fileStore.add(f);
            return f;
        });

        when(folderRepository.findFirstByCompanyIdIsNullAndSlugIgnoreCaseAndParentIdAndIsDeletedFalse(any(), any()))
                .thenAnswer(inv -> {
                    String slug = inv.getArgument(0);
                    UUID parentId = inv.getArgument(1);
                    return folderStore.stream()
                            .filter(f -> f.getCompanyId() == null && !Boolean.TRUE.equals(f.getIsDeleted())
                                    && Objects.equals(f.getParentId(), parentId)
                                    && f.getSlug() != null && f.getSlug().equalsIgnoreCase(slug))
                            .findFirst();
                });

        when(fileRepository.existsByFolderIdAndIsDeletedFalse(any())).thenAnswer(inv -> {
            UUID folderId = inv.getArgument(0);
            return fileStore.stream().anyMatch(f -> f.getFolderId().equals(folderId) && !Boolean.TRUE.equals(f.getIsDeleted()));
        });
    }

    @Test
    void seedsTenModuleFoldersAndSyncsNestedSubFoldersToCompanies() {
        when(folderRepository.findByCompanyIdIsNullAndIsDeletedFalseOrderBySortOrderAscNameAsc())
                .thenAnswer(inv -> folderStore.stream()
                        .filter(f -> f.getCompanyId() == null && !Boolean.TRUE.equals(f.getIsDeleted()))
                        .sorted(Comparator.comparing(UserManualFolder::getSortOrder))
                        .toList());
        when(fileRepository.findByCompanyIdIsNullAndIsDeletedFalseOrderBySortOrderAscTitleAsc())
                .thenAnswer(inv -> fileStore.stream()
                        .filter(f -> f.getCompanyId() == null && !Boolean.TRUE.equals(f.getIsDeleted()))
                        .toList());
        when(folderRepository.findByCompanyIdIsNullAndIsPublishedTrueAndIsDeletedFalseOrderBySortOrderAscNameAsc())
                .thenAnswer(inv -> folderStore.stream()
                        .filter(f -> f.getCompanyId() == null && Boolean.TRUE.equals(f.getIsPublished()) && !Boolean.TRUE.equals(f.getIsDeleted()))
                        .sorted(Comparator.comparing(UserManualFolder::getSortOrder))
                        .toList());
        when(fileRepository.findByCompanyIdIsNullAndStatusAndIsDeletedFalseOrderBySortOrderAscTitleAsc("PUBLISHED"))
                .thenAnswer(inv -> fileStore.stream()
                        .filter(f -> f.getCompanyId() == null && "PUBLISHED".equals(f.getStatus()) && !Boolean.TRUE.equals(f.getIsDeleted()))
                        .toList());

        UserManualTreeResponse platformTree = service.getPlatformTree();
        assertEquals(10, platformTree.getFolders().size());
        assertFalse(Boolean.TRUE.equals(platformTree.getReadOnly()));

        UUID salesId = platformTree.getFolders().get(0).getId();
        when(folderRepository.findById(salesId)).thenReturn(
                folderStore.stream().filter(f -> f.getId().equals(salesId)).findFirst()
        );

        UserManualFolderDto subFolder = service.createFolder(
                UserManualFolderDto.builder().name("Quotations").parentId(salesId).build(),
                "sysadmin@mark2.in"
        );
        assertEquals(salesId, subFolder.getParentId());

        when(folderRepository.findById(subFolder.getId())).thenReturn(
                folderStore.stream().filter(f -> f.getId().equals(subFolder.getId())).findFirst()
        );
        UserManualFileDto customFile = service.createFile(
                UserManualFileDto.builder()
                        .folderId(subFolder.getId())
                        .title("Quotation Approval Flow")
                        .contentMarkdown("# Quotations")
                        .status("PUBLISHED")
                        .build(),
                "sysadmin@mark2.in"
        );
        assertEquals("PUBLISHED", customFile.getStatus());

        UUID companyId = UUID.randomUUID();
        Company company = new Company();
        company.setId(companyId);
        when(companyRepository.findAll()).thenReturn(List.of(company));
        when(folderRepository.findFirstByCompanyIdAndSourceFolderIdAndIsDeletedFalse(any(), any()))
                .thenAnswer(inv -> {
                    UUID cid = inv.getArgument(0);
                    UUID srcId = inv.getArgument(1);
                    return folderStore.stream()
                            .filter(f -> cid.equals(f.getCompanyId()) && srcId.equals(f.getSourceFolderId()) && !Boolean.TRUE.equals(f.getIsDeleted()))
                            .findFirst();
                });
        when(fileRepository.findFirstByCompanyIdAndSourceFileIdAndIsDeletedFalse(any(), any()))
                .thenAnswer(inv -> {
                    UUID cid = inv.getArgument(0);
                    UUID srcId = inv.getArgument(1);
                    return fileStore.stream()
                            .filter(f -> cid.equals(f.getCompanyId()) && srcId.equals(f.getSourceFileId()) && !Boolean.TRUE.equals(f.getIsDeleted()))
                            .findFirst();
                });

        UserManualSyncResultDto syncResult = service.syncToAllCompanies(false);
        assertEquals(1, syncResult.getCompaniesTargeted());
        assertEquals(11, syncResult.getFoldersProvisioned());
        assertEquals(11, syncResult.getFilesProvisioned());

        when(folderRepository.findByCompanyIdAndIsPublishedTrueAndIsDeletedFalseOrderBySortOrderAscNameAsc(companyId))
                .thenAnswer(inv -> folderStore.stream()
                        .filter(f -> companyId.equals(f.getCompanyId()) && Boolean.TRUE.equals(f.getIsPublished()) && !Boolean.TRUE.equals(f.getIsDeleted()))
                        .sorted(Comparator.comparing(UserManualFolder::getSortOrder))
                        .toList());
        when(fileRepository.findByCompanyIdAndStatusAndIsDeletedFalseOrderBySortOrderAscTitleAsc(companyId, "PUBLISHED"))
                .thenAnswer(inv -> fileStore.stream()
                        .filter(f -> companyId.equals(f.getCompanyId()) && "PUBLISHED".equals(f.getStatus()) && !Boolean.TRUE.equals(f.getIsDeleted()))
                        .toList());

        UserManualTreeResponse guideTree = service.getCompanyGuideTree(companyId);
        assertTrue(Boolean.TRUE.equals(guideTree.getReadOnly()));
        assertEquals(10, guideTree.getFolders().size());
        assertEquals(1, guideTree.getFolders().get(0).getChildren().size());
        assertEquals("Quotations", guideTree.getFolders().get(0).getChildren().get(0).getName());
    }
}
