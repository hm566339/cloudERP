package com.mark2.hrms.ess.service;

import com.mark2.hrms.common.tenant.CompanyContextHolder;
import com.mark2.hrms.common.web.PaginationMeta;
import com.mark2.hrms.common.web.ResourceNotFoundException;
import com.mark2.hrms.ess.dto.request.HrAnnouncementRequest;
import com.mark2.hrms.ess.dto.response.HrAnnouncementResponse;
import com.mark2.hrms.ess.entity.HrAnnouncement;
import com.mark2.hrms.ess.mapper.HrAnnouncementMapper;
import com.mark2.hrms.ess.repository.HrAnnouncementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class HrAnnouncementService {

    private final HrAnnouncementRepository repository;
    private final HrAnnouncementMapper mapper;

    @Transactional(readOnly = true)
    public Page<HrAnnouncementResponse> list(int page, int size) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Listing HR announcements: companyId={}, page={}, size={}", companyId, page, size);
        return repository.findAllByCompanyIdAndIsDeletedFalse(companyId, PaginationMeta.toPageable(page, size))
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public HrAnnouncementResponse getById(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching HR announcement: companyId={}, id={}", companyId, id);
        HrAnnouncement entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("HR announcement not found: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public HrAnnouncementResponse create(HrAnnouncementRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        HrAnnouncement entity = mapper.toEntity(request);
        entity.setCompanyId(companyId);
        HrAnnouncement saved = repository.save(entity);
        log.info("Created HR announcement: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public HrAnnouncementResponse update(UUID id, HrAnnouncementRequest request) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching HR announcement: companyId={}, id={}", companyId, id);
        HrAnnouncement entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("HR announcement not found: " + id));
        mapper.updateEntity(request, entity);
        HrAnnouncement saved = repository.save(entity);
        log.info("Updated HR announcement: companyId={}, id={}", companyId, saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        UUID companyId = CompanyContextHolder.requireCompanyId();
        log.debug("Fetching HR announcement: companyId={}, id={}", companyId, id);
        HrAnnouncement entity = repository.findByIdAndCompanyIdAndIsDeletedFalse(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("HR announcement not found: " + id));
        entity.setIsDeleted(true);
        repository.save(entity);
        log.info("Soft-deleted HR announcement: companyId={}, id={}", companyId, id);
    }
}
