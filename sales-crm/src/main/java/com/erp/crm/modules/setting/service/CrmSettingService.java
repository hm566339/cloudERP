package com.erp.crm.modules.setting.service;

import com.erp.crm.modules.setting.dto.SystemCrmDefaultConfigDto;
import com.erp.crm.modules.setting.dto.SystemCrmSyncSummaryDto;
import com.erp.crm.modules.setting.entity.*;

import java.util.List;
import java.util.UUID;

public interface CrmSettingService {

    void ensureTenantDefaultsInitialized(UUID companyId);

    SystemCrmDefaultConfigDto getSystemDefaults();

    SystemCrmDefaultConfigDto updateSystemDefaults(SystemCrmDefaultConfigDto dto);

    SystemCrmSyncSummaryDto syncGlobalDefaultsToAllCompanies();

    CrmCompanySetting getCompanySetting(UUID requestCompanyId);

    CrmCompanySetting updateCompanySetting(CrmCompanySetting setting, UUID requestCompanyId);

    List<CrmLeadStatus> getLeadStatuses(UUID requestCompanyId);

    CrmLeadStatus createLeadStatus(CrmLeadStatus status, UUID requestCompanyId);

    CrmLeadStatus updateLeadStatus(UUID id, CrmLeadStatus status, UUID requestCompanyId);

    void deleteLeadStatus(UUID id, UUID requestCompanyId);

    List<CrmLeadSource> getLeadSources(UUID requestCompanyId);

    List<CrmLeadSource> getLeadSources(UUID requestCompanyId, boolean includeInactive);

    CrmLeadSource createLeadSource(CrmLeadSource source, UUID requestCompanyId);

    CrmLeadSource updateLeadSource(UUID id, CrmLeadSource source, UUID requestCompanyId);

    void deleteLeadSource(UUID id, UUID requestCompanyId);

    List<CrmLostReason> getLostReasons(UUID requestCompanyId);

    List<CrmTag> getTags(UUID requestCompanyId);

    CrmTag createTag(String tagName, String colorCode, UUID requestCompanyId);

    void deleteTag(UUID id, UUID requestCompanyId);
}

