package com.erp.crm.modules.account.service.serviceImpl;

import com.erp.crm.common.security.CurrentUserContext;
import com.erp.crm.modules.account.entity.CrmAccount;
import com.erp.crm.modules.account.mapper.AccountMapper;
import com.erp.crm.modules.account.repository.CrmAccountRepository;
import com.erp.crm.modules.account.repository.CrmAddressRepository;
import com.erp.crm.modules.account.repository.CrmContactRepository;
import com.erp.crm.modules.pipeline.repository.CrmOpportunityRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CrmAccountServiceImplTest {

    @Mock
    private CrmAccountRepository accountRepository;
    @Mock
    private CrmAddressRepository addressRepository;
    @Mock
    private AccountMapper accountMapper;
    @Mock
    private CrmContactRepository contactRepository;
    @Mock
    private CrmOpportunityRepository opportunityRepository;

    @InjectMocks
    private CrmAccountServiceImpl accountService;

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void deleteAccount_softDeletesStandardAccountWithoutDependencies() {
        UUID companyId = UUID.randomUUID();
        CurrentUserContext.setCompanyId(companyId);
        UUID accountId = UUID.randomUUID();
        CrmAccount acc = CrmAccount.builder()
                .accountCode("ACC-2026-00011")
                .accountName("Acme Industries Pvt Ltd")
                .build();
        acc.setId(accountId);
        acc.setCompanyId(companyId);
        acc.setIsDeleted(false);

        when(accountRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, accountId)).thenReturn(Optional.of(acc));

        accountService.deleteAccount(accountId, companyId);

        assertTrue(Boolean.TRUE.equals(acc.getIsDeleted()));
        verify(accountRepository).save(acc);
    }

    @Test
    void deleteAccount_blocksSystemDefaultAccount() {
        UUID companyId = UUID.randomUUID();
        CurrentUserContext.setCompanyId(companyId);
        UUID accountId = UUID.randomUUID();
        CrmAccount defaultAcc = CrmAccount.builder()
                .accountCode("ACC-2026-00001")
                .accountName("General B2B Clients & Direct Accounts")
                .build();
        defaultAcc.setId(accountId);
        defaultAcc.setCompanyId(companyId);

        when(accountRepository.findByCompanyIdAndIdAndIsDeletedFalse(companyId, accountId)).thenReturn(Optional.of(defaultAcc));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> accountService.deleteAccount(accountId, companyId));
        assertTrue(ex.getMessage().contains("cannot be deleted"));
        verify(accountRepository, never()).save(any());
    }
}
