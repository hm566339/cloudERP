package com.erp.auth_service.service.impl;

import com.erp.auth_service.dto.user_manual.*;
import com.erp.auth_service.exception.ResourceNotFoundException;
import com.erp.auth_service.model.Company;
import com.erp.auth_service.model.UserManualFile;
import com.erp.auth_service.model.UserManualFolder;
import com.erp.auth_service.repository.CompanyRepository;
import com.erp.auth_service.repository.UserManualFileRepository;
import com.erp.auth_service.repository.UserManualFolderRepository;
import com.erp.auth_service.service.UserManualService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserManualServiceImpl implements UserManualService {

    private final UserManualFolderRepository folderRepository;
    private final UserManualFileRepository fileRepository;
    private final CompanyRepository companyRepository;

    private final AtomicBoolean builtInSeeded = new AtomicBoolean(false);

    private record SeedModuleSpec(String moduleKey, String name, String slug, String docFile, String description, int sortOrder) {}

    private static final List<SeedModuleSpec> DEFAULT_MODULE_SPECS = List.of(
            new SeedModuleSpec("SALES", "Sales", "sales", "01-sales.md", "Quotations, Proforma Invoices, Sales Orders, Delivery Challans, Sales Invoices & Receipts", 1),
            new SeedModuleSpec("PURCHASE", "Purchase", "purchase", "02-purchase.md", "Purchase Requisitions, RFQs, Supplier Quotations, Purchase Orders, GRN, AP Bills & Payments", 2),
            new SeedModuleSpec("EXPENSES", "Expenses", "expenses", "03-expenses.md", "Expense Requests, Expense Claims, Reimbursements & Expense Categories", 3),
            new SeedModuleSpec("ACCOUNT", "Account", "account", "04-account.md", "Chart of Accounts, Fiscal Years, GL Journals, Credit/Debit Notes, Bank Reconciliation & Budgets", 4),
            new SeedModuleSpec("REPORT", "Report", "report", "05-report.md", "General Ledger, Trial Balance, Profit & Loss, Balance Sheet, Cash Flow & Aging Reports", 5),
            new SeedModuleSpec("GST", "GST", "gst", "06-gst.md", "GST Master, Slabs, HSN/SAC, GSTR-1, GSTR-3B, ITC, GSTR-2B Reconciliation & Exports", 6),
            new SeedModuleSpec("INVENTORY", "Inventory", "inventory", "07-inventory.md", "Products, Warehouses, Stock Transfers, Reservations, Adjustments & Valuation", 7),
            new SeedModuleSpec("CRM", "CRM", "crm", "08-crm.md", "Leads, Accounts, Contacts, Opportunities, Routing Pools, Integrations & CRM Settings", 8),
            new SeedModuleSpec("GENERAL", "General", "general", "09-general.md", "Organization & General Settings, Users, Roles, Theme Studio, Audit Logs & Automation Studio", 9),
            new SeedModuleSpec("MANUFACTURING", "Manufacturing", "manufacturing", "10-manufacturing.md", "Bill of Materials (BOM), Production Orders, Material Consumption, WIP & Batch Quality", 10)
    );

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        try {
            seedBuiltInManualIfMissing();
        } catch (Exception ex) {
            log.warn("Deferred user manual seeding: {}", ex.getMessage());
        }
    }

    @Override
    @Transactional
    public void seedBuiltInManualIfMissing() {
        if (builtInSeeded.get()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        for (SeedModuleSpec spec : DEFAULT_MODULE_SPECS) {
            UserManualFolder folder = folderRepository
                    .findFirstByCompanyIdIsNullAndSlugIgnoreCaseAndParentIdAndIsDeletedFalse(spec.slug(), null)
                    .orElseGet(() -> {
                        UserManualFolder created = UserManualFolder.builder()
                                .parentId(null)
                                .companyId(null)
                                .sourceFolderId(null)
                                .moduleKey(spec.moduleKey())
                                .name(spec.name())
                                .slug(spec.slug())
                                .description(spec.description())
                                .sortOrder(spec.sortOrder())
                                .isSystemDefault(true)
                                .isPublished(true)
                                .createdByUsername("system-seed")
                                .updatedByUsername("system-seed")
                                .createdAt(now)
                                .updatedAt(now)
                                .isDeleted(false)
                                .build();
                        return folderRepository.save(created);
                    });

            if (!fileRepository.existsByFolderIdAndIsDeletedFalse(folder.getId())) {
                String markdown = loadDocMarkdownOrFallback(spec);
                UserManualFile file = UserManualFile.builder()
                        .folderId(folder.getId())
                        .companyId(null)
                        .sourceFileId(null)
                        .title(spec.name() + " — System Default Guide")
                        .slug(spec.slug() + "-system-default-guide")
                        .summary(spec.description())
                        .contentMarkdown(markdown)
                        .modulePath(spec.name())
                        .sortOrder(1)
                        .status("PUBLISHED")
                        .version(1)
                        .createdByUsername("system-seed")
                        .updatedByUsername("system-seed")
                        .createdAt(now)
                        .updatedAt(now)
                        .isDeleted(false)
                        .build();
                fileRepository.save(file);
            }
        }
        builtInSeeded.set(true);
    }

    private void ensureSeeded() {
        if (!builtInSeeded.get()) {
            seedBuiltInManualIfMissing();
        }
    }

    private String loadDocMarkdownOrFallback(SeedModuleSpec spec) {
        List<Path> candidates = List.of(
                Paths.get("docs", "user-manual", spec.docFile()),
                Paths.get("..", "docs", "user-manual", spec.docFile())
        );
        for (Path p : candidates) {
            try {
                if (Files.exists(p) && Files.isRegularFile(p)) {
                    String content = Files.readString(p, StandardCharsets.UTF_8);
                    if (StringUtils.hasText(content)) {
                        return content;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return "# " + spec.name() + " Module — System Default User Manual\n\n"
                + "## Overview\n" + spec.description() + "\n\n"
                + "## System Default Behavior\n"
                + "Default folders, workflows, and permissions for **" + spec.name()
                + "** are provisioned automatically for new organizations and synced via **Sync to All Companies**.\n";
    }

    @Override
    @Transactional
    public UserManualTreeResponse getPlatformTree() {
        ensureSeeded();
        List<UserManualFolder> folders = folderRepository.findByCompanyIdIsNullAndIsDeletedFalseOrderBySortOrderAscNameAsc();
        List<UserManualFile> files = fileRepository.findByCompanyIdIsNullAndIsDeletedFalseOrderBySortOrderAscTitleAsc();
        return buildTreeResponse(folders, files, false);
    }

    @Override
    @Transactional
    public UserManualFolderDto createFolder(UserManualFolderDto request, String actorUsername) {
        ensureSeeded();
        if (request == null || !StringUtils.hasText(request.getName())) {
            throw new IllegalArgumentException("Folder name is required");
        }
        UUID parentId = request.getParentId();
        String moduleKey = request.getModuleKey();
        if (parentId != null) {
            UserManualFolder parent = folderRepository.findById(parentId)
                    .filter(f -> !Boolean.TRUE.equals(f.getIsDeleted()) && f.getCompanyId() == null)
                    .orElseThrow(() -> new ResourceNotFoundException("Parent folder not found"));
            if (!StringUtils.hasText(moduleKey)) {
                moduleKey = parent.getModuleKey();
            }
        }

        LocalDateTime now = LocalDateTime.now();
        String trimmedName = request.getName().trim();
        UserManualFolder folder = UserManualFolder.builder()
                .parentId(parentId)
                .companyId(null)
                .sourceFolderId(null)
                .moduleKey(StringUtils.hasText(moduleKey) ? moduleKey.trim().toUpperCase() : slugify(trimmedName).toUpperCase())
                .name(trimmedName)
                .slug(StringUtils.hasText(request.getSlug()) ? slugify(request.getSlug()) : slugify(trimmedName))
                .description(request.getDescription())
                .sortOrder(request.getSortOrder() != null ? request.getSortOrder() : 100)
                .isSystemDefault(request.getIsSystemDefault() != null ? request.getIsSystemDefault() : true)
                .isPublished(request.getIsPublished() != null ? request.getIsPublished() : true)
                .createdByUsername(actorUsername)
                .updatedByUsername(actorUsername)
                .createdAt(now)
                .updatedAt(now)
                .isDeleted(false)
                .build();

        return toFolderDto(folderRepository.save(folder));
    }

    @Override
    @Transactional
    public UserManualFolderDto updateFolder(UUID folderId, UserManualFolderDto request, String actorUsername) {
        UserManualFolder folder = folderRepository.findById(folderId)
                .filter(f -> !Boolean.TRUE.equals(f.getIsDeleted()) && f.getCompanyId() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Manual folder not found"));

        if (request != null) {
            if (StringUtils.hasText(request.getName())) {
                folder.setName(request.getName().trim());
                if (!StringUtils.hasText(request.getSlug())) {
                    folder.setSlug(slugify(request.getName()));
                }
            }
            if (StringUtils.hasText(request.getSlug())) {
                folder.setSlug(slugify(request.getSlug()));
            }
            if (request.getDescription() != null) {
                folder.setDescription(request.getDescription());
            }
            if (request.getSortOrder() != null) {
                folder.setSortOrder(request.getSortOrder());
            }
            if (request.getIsPublished() != null) {
                folder.setIsPublished(request.getIsPublished());
            }
            if (request.getModuleKey() != null) {
                folder.setModuleKey(request.getModuleKey().trim().toUpperCase());
            }
        }
        folder.setUpdatedByUsername(actorUsername);
        folder.setUpdatedAt(LocalDateTime.now());
        return toFolderDto(folderRepository.save(folder));
    }

    @Override
    @Transactional
    public void deleteFolder(UUID folderId, boolean force) {
        UserManualFolder folder = folderRepository.findById(folderId)
                .filter(f -> !Boolean.TRUE.equals(f.getIsDeleted()) && f.getCompanyId() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Manual folder not found"));

        boolean hasChildren = folderRepository.existsByParentIdAndIsDeletedFalse(folderId);
        boolean hasFiles = fileRepository.existsByFolderIdAndIsDeletedFalse(folderId);
        if (!force && (hasChildren || hasFiles)) {
            throw new IllegalStateException("Folder contains sub-folders or manual files. Delete or move them first, or confirm force delete.");
        }

        softDeleteFolderRecursive(folder);
    }

    private void softDeleteFolderRecursive(UserManualFolder folder) {
        LocalDateTime now = LocalDateTime.now();
        List<UserManualFolder> allPlatformFolders = folderRepository.findByCompanyIdIsNullAndIsDeletedFalseOrderBySortOrderAscNameAsc();
        for (UserManualFolder child : allPlatformFolders) {
            if (folder.getId().equals(child.getParentId())) {
                softDeleteFolderRecursive(child);
            }
        }
        List<UserManualFile> allFiles = fileRepository.findByCompanyIdIsNullAndIsDeletedFalseOrderBySortOrderAscTitleAsc();
        for (UserManualFile file : allFiles) {
            if (folder.getId().equals(file.getFolderId())) {
                file.setIsDeleted(true);
                file.setUpdatedAt(now);
                fileRepository.save(file);
            }
        }
        folder.setIsDeleted(true);
        folder.setUpdatedAt(now);
        folderRepository.save(folder);
    }

    @Override
    @Transactional
    public UserManualFileDto createFile(UserManualFileDto request, String actorUsername) {
        ensureSeeded();
        if (request == null || request.getFolderId() == null) {
            throw new IllegalArgumentException("Target folderId is required");
        }
        if (!StringUtils.hasText(request.getTitle())) {
            throw new IllegalArgumentException("Manual file title is required");
        }
        UserManualFolder folder = folderRepository.findById(request.getFolderId())
                .filter(f -> !Boolean.TRUE.equals(f.getIsDeleted()) && f.getCompanyId() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Target manual folder not found"));

        LocalDateTime now = LocalDateTime.now();
        String title = request.getTitle().trim();
        String status = normalizeFileStatus(request.getStatus());
        UserManualFile file = UserManualFile.builder()
                .folderId(folder.getId())
                .companyId(null)
                .sourceFileId(null)
                .title(title)
                .slug(StringUtils.hasText(request.getSlug()) ? slugify(request.getSlug()) : slugify(title))
                .summary(request.getSummary())
                .contentMarkdown(request.getContentMarkdown() != null ? request.getContentMarkdown() : "")
                .modulePath(StringUtils.hasText(request.getModulePath()) ? request.getModulePath().trim() : folder.getName())
                .sortOrder(request.getSortOrder() != null ? request.getSortOrder() : 10)
                .status(status)
                .version(1)
                .createdByUsername(actorUsername)
                .updatedByUsername(actorUsername)
                .createdAt(now)
                .updatedAt(now)
                .isDeleted(false)
                .build();

        return toFileDto(fileRepository.save(file));
    }

    @Override
    @Transactional
    public UserManualFileDto updateFile(UUID fileId, UserManualFileDto request, String actorUsername) {
        UserManualFile file = fileRepository.findById(fileId)
                .filter(f -> !Boolean.TRUE.equals(f.getIsDeleted()) && f.getCompanyId() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Manual file not found"));

        if (request != null) {
            if (request.getFolderId() != null && !request.getFolderId().equals(file.getFolderId())) {
                folderRepository.findById(request.getFolderId())
                        .filter(f -> !Boolean.TRUE.equals(f.getIsDeleted()) && f.getCompanyId() == null)
                        .orElseThrow(() -> new ResourceNotFoundException("Target manual folder not found"));
                file.setFolderId(request.getFolderId());
            }
            if (StringUtils.hasText(request.getTitle())) {
                file.setTitle(request.getTitle().trim());
                if (!StringUtils.hasText(request.getSlug())) {
                    file.setSlug(slugify(request.getTitle()));
                }
            }
            if (StringUtils.hasText(request.getSlug())) {
                file.setSlug(slugify(request.getSlug()));
            }
            if (request.getSummary() != null) {
                file.setSummary(request.getSummary());
            }
            if (request.getContentMarkdown() != null) {
                file.setContentMarkdown(request.getContentMarkdown());
            }
            if (request.getModulePath() != null) {
                file.setModulePath(request.getModulePath().trim());
            }
            if (request.getSortOrder() != null) {
                file.setSortOrder(request.getSortOrder());
            }
            if (StringUtils.hasText(request.getStatus())) {
                file.setStatus(normalizeFileStatus(request.getStatus()));
            }
        }
        file.setVersion((file.getVersion() != null ? file.getVersion() : 1) + 1);
        file.setUpdatedByUsername(actorUsername);
        file.setUpdatedAt(LocalDateTime.now());
        return toFileDto(fileRepository.save(file));
    }

    @Override
    @Transactional
    public void deleteFile(UUID fileId) {
        UserManualFile file = fileRepository.findById(fileId)
                .filter(f -> !Boolean.TRUE.equals(f.getIsDeleted()) && f.getCompanyId() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Manual file not found"));
        file.setIsDeleted(true);
        file.setUpdatedAt(LocalDateTime.now());
        fileRepository.save(file);
    }

    @Override
    @Transactional
    public UserManualSyncResultDto syncToAllCompanies(boolean overwriteExisting) {
        ensureSeeded();
        List<UserManualFolder> platformFolders = folderRepository.findByCompanyIdIsNullAndIsPublishedTrueAndIsDeletedFalseOrderBySortOrderAscNameAsc();
        List<UserManualFile> platformFiles = fileRepository.findByCompanyIdIsNullAndStatusAndIsDeletedFalseOrderBySortOrderAscTitleAsc("PUBLISHED");
        List<Company> companies = companyRepository.findAll();

        int foldersProvisioned = 0;
        int filesProvisioned = 0;
        int skippedExisting = 0;

        for (Company company : companies) {
            int[] counts = syncForSingleCompany(company.getId(), platformFolders, platformFiles, overwriteExisting);
            foldersProvisioned += counts[0];
            filesProvisioned += counts[1];
            skippedExisting += counts[2];
        }

        return UserManualSyncResultDto.builder()
                .companiesTargeted(companies.size())
                .foldersEvaluated(platformFolders.size())
                .filesEvaluated(platformFiles.size())
                .foldersProvisioned(foldersProvisioned)
                .filesProvisioned(filesProvisioned)
                .skippedExisting(skippedExisting)
                .syncedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional
    public int provisionManualForCompany(UUID companyId) {
        if (companyId == null) {
            return 0;
        }
        ensureSeeded();
        List<UserManualFolder> platformFolders = folderRepository.findByCompanyIdIsNullAndIsPublishedTrueAndIsDeletedFalseOrderBySortOrderAscNameAsc();
        List<UserManualFile> platformFiles = fileRepository.findByCompanyIdIsNullAndStatusAndIsDeletedFalseOrderBySortOrderAscTitleAsc("PUBLISHED");
        int[] counts = syncForSingleCompany(companyId, platformFolders, platformFiles, false);
        return counts[0] + counts[1];
    }

    @Override
    @Transactional
    public UserManualTreeResponse getCompanyGuideTree(UUID companyId) {
        if (companyId == null) {
            throw new IllegalArgumentException("Company ID is required");
        }
        ensureSeeded();
        List<UserManualFolder> existingFolders = folderRepository
                .findByCompanyIdAndIsPublishedTrueAndIsDeletedFalseOrderBySortOrderAscNameAsc(companyId);
        if (existingFolders.isEmpty()) {
            provisionManualForCompany(companyId);
            existingFolders = folderRepository
                    .findByCompanyIdAndIsPublishedTrueAndIsDeletedFalseOrderBySortOrderAscNameAsc(companyId);
        }
        List<UserManualFile> files = fileRepository
                .findByCompanyIdAndStatusAndIsDeletedFalseOrderBySortOrderAscTitleAsc(companyId, "PUBLISHED");
        return buildTreeResponse(existingFolders, files, true);
    }

    private int[] syncForSingleCompany(
            UUID companyId,
            List<UserManualFolder> platformFolders,
            List<UserManualFile> platformFiles,
            boolean overwriteExisting) {
        int foldersProvisioned = 0;
        int filesProvisioned = 0;
        int skipped = 0;

        LocalDateTime now = LocalDateTime.now();
        Map<UUID, UserManualFolder> sourceToCompanyFolder = new HashMap<>();

        // Sort topologically: roots (parentId == null) first, then children
        List<UserManualFolder> remaining = new ArrayList<>(platformFolders);
        boolean progress = true;
        while (!remaining.isEmpty() && progress) {
            progress = false;
            Iterator<UserManualFolder> it = remaining.iterator();
            while (it.hasNext()) {
                UserManualFolder src = it.next();
                if (src.getParentId() != null && !sourceToCompanyFolder.containsKey(src.getParentId())) {
                    continue;
                }
                UUID mappedParentId = src.getParentId() != null ? sourceToCompanyFolder.get(src.getParentId()).getId() : null;
                Optional<UserManualFolder> existingOpt = folderRepository
                        .findFirstByCompanyIdAndSourceFolderIdAndIsDeletedFalse(companyId, src.getId());

                UserManualFolder target;
                if (existingOpt.isPresent()) {
                    target = existingOpt.get();
                    if (overwriteExisting) {
                        target.setParentId(mappedParentId);
                        target.setModuleKey(src.getModuleKey());
                        target.setName(src.getName());
                        target.setSlug(src.getSlug());
                        target.setDescription(src.getDescription());
                        target.setSortOrder(src.getSortOrder());
                        target.setIsPublished(src.getIsPublished());
                        target.setUpdatedByUsername("system-manual-sync");
                        target.setUpdatedAt(now);
                        target = folderRepository.save(target);
                        foldersProvisioned++;
                    } else {
                        skipped++;
                    }
                } else {
                    target = UserManualFolder.builder()
                            .parentId(mappedParentId)
                            .companyId(companyId)
                            .sourceFolderId(src.getId())
                            .moduleKey(src.getModuleKey())
                            .name(src.getName())
                            .slug(src.getSlug())
                            .description(src.getDescription())
                            .sortOrder(src.getSortOrder())
                            .isSystemDefault(true)
                            .isPublished(src.getIsPublished())
                            .createdByUsername("system-manual-sync")
                            .updatedByUsername("system-manual-sync")
                            .createdAt(now)
                            .updatedAt(now)
                            .isDeleted(false)
                            .build();
                    target = folderRepository.save(target);
                    foldersProvisioned++;
                }
                sourceToCompanyFolder.put(src.getId(), target);
                it.remove();
                progress = true;
            }
        }

        for (UserManualFile srcFile : platformFiles) {
            UserManualFolder targetFolder = sourceToCompanyFolder.get(srcFile.getFolderId());
            if (targetFolder == null) {
                continue;
            }
            Optional<UserManualFile> existingOpt = fileRepository
                    .findFirstByCompanyIdAndSourceFileIdAndIsDeletedFalse(companyId, srcFile.getId());
            if (existingOpt.isPresent()) {
                UserManualFile existing = existingOpt.get();
                int srcVer = srcFile.getVersion() != null ? srcFile.getVersion() : 1;
                int curVer = existing.getVersion() != null ? existing.getVersion() : 1;
                if (overwriteExisting || srcVer > curVer) {
                    existing.setFolderId(targetFolder.getId());
                    existing.setTitle(srcFile.getTitle());
                    existing.setSlug(srcFile.getSlug());
                    existing.setSummary(srcFile.getSummary());
                    existing.setContentMarkdown(srcFile.getContentMarkdown());
                    existing.setModulePath(srcFile.getModulePath());
                    existing.setSortOrder(srcFile.getSortOrder());
                    existing.setStatus(srcFile.getStatus());
                    existing.setVersion(Math.max(srcVer, curVer));
                    existing.setUpdatedByUsername("system-manual-sync");
                    existing.setUpdatedAt(now);
                    fileRepository.save(existing);
                    filesProvisioned++;
                } else {
                    skipped++;
                }
            } else {
                UserManualFile created = UserManualFile.builder()
                        .folderId(targetFolder.getId())
                        .companyId(companyId)
                        .sourceFileId(srcFile.getId())
                        .title(srcFile.getTitle())
                        .slug(srcFile.getSlug())
                        .summary(srcFile.getSummary())
                        .contentMarkdown(srcFile.getContentMarkdown())
                        .modulePath(srcFile.getModulePath())
                        .sortOrder(srcFile.getSortOrder())
                        .status(srcFile.getStatus())
                        .version(srcFile.getVersion() != null ? srcFile.getVersion() : 1)
                        .createdByUsername("system-manual-sync")
                        .updatedByUsername("system-manual-sync")
                        .createdAt(now)
                        .updatedAt(now)
                        .isDeleted(false)
                        .build();
                fileRepository.save(created);
                filesProvisioned++;
            }
        }

        return new int[]{foldersProvisioned, filesProvisioned, skipped};
    }

    private UserManualTreeResponse buildTreeResponse(
            List<UserManualFolder> folders,
            List<UserManualFile> files,
            boolean readOnly) {
        Map<UUID, UserManualFolderDto> dtoMap = new LinkedHashMap<>();
        for (UserManualFolder folder : folders) {
            dtoMap.put(folder.getId(), toFolderDto(folder));
        }

        for (UserManualFile file : files) {
            UserManualFolderDto parent = dtoMap.get(file.getFolderId());
            if (parent != null) {
                parent.getFiles().add(toFileDto(file));
            }
        }

        List<UserManualFolderDto> roots = new ArrayList<>();
        for (UserManualFolderDto dto : dtoMap.values()) {
            if (dto.getParentId() != null && dtoMap.containsKey(dto.getParentId())) {
                dtoMap.get(dto.getParentId()).getChildren().add(dto);
            } else {
                roots.add(dto);
            }
        }

        return UserManualTreeResponse.builder()
                .folders(roots)
                .totalFolders(folders.size())
                .totalFiles(files.size())
                .readOnly(readOnly)
                .build();
    }

    private UserManualFolderDto toFolderDto(UserManualFolder f) {
        return UserManualFolderDto.builder()
                .id(f.getId())
                .parentId(f.getParentId())
                .companyId(f.getCompanyId())
                .sourceFolderId(f.getSourceFolderId())
                .moduleKey(f.getModuleKey())
                .name(f.getName())
                .slug(f.getSlug())
                .description(f.getDescription())
                .sortOrder(f.getSortOrder())
                .isSystemDefault(f.getIsSystemDefault())
                .isPublished(f.getIsPublished())
                .createdAt(f.getCreatedAt())
                .updatedAt(f.getUpdatedAt())
                .children(new ArrayList<>())
                .files(new ArrayList<>())
                .build();
    }

    private UserManualFileDto toFileDto(UserManualFile file) {
        return UserManualFileDto.builder()
                .id(file.getId())
                .folderId(file.getFolderId())
                .companyId(file.getCompanyId())
                .sourceFileId(file.getSourceFileId())
                .title(file.getTitle())
                .slug(file.getSlug())
                .summary(file.getSummary())
                .contentMarkdown(file.getContentMarkdown())
                .modulePath(file.getModulePath())
                .sortOrder(file.getSortOrder())
                .status(file.getStatus())
                .version(file.getVersion())
                .updatedByUsername(file.getUpdatedByUsername())
                .createdAt(file.getCreatedAt())
                .updatedAt(file.getUpdatedAt())
                .build();
    }

    private String normalizeFileStatus(String status) {
        if (!StringUtils.hasText(status)) {
            return "PUBLISHED";
        }
        String upper = status.trim().toUpperCase();
        return "DRAFT".equals(upper) ? "DRAFT" : "PUBLISHED";
    }

    private String slugify(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "item";
        }
        return raw.trim().toLowerCase()
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }
}
