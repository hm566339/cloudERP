package com.erp.auth_service.service.impl;

import com.erp.auth_service.dto.request.CreateUserByAdmin;
import com.erp.auth_service.dto.request.UpdateUserRequest;
import com.erp.auth_service.dto.response.PaginationResponse;
import com.erp.auth_service.dto.response.SsoMeResponse;
import com.erp.auth_service.dto.response.UserListResponse;
import com.erp.auth_service.dto.response.UserResponse;
import com.erp.auth_service.exception.BadRequestException;
import com.erp.auth_service.exception.DuplicateResourceException;
import com.erp.auth_service.exception.ForbiddenException;
import com.erp.auth_service.exception.ResourceNotFoundException;
import com.erp.auth_service.exception.TokenExpiredException;
import com.erp.auth_service.mail.CommunicationServiceClient;
import com.erp.auth_service.mail.EmailService;
import com.erp.auth_service.mapper.UserMapper;
import com.erp.auth_service.model.*;
import com.erp.auth_service.model.Module;
import com.erp.auth_service.repository.*;
import com.erp.auth_service.security.JwtDecoder;
import com.erp.auth_service.security.JwtService;
import com.erp.auth_service.security.PlatformSecurityUtil;
import com.erp.auth_service.security.RequestContext;
import com.erp.auth_service.service.UserService;
import com.erp.auth_service.utility.AccessMode;
import com.erp.auth_service.utility.AccountStatus;
import com.erp.auth_service.utility.MemberType;
import com.erp.auth_service.utility.CompanySubscriptionStatus;
import com.erp.auth_service.utility.MembershipStatus;
import com.erp.auth_service.utility.Status;
import com.erp.auth_service.utility.SubscriptionStatus;
import com.erp.auth_service.utility.TokenType;
import com.erp.auth_service.utility.UserSpecification;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.security.SecureRandom;

@Service
@Transactional
@Slf4j
public class UserServiceImpl implements UserService {

    private static final int VERIFY_TOKEN_MINUTES = 15;
    private static final int PASSWORD_RESET_MINUTES = 30;
    private static final String UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijklmnopqrstuvwxyz";
    private static final String DIGITS = "0123456789";
    private static final String SPECIAL = "@#$%&*!?";
    private static final String ALL = UPPER + LOWER + DIGITS + SPECIAL;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final UserTokenRepository userTokenRepository;
    private final EmailService emailService;
    private final JwtService jwtService;
    private final SessionRepository sessionRepository;
    private final CompanyRepository companyRepository;
    private final ModuleRepository moduleRepository;
    private final JwtDecoder jwtDecoder;

    private final OrganizationMemberRepository organizationMemberRepository;
    private final MemberCompanyAccessRepository memberCompanyAccessRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final OrganizationModuleRepository organizationModuleRepository;
    private final CompanyModuleRepository companyModuleRepository;
    private final UserPortalAccessRepository userPortalAccessRepository;
    private final com.erp.auth_service.repository.CompanySubscriptionRepository companySubscriptionRepository;
    private final com.erp.auth_service.repository.SubscriptionPlanRepository subscriptionPlanRepository;
    private final com.erp.auth_service.repository.SubscriptionPlanModuleRepository subscriptionPlanModuleRepository;
    private final com.erp.auth_service.repository.RoleRepository roleRepository;

    @org.springframework.context.annotation.Lazy
    private final com.erp.auth_service.service.PermissionService permissionService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private CommunicationServiceClient communicationServiceClient;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.erp.auth_service.repository.UserRoleRepository userRoleRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.erp.auth_service.repository.UserFeatureRepository userFeatureRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.erp.auth_service.repository.UserPermissionRepository userPermissionRepository;

    @Autowired
    public UserServiceImpl(
            UserRepository userRepository,
            UserMapper userMapper,
            PasswordEncoder passwordEncoder,
            UserTokenRepository userTokenRepository,
            EmailService emailService,
            JwtService jwtService,
            SessionRepository sessionRepository,
            CompanyRepository companyRepository,
            ModuleRepository moduleRepository,
            JwtDecoder jwtDecoder,
            OrganizationMemberRepository organizationMemberRepository,
            MemberCompanyAccessRepository memberCompanyAccessRepository,
            SubscriptionRepository subscriptionRepository,
            OrganizationModuleRepository organizationModuleRepository,
            CompanyModuleRepository companyModuleRepository,
            UserPortalAccessRepository userPortalAccessRepository,
            com.erp.auth_service.repository.CompanySubscriptionRepository companySubscriptionRepository,
            com.erp.auth_service.repository.SubscriptionPlanRepository subscriptionPlanRepository,
            com.erp.auth_service.repository.SubscriptionPlanModuleRepository subscriptionPlanModuleRepository,
            com.erp.auth_service.repository.RoleRepository roleRepository,
            @org.springframework.context.annotation.Lazy com.erp.auth_service.service.PermissionService permissionService) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.userTokenRepository = userTokenRepository;
        this.emailService = emailService;
        this.jwtService = jwtService;
        this.sessionRepository = sessionRepository;
        this.companyRepository = companyRepository;
        this.moduleRepository = moduleRepository;
        this.jwtDecoder = jwtDecoder;
        this.organizationMemberRepository = organizationMemberRepository;
        this.memberCompanyAccessRepository = memberCompanyAccessRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.organizationModuleRepository = organizationModuleRepository;
        this.companyModuleRepository = companyModuleRepository;
        this.userPortalAccessRepository = userPortalAccessRepository;
        this.companySubscriptionRepository = companySubscriptionRepository;
        this.subscriptionPlanRepository = subscriptionPlanRepository;
        this.subscriptionPlanModuleRepository = subscriptionPlanModuleRepository;
        this.roleRepository = roleRepository;
        this.permissionService = permissionService;
    }

    public UserServiceImpl(
            UserRepository userRepository,
            UserMapper userMapper,
            PasswordEncoder passwordEncoder,
            UserTokenRepository userTokenRepository,
            EmailService emailService,
            JwtService jwtService,
            SessionRepository sessionRepository,
            CompanyRepository companyRepository,
            ModuleRepository moduleRepository,
            JwtDecoder jwtDecoder,
            OrganizationMemberRepository organizationMemberRepository,
            MemberCompanyAccessRepository memberCompanyAccessRepository,
            SubscriptionRepository subscriptionRepository,
            OrganizationModuleRepository organizationModuleRepository,
            CompanyModuleRepository companyModuleRepository,
            UserPortalAccessRepository userPortalAccessRepository,
            com.erp.auth_service.service.PermissionService permissionService) {
        this(userRepository, userMapper, passwordEncoder, userTokenRepository, emailService,
                jwtService, sessionRepository, companyRepository, moduleRepository, jwtDecoder,
                organizationMemberRepository, memberCompanyAccessRepository, subscriptionRepository,
                organizationModuleRepository, companyModuleRepository, userPortalAccessRepository,
                null, null, null, null, permissionService);
    }

    @Value("${api.frontend}")
    private String emailBaseUrl;

    @Value("${sso.password-setup.expiration-hours:24}")
    private int setupExpirationHours = 24;

    public static final String ONBOARDING_NOTES = "Account created. The user must set their password using the password-setup link sent to their registered email address. After setting the password, the user must log in through their assigned company's login URL. Do not use another company's login URL. If the setup link expires, contact the company administrator to request a new link.";

    private String hashToken(String rawToken) {
        if (rawToken == null)
            return null;
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.trim().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            log.error("Unable to hash token: {}", e.getMessage(), e);
            throw new IllegalStateException("Token hashing failed", e);
        }
    }

    private void assertCompanyOwnership(Company company) {
        if (PlatformSecurityUtil.isElevatedAdmin()) {
            return;
        }
        RequestContext.Context context = RequestContext.get();
        if (context != null) {
            if (context.organizationId() != null) {
                if (company.getOrganization() == null
                        || !company.getOrganization().getId().equals(context.organizationId())) {
                    throw new ForbiddenException("Access denied: Company does not belong to authorized organization");
                }
            }
            if (context.companyId() != null && !context.companyId().equals(company.getId())) {
                boolean isOrgAdmin = false;
                if (context.organizationId() != null && context.userId() != null
                        && organizationMemberRepository != null) {
                    isOrgAdmin = Boolean.TRUE.equals(organizationMemberRepository
                            .findByOrganization_IdAndUser_Id(context.organizationId(), context.userId())
                            .map(m -> m.getMemberType() == MemberType.OWNER || m.getMemberType() == MemberType.ADMIN)
                            .orElse(false));
                }
                if (!isOrgAdmin && !PlatformSecurityUtil.isOwnerOrAdmin()) {
                    throw new ForbiddenException("Access denied: Company does not match authorized company context");
                }
            }
        }
    }

    private void assertUserAccess(User user) {
        if (user == null || PlatformSecurityUtil.isElevatedAdmin()) {
            return;
        }
        RequestContext.Context context = RequestContext.get();
        if (context == null) {
            if (user.getCompany() != null) {
                assertCompanyOwnership(user.getCompany());
            }
            return;
        }
        if (context.userId() != null && context.userId().equals(user.getId())) {
            return;
        }
        if (context.organizationId() != null) {
            boolean matchesHomeOrg = user.getCompany() != null
                    && user.getCompany().getOrganization() != null
                    && user.getCompany().getOrganization().getId().equals(context.organizationId());
            boolean matchesOrgMembership = organizationMemberRepository != null
                    && organizationMemberRepository
                            .findByOrganization_IdAndUser_IdAndMembershipStatus(
                                    context.organizationId(), user.getId(), MembershipStatus.ACTIVE)
                            .isPresent();
            if (!matchesHomeOrg && !matchesOrgMembership) {
                throw new ForbiddenException("Access denied: User does not belong to authorized organization");
            }
        }
        if (context.companyId() != null) {
            boolean matchesPrimary = user.getCompany() != null && context.companyId().equals(user.getCompany().getId());
            boolean matchesMemberAccess = false;
            UUID targetOrgId = context.organizationId() != null
                    ? context.organizationId()
                    : (user.getCompany() != null && user.getCompany().getOrganization() != null
                            ? user.getCompany().getOrganization().getId()
                            : null);
            if (!matchesPrimary && targetOrgId != null
                    && organizationMemberRepository != null && memberCompanyAccessRepository != null) {
                matchesMemberAccess = organizationMemberRepository
                        .findByOrganization_IdAndUser_IdAndMembershipStatus(
                                targetOrgId, user.getId(), MembershipStatus.ACTIVE)
                        .map(mem -> memberCompanyAccessRepository
                                .existsByOrganizationMember_IdAndCompany_IdAndActiveTrue(mem.getId(),
                                        context.companyId()))
                        .orElse(false);
            }
            if (!matchesPrimary && !matchesMemberAccess) {
                throw new ForbiddenException("Access denied: User does not belong to authorized company context");
            }
        }
    }

    @Override
    @Transactional
    public UserResponse create(
            CreateUserByAdmin request,
            UUID companyId, UUID moduleid) {

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
        assertCompanyOwnership(company);

        Module module = moduleRepository.findById(moduleid)
                .orElseThrow(() -> new BadRequestException("Module not found"));

        if (Boolean.FALSE.equals(company.getActive())) {
            throw new BadRequestException("Company is inactive");
        }

        String username = request.getUsername().trim();
        String email = request.getEmail().trim().toLowerCase(java.util.Locale.ROOT);

        // 1. Check if user already exists in this organization across other companies
        User savedUser = null;
        boolean isExistingOrgMember = false;

        if (company.getOrganization() != null && organizationMemberRepository != null) {
            Organization organization = company.getOrganization();
            Optional<OrganizationMember> existingMemberOpt = organizationMemberRepository
                    .findActiveByOrganizationAndEmail(organization.getId(), email, MembershipStatus.ACTIVE);
            if (existingMemberOpt.isEmpty()) {
                existingMemberOpt = organizationMemberRepository
                        .findActiveByOrganizationAndEmail(organization.getId(), username, MembershipStatus.ACTIVE);
            }
            if (existingMemberOpt.isEmpty()) {
                List<User> orgCandidates = userRepository.findAllByUsernameIgnoreCaseOrEmailIgnoreCase(username, email);
                for (User cand : orgCandidates) {
                    if (cand.getAccountStatus() != AccountStatus.ACTIVE) {
                        continue;
                    }
                    Optional<OrganizationMember> candMember = organizationMemberRepository
                            .findByOrganization_IdAndUser_Id(organization.getId(), cand.getId());
                    if (candMember.isPresent()) {
                        OrganizationMember m = candMember.get();
                        if (m.getMembershipStatus() != MembershipStatus.SUSPENDED
                                && m.getMembershipStatus() != MembershipStatus.REMOVED
                                && m.getDeletedAt() == null) {
                            if (m.getMembershipStatus() != MembershipStatus.ACTIVE) {
                                m.setMembershipStatus(MembershipStatus.ACTIVE);
                                m = organizationMemberRepository.save(m);
                            }
                            existingMemberOpt = Optional.of(m);
                            break;
                        }
                    } else if ((cand.getCompany() != null && cand.getCompany().getOrganization() != null
                            && cand.getCompany().getOrganization().getId().equals(organization.getId()))
                            || cand.getEmail() != null && cand.getEmail().equalsIgnoreCase(email)) {
                        OrganizationMember backfilled = organizationMemberRepository.save(
                                OrganizationMember.builder()
                                        .organization(organization)
                                        .user(cand)
                                        .membershipStatus(MembershipStatus.ACTIVE)
                                        .memberType(MemberType.MEMBER)
                                        .joinedAt(LocalDateTime.now())
                                        .build());
                        existingMemberOpt = Optional.of(backfilled);
                        break;
                    }
                }
            }

            if (existingMemberOpt.isPresent()) {
                OrganizationMember member = existingMemberOpt.get();
                User existingUser = member.getUser();

                boolean alreadyInCompany = memberCompanyAccessRepository != null
                        && memberCompanyAccessRepository
                                .existsByOrganizationMember_IdAndCompany_IdAndActiveTrue(member.getId(), companyId);
                if (alreadyInCompany) {
                    throw new BadRequestException("User is already a member of this company");
                }

                // Check plan limits for company
                Subscription subscription = subscriptionRepository
                        .findTopByOrganization_IdOrderByCreatedAtDesc(organization.getId())
                        .orElse(null);
                if (subscription != null && subscription.getPlan() != null) {
                    Integer maxUsersPerCompany = subscription.getPlan().getMaxUsersPerCompany();
                    if (maxUsersPerCompany != null && memberCompanyAccessRepository != null) {
                        long currentUsers = memberCompanyAccessRepository.countByCompany_IdAndActiveTrue(companyId);
                        if (currentUsers >= maxUsersPerCompany) {
                            throw new BadRequestException(
                                    "Maximum users limit per company (" + maxUsersPerCompany + ") reached for plan");
                        }
                    }
                }

                // Grant MemberCompanyAccess
                if (memberCompanyAccessRepository != null) {
                    Optional<MemberCompanyAccess> existingAccess = memberCompanyAccessRepository
                            .findByOrganizationMember_IdAndCompany_Id(member.getId(), company.getId());
                    if (existingAccess.isPresent()) {
                        MemberCompanyAccess mca = existingAccess.get();
                        mca.setActive(true);
                        memberCompanyAccessRepository.save(mca);
                    } else {
                        memberCompanyAccessRepository.save(
                                MemberCompanyAccess.builder()
                                        .organizationMember(member)
                                        .organization(organization)
                                        .company(company)
                                        .active(true)
                                        .build());
                    }
                }

                // Grant portal access for module if not already granted
                companyModuleRepository.findByCompany_IdAndModule_Id(company.getId(), module.getId())
                        .ifPresent(cm -> {
                            if (!userPortalAccessRepository.existsByUser_IdAndCompanyModule_Id(existingUser.getId(),
                                    cm.getId())) {
                                userPortalAccessRepository.save(
                                        UserPortalAccess.builder()
                                                .user(existingUser)
                                                .companyModule(cm)
                                                .status(true)
                                                .build());
                            }
                        });

                savedUser = existingUser;
                isExistingOrgMember = true;
                log.info("Assigned existing organization user {} ({}) to company {}", existingUser.getId(), email,
                        company.getId());

                if (existingUser.getAccountStatus() == AccountStatus.ACTIVE) {
                    UserResponse response = userMapper.toResponse(savedUser);
                    response.setCompanyId(company.getId());
                    response.setCompanyCode(company.getCompanyCode());
                    response.setRole(java.util.Collections.emptyList());
                    response.setEmailSent(true);
                    return response;
                }
            }
        }

        // 2. Check if an existing user matches in this company
        Optional<User> existingByUsername = userRepository.findByCompany_IdAndUsernameIgnoreCase(companyId, username);
        Optional<User> existingByEmail = userRepository.findByCompany_IdAndEmailIgnoreCase(companyId, email);

        if (!isExistingOrgMember) {
            // Graceful retry handling for pending/unverified user provisioning
            if (existingByEmail.isPresent() || existingByUsername.isPresent()) {
                User existing = existingByEmail.orElseGet(() -> existingByUsername.orElse(null));
                if (existing.getAccountStatus() == AccountStatus.INACTIVE
                        && existing.getEmailStatus() == Status.UNVERIFIED) {
                    log.info("Reprovisioning pending user | userId={} | companyId={} | email={}", existing.getId(),
                            companyId, email);
                    existing.setFullName(request.getFullName().trim());
                    existing.setEmpId(request.getEmpId().trim());
                    existing.setUsername(username);
                    existing.setEmail(email);
                    existing.setNotes(ONBOARDING_NOTES);
                    savedUser = userRepository.save(existing);
                } else {
                    if (existingByUsername.isPresent()) {
                        throw new BadRequestException("Username already exists");
                    }
                    throw new BadRequestException("Email already exists");
                }
            } else {
                // Check plan user limits only for new user creation
                if (company.getOrganization() != null) {
                    Subscription subscription = subscriptionRepository
                            .findTopByOrganization_IdOrderByCreatedAtDesc(company.getOrganization().getId())
                            .orElse(null);
                    if (subscription != null && subscription.getPlan() != null) {
                        Integer maxUsersPerCompany = subscription.getPlan().getMaxUsersPerCompany();
                        if (maxUsersPerCompany != null) {
                            long currentUsers = memberCompanyAccessRepository != null
                                    ? memberCompanyAccessRepository.countByCompany_IdAndActiveTrue(companyId)
                                    : userRepository.countByCompanyId(companyId);
                            if (currentUsers >= maxUsersPerCompany) {
                                throw new BadRequestException("Maximum users limit per company (" + maxUsersPerCompany
                                        + ") reached for plan");
                            }
                        }
                    }
                }

                // Secure unguessable random placeholder, account remains INACTIVE until user
                // sets password
                String randomSecureSecret = JwtService.generateRandomToken();
                User user = User.builder()
                        .empId(request.getEmpId().trim())
                        .username(username)
                        .fullName(request.getFullName().trim())
                        .email(email)
                        .password(passwordEncoder.encode(randomSecureSecret))
                        .company(company)
                        .accountStatus(AccountStatus.INACTIVE)
                        .emailStatus(Status.UNVERIFIED)
                        .failedLoginCount(0)
                        .notes(ONBOARDING_NOTES)
                        .build();

                savedUser = userRepository.save(user);
            }
        }

        final User finalUser = savedUser;

        // Grant initial portal access for module if not already granted
        companyModuleRepository.findByCompany_IdAndModule_Id(company.getId(), module.getId())
                .ifPresent(cm -> {
                    if (!userPortalAccessRepository.existsByUser_IdAndCompanyModule_Id(finalUser.getId(), cm.getId())) {
                        UserPortalAccess access = UserPortalAccess.builder()
                                .user(finalUser)
                                .companyModule(cm)
                                .status(true)
                                .build();
                        userPortalAccessRepository.save(access);
                    }
                });

        // Ensure OrganizationMember and MemberCompanyAccess exist when company belongs
        // to an organization
        if (company.getOrganization() != null && organizationMemberRepository != null
                && memberCompanyAccessRepository != null) {
            Organization organization = company.getOrganization();
            OrganizationMember member = organizationMemberRepository
                    .findByOrganization_IdAndUser_Id(organization.getId(), finalUser.getId())
                    .orElseGet(() -> {
                        OrganizationMember newMem = OrganizationMember.builder()
                                .organization(organization)
                                .user(finalUser)
                                .membershipStatus(MembershipStatus.ACTIVE)
                                .memberType(MemberType.MEMBER)
                                .joinedAt(LocalDateTime.now())
                                .build();
                        OrganizationMember saved = organizationMemberRepository.save(newMem);
                        return saved != null ? saved : newMem;
                    });

            if (member != null && member.getId() != null) {
                if (memberCompanyAccessRepository
                        .findByOrganizationMember_IdAndCompany_Id(member.getId(), company.getId()).isEmpty()) {
                    memberCompanyAccessRepository.save(
                            MemberCompanyAccess.builder()
                                    .organizationMember(member)
                                    .organization(organization)
                                    .company(company)
                                    .active(true)
                                    .build());
                }
            }
        }

        // Invalidate previous unused setup/verification tokens for this user
        List<UserToken> previousTokens = userTokenRepository.findByUser_IdAndTokenTypeInAndUsedFalse(
                savedUser.getId(),
                List.of(TokenType.PASSWORD_SETUP, TokenType.PASSWORD_RESET, TokenType.EMAIL_VERIFICATION));
        for (UserToken pt : previousTokens) {
            pt.setUsed(true);
        }
        if (!previousTokens.isEmpty()) {
            userTokenRepository.saveAll(previousTokens);
        }

        // Generate secure single-use time-limited token
        String rawToken = JwtService.generateRandomToken();
        String hashedToken = hashToken(rawToken);

        UserToken userToken = UserToken.builder()
                .token(hashedToken)
                .user(savedUser)
                .company(company)
                .module(module)
                .tokenType(TokenType.PASSWORD_SETUP)
                .expiresAt(LocalDateTime.now().plusHours(setupExpirationHours))
                .used(false)
                .build();
        userTokenRepository.save(userToken);

        // Build URLs using trusted configured public base URL and company slug/code
        String base = (emailBaseUrl != null && !emailBaseUrl.isBlank())
                ? emailBaseUrl.replaceAll("/$", "")
                : "https://www.mark2.in/erp";
        String passwordSetupLink = base + "/set-password?token=" + rawToken;
        String companyLoginUrl = base + "/c/" + company.getCompanyCode().trim().toLowerCase(java.util.Locale.ROOT)
                + "/login";

        boolean emailSent = false;
        String emailError = null;
        boolean dispatchedViaCommService = false;

        // Step 1: Attempt Central Communication Service dispatch with idempotency key
        if (communicationServiceClient != null && communicationServiceClient.isEnabled()) {
            try {
                String idempotencyKey = "user-provisioning-" + savedUser.getId();
                dispatchedViaCommService = communicationServiceClient.sendEmployeeProvisioningEmail(
                        company.getId(),
                        savedUser.getEmail(),
                        savedUser.getFullName(),
                        company.getCompanyName(),
                        savedUser.getUsername(),
                        passwordSetupLink,
                        companyLoginUrl,
                        setupExpirationHours,
                        idempotencyKey);
                if (dispatchedViaCommService) {
                    emailSent = true;
                    log.info(
                            "Provisioning email accepted by central Communication Service | userId={} | email={} | companyCode={}",
                            savedUser.getId(), savedUser.getEmail(), company.getCompanyCode());
                }
            } catch (Exception commEx) {
                log.warn("Central Communication Service call failed; falling back to local mailer | error={}",
                        commEx.getMessage());
            }
        }

        // Step 2: Graceful fallback to local EmailService if not dispatched centrally
        if (!dispatchedViaCommService) {
            try {
                emailService.sendProvisioningEmail(
                        savedUser.getEmail(),
                        savedUser.getFullName(),
                        company.getCompanyName(),
                        savedUser.getUsername(),
                        passwordSetupLink,
                        companyLoginUrl,
                        setupExpirationHours);
                emailSent = true;
                log.info("Provisioning email accepted by local email service | userId={} | email={} | companyCode={}",
                        savedUser.getId(), savedUser.getEmail(), company.getCompanyCode());
            } catch (Exception ex) {
                log.error("Failed to deliver user provisioning email | userId={} | email={} | error={}",
                        savedUser.getId(), savedUser.getEmail(), ex.getMessage(), ex);
                emailError = ex.getMessage();
            }
        }

        UserResponse response = userMapper.toResponse(savedUser);
        response.setNotes(savedUser.getNotes());
        response.setEmailSent(emailSent);
        response.setEmailError(emailError);
        return response;
    }

    @Override
    @Transactional
    public UserResponse resendSetupEmail(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        assertUserAccess(user);

        if (user.getAccountStatus() == AccountStatus.ACTIVE && user.getEmailStatus() == Status.VERIFIED) {
            throw new BadRequestException("User has already activated their account and set their password");
        }

        Company company = user.getCompany();
        if (company == null) {
            throw new BadRequestException("User is not associated with a company");
        }

        // Invalidate prior unused tokens
        List<UserToken> previousTokens = userTokenRepository.findByUser_IdAndTokenTypeInAndUsedFalse(
                user.getId(),
                List.of(TokenType.PASSWORD_SETUP, TokenType.PASSWORD_RESET, TokenType.EMAIL_VERIFICATION));
        for (UserToken pt : previousTokens) {
            pt.setUsed(true);
        }
        if (!previousTokens.isEmpty()) {
            userTokenRepository.saveAll(previousTokens);
        }

        // Find module for token
        Module module = userPortalAccessRepository
                .findFirstByUser_IdAndStatusTrueOrderByCreatedAtAsc(user.getId())
                .map(upa -> upa.getCompanyModule().getModule())
                .orElseGet(() -> moduleRepository.findByModuleStatus(true).stream().findFirst().orElse(null));

        String rawToken = JwtService.generateRandomToken();
        String hashedToken = hashToken(rawToken);

        UserToken userToken = UserToken.builder()
                .token(hashedToken)
                .user(user)
                .company(company)
                .module(module)
                .tokenType(TokenType.PASSWORD_SETUP)
                .expiresAt(LocalDateTime.now().plusHours(setupExpirationHours))
                .used(false)
                .build();
        userTokenRepository.save(userToken);

        String base = (emailBaseUrl != null && !emailBaseUrl.isBlank())
                ? emailBaseUrl.replaceAll("/$", "")
                : "https://www.mark2.in/erp";
        String passwordSetupLink = base + "/set-password?token=" + rawToken;
        String companyLoginUrl = base + "/c/" + company.getCompanyCode().trim().toLowerCase(java.util.Locale.ROOT)
                + "/login";

        boolean emailSent = false;
        String emailError = null;
        boolean dispatchedViaCommService = false;

        // Step 1: Attempt Central Communication Service dispatch with idempotency key
        if (communicationServiceClient != null && communicationServiceClient.isEnabled()) {
            try {
                String idempotencyKey = "user-resend-setup-" + user.getId() + "-" + System.currentTimeMillis();
                dispatchedViaCommService = communicationServiceClient.sendEmployeeProvisioningEmail(
                        company.getId(),
                        user.getEmail(),
                        user.getFullName(),
                        company.getCompanyName(),
                        user.getUsername(),
                        passwordSetupLink,
                        companyLoginUrl,
                        setupExpirationHours,
                        idempotencyKey);
                if (dispatchedViaCommService) {
                    emailSent = true;
                    log.info(
                            "Setup email re-sent successfully via central Communication Service | userId={} | email={}",
                            user.getId(), user.getEmail());
                }
            } catch (Exception commEx) {
                log.warn("Central Communication Service call failed on resend; falling back to local mailer | error={}",
                        commEx.getMessage());
            }
        }

        // Step 2: Graceful fallback to local EmailService
        if (!dispatchedViaCommService) {
            try {
                emailService.sendProvisioningEmail(
                        user.getEmail(),
                        user.getFullName(),
                        company.getCompanyName(),
                        user.getUsername(),
                        passwordSetupLink,
                        companyLoginUrl,
                        setupExpirationHours);
                emailSent = true;
                log.info("Setup email re-sent successfully via local email service | userId={} | email={}",
                        user.getId(), user.getEmail());
            } catch (Exception ex) {
                log.error("Failed to re-send setup email | userId={} | error={}", user.getId(), ex.getMessage(), ex);
                emailError = ex.getMessage();
            }
        }

        UserResponse response = userMapper.toResponse(user);
        response.setNotes(user.getNotes());
        response.setEmailSent(emailSent);
        response.setEmailError(emailError);
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserDetails(UUID userId) {
        return getUserDetails(userId, null);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserDetails(UUID userId, UUID requestedCompanyId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        assertUserAccess(user);

        UserResponse response = userMapper.toResponse(user);
        RequestContext.Context context = RequestContext.get();
        UUID effectiveCompanyId = requestedCompanyId != null
                ? requestedCompanyId
                : ((context != null && context.companyId() != null)
                        ? context.companyId()
                        : (user.getCompany() != null ? user.getCompany().getId() : null));

        UUID orgId = (context != null && context.organizationId() != null)
                ? context.organizationId()
                : (user.getCompany() != null && user.getCompany().getOrganization() != null
                        ? user.getCompany().getOrganization().getId()
                        : null);

        if (effectiveCompanyId != null) {
            response.setCompanyId(effectiveCompanyId);
            if (companyRepository != null) {
                Company resolvedComp = companyRepository.findById(effectiveCompanyId).orElse(null);
                if (resolvedComp != null) {
                    response.setCompanyCode(resolvedComp.getCompanyCode());
                    if (resolvedComp.getOrganization() != null) {
                        orgId = resolvedComp.getOrganization().getId();
                    }
                }
            }

            List<com.erp.auth_service.dto.response.RoleResponse> scopedRoles = new ArrayList<>();
            if (user.getUserRoles() != null) {
                for (UserRole ur : user.getUserRoles()) {
                    if (ur.getRole() != null && ur.getRole().isStatus()) {
                        Company roleCompany = ur.getRole().getCompany();
                        String roleName = ur.getRole().getName();
                        boolean matchesCompany = roleCompany != null
                                && effectiveCompanyId.equals(roleCompany.getId());
                        boolean isSystemGlobal = roleCompany == null
                                && ("SYSTEM_ADMIN".equalsIgnoreCase(roleName)
                                        || "ROLE_SYSTEM_ADMIN".equalsIgnoreCase(roleName));
                        boolean isOrgTemplateRole = roleCompany == null
                                && ur.getRole().getTemplate() != null
                                && ur.getRole().getTemplate().getOrganization() != null
                                && orgId != null
                                && orgId.equals(ur.getRole().getTemplate().getOrganization().getId());
                        if (matchesCompany || isSystemGlobal || isOrgTemplateRole) {
                            scopedRoles.add(userMapper.toRoleResponse(ur));
                        }
                    }
                }
            }
            if (scopedRoles.isEmpty() && userRoleRepository != null) {
                try {
                    List<UserRole> dbRoles = userRoleRepository.findAllByUser_IdAndCompany_Id(user.getId(),
                            effectiveCompanyId);
                    if (dbRoles != null) {
                        for (UserRole ur : dbRoles) {
                            if (ur.getRole() != null && ur.getRole().isStatus()) {
                                scopedRoles.add(userMapper.toRoleResponse(ur));
                            }
                        }
                    }
                } catch (Exception ignored) {
                }
            }
            response.setRole(scopedRoles);
        }

        com.erp.auth_service.dto.response.EffectivePermissionsResponse effective = permissionService
                .getEffectivePermissions(userId, effectiveCompanyId);
        response.setFeatures(effective.getFeatures());
        response.setPermissions(effective.getPermissions());

        attachCompanyAccessDetails(response, user, orgId);

        return response;
    }

    private void attachCompanyAccessDetails(UserResponse ur, User u, UUID organizationId) {
        if (organizationId != null && organizationMemberRepository != null && memberCompanyAccessRepository != null) {
            organizationMemberRepository.findByOrganization_IdAndUser_Id(organizationId, u.getId())
                    .ifPresent(m -> {
                        var accesses = memberCompanyAccessRepository.findActiveForMember(m.getId(), organizationId);
                        List<String> compNames = new ArrayList<>();
                        List<UUID> compIds = new ArrayList<>();
                        List<com.erp.auth_service.dto.platform.MemberCompanyRoleDto> compAccess = new ArrayList<>();
                        for (var acc : accesses) {
                            Company c = acc.getCompany();
                            compNames.add(c.getCompanyName());
                            compIds.add(c.getId());
                            UUID rId = null;
                            String rName = null;
                            if (userRoleRepository != null) {
                                var roles = userRoleRepository.findAllByUser_IdAndRole_Company_Id(u.getId(), c.getId());
                                if (roles != null && !roles.isEmpty() && roles.get(0).getRole() != null) {
                                    rId = roles.get(0).getRole().getId();
                                    rName = roles.get(0).getRole().getName();
                                }
                            }
                            compAccess.add(com.erp.auth_service.dto.platform.MemberCompanyRoleDto.builder()
                                    .companyId(c.getId())
                                    .companyName(c.getCompanyName())
                                    .companyCode(c.getCompanyCode())
                                    .roleId(rId)
                                    .roleName(rName)
                                    .active(acc.getActive())
                                    .build());
                        }
                        ur.setAuthorizedCompanies(compNames);
                        ur.setAuthorizedCompanyIds(compIds);
                        ur.setCompanyAccess(compAccess);
                        ur.setMemberId(m.getId());
                    });
        }
    }

    @Override
    @Transactional(readOnly = true)
    public UserListResponse getAllUsers(
            int page,
            int pageSize,
            String search,
            AccountStatus status,
            String role,
            UUID companyId) {

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
        assertCompanyOwnership(company);

        int validatedPage = Math.max(page, 1);

        int validatedPageSize = Math.min(
                Math.max(pageSize, 1),
                100);

        Pageable pageable = PageRequest.of(
                validatedPage - 1,
                validatedPageSize,
                Sort.by(
                        Sort.Direction.DESC,
                        "createdAt"));

        String cleanSearch = (search == null || search.isBlank())
                ? null
                : search.trim();

        String cleanRole = (role == null || role.isBlank() || "all".equalsIgnoreCase(role.trim()))
                ? null
                : role.trim();

        Specification<User> specification = Specification

                .where(
                        UserSpecification.hasSearch(
                                cleanSearch))

                .and(
                        UserSpecification.hasStatus(
                                status))

                .and(
                        UserSpecification.hasRole(
                                cleanRole))

                .and(
                        UserSpecification.hasCompany(
                                companyId))

                .and((root, query, cb) -> cb.notEqual(
                        cb.lower(
                                root.get("username")),
                        "system001"));

        Page<User> userPage = userRepository.findAll(
                specification,
                pageable);

        List<UserResponse> userResponses = new ArrayList<>();
        for (User u : userPage.getContent()) {
            UserResponse ur = userMapper.toResponse(u);
            ur.setCompanyId(companyId);
            ur.setCompanyCode(company.getCompanyCode());

            List<com.erp.auth_service.dto.response.RoleResponse> scopedRoles = new ArrayList<>();
            if (u.getUserRoles() != null) {
                for (UserRole r : u.getUserRoles()) {
                    if (r.getRole() != null && r.getRole().isStatus()) {
                        if (r.getRole().getCompany() == null
                                || companyId.equals(r.getRole().getCompany().getId())
                                || "SYSTEM_ADMIN".equalsIgnoreCase(r.getRole().getName())
                                || "OWNER".equalsIgnoreCase(r.getRole().getName())) {
                            scopedRoles.add(userMapper.toRoleResponse(r));
                        }
                    }
                }
            }
            if (scopedRoles.isEmpty() && userRoleRepository != null) {
                try {
                    List<UserRole> dbRoles = userRoleRepository.findAllByUser_IdAndCompany_Id(u.getId(), companyId);
                    if (dbRoles != null) {
                        for (UserRole r : dbRoles) {
                            if (r.getRole() != null && r.getRole().isStatus()) {
                                scopedRoles.add(userMapper.toRoleResponse(r));
                            }
                        }
                    }
                } catch (Exception ignored) {
                }
            }
            ur.setRole(scopedRoles);
            attachCompanyAccessDetails(ur, u,
                    company.getOrganization() != null ? company.getOrganization().getId() : null);
            userResponses.add(ur);
        }

        return UserListResponse.builder()

                .users(userResponses)

                .pagination(
                        PaginationResponse.builder()

                                .currentPage(
                                        validatedPage)

                                .pageSize(
                                        validatedPageSize)

                                .totalPages(
                                        userPage.getTotalPages())

                                .totalCount(
                                        userPage.getTotalElements())

                                .build())

                .build();
    }

    @Override
    public UserResponse update(UUID userId, UpdateUserRequest request) {
        return update(userId, request, null);
    }

    @Override
    public UserResponse update(UUID userId, UpdateUserRequest request, UUID companyId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        assertUserAccess(user);

        if (companyId != null && !PlatformSecurityUtil.isElevatedAdmin()) {
            boolean matchesPrimary = user.getCompany() != null && companyId.equals(user.getCompany().getId());
            boolean matchesMemberAccess = false;
            if (!matchesPrimary && user.getCompany() != null && user.getCompany().getOrganization() != null
                    && organizationMemberRepository != null && memberCompanyAccessRepository != null) {
                matchesMemberAccess = organizationMemberRepository
                        .findByOrganization_IdAndUser_Id(user.getCompany().getOrganization().getId(), userId)
                        .flatMap(m -> memberCompanyAccessRepository
                                .findByOrganizationMember_IdAndCompany_Id(m.getId(), companyId))
                        .map(a -> Boolean.TRUE.equals(a.getActive()))
                        .orElse(false);
            }
            if (!matchesPrimary && !matchesMemberAccess) {
                throw new ForbiddenException("Access denied: User does not belong to the selected company");
            }
        }

        if ("SYSTEM".equalsIgnoreCase(
                user.getCompany().getCompanyCode())) {

            if (request.getEmail() == null || request.getEmail().isBlank()) {
                throw new BadRequestException("Email is required");
            }

            user.setEmail(request.getEmail().trim());

            userRepository.save(user);
            return userMapper.toResponse(user);
        }

        String trimmedUsername = request.getUsername() != null ? request.getUsername().trim() : "";
        if (trimmedUsername.isBlank()) {
            throw new BadRequestException("Username is required");
        }
        if (!trimmedUsername.equalsIgnoreCase(user.getUsername()) && user.getCompany() != null) {
            userRepository.findByCompany_IdAndUsernameIgnoreCase(user.getCompany().getId(), trimmedUsername)
                    .filter(existing -> !existing.getId().equals(userId))
                    .ifPresent(existing -> {
                        throw new DuplicateResourceException("Username already in use: " + trimmedUsername);
                    });
        }

        String trimmedEmail = request.getEmail() != null ? request.getEmail().trim().toLowerCase() : "";
        if (trimmedEmail.isBlank()) {
            throw new BadRequestException("Email is required");
        }
        if (!trimmedEmail.equalsIgnoreCase(user.getEmail()) && user.getCompany() != null) {
            userRepository.findByCompany_IdAndEmailIgnoreCase(user.getCompany().getId(), trimmedEmail)
                    .filter(existing -> !existing.getId().equals(userId))
                    .ifPresent(existing -> {
                        throw new DuplicateResourceException("Email already in use: " + trimmedEmail);
                    });
        }

        String trimmedEmpId = request.getEmpId() != null && !request.getEmpId().isBlank()
                ? request.getEmpId().trim()
                : null;

        user.setEmpId(trimmedEmpId);
        user.setUsername(trimmedUsername);
        user.setFullName(request.getFullName().trim());
        user.setEmail(trimmedEmail);
        if (request.getNotes() != null) {
            String trimmedNotes = request.getNotes().trim();
            user.setNotes(trimmedNotes.isBlank() ? null : trimmedNotes);
        }
        if (request.getAccountStatus() != null && PlatformSecurityUtil.isOwnerOrAdmin()) {
            user.setAccountStatus(request.getAccountStatus());
        }
        if (request.getEmailStatus() != null && PlatformSecurityUtil.isOwnerOrAdmin()) {
            user.setEmailStatus(request.getEmailStatus());
        }

        userRepository.save(user);

        return userMapper.toResponse(user);
    }

    @Override
    public UserResponse updateStatus(UUID userId, AccountStatus status) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        assertUserAccess(user);

        if (status.equals(user.getAccountStatus())) {
            throw new DuplicateResourceException("User already has status: " + status);
        }

        if ("System001".equalsIgnoreCase(user.getUsername())) {
            throw new BadRequestException("You can't change account Status for System001");
        }

        user.setAccountStatus(status);
        user.setAccountStatus(status);
        userRepository.save(user);

        if (status == AccountStatus.BLOCKED) {
            sessionRepository.deleteByUser_Id(userId);
        }

        return userMapper.toResponse(user);
    }

    @Override
    @Transactional
    public void delete(UUID userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        assertUserAccess(user);

        if ("System001".equalsIgnoreCase(user.getUsername())) {
            throw new BadRequestException("You can't delete this user");
        }

        RequestContext.Context context = RequestContext.get();
        UUID companyContextId = context != null ? context.companyId() : null;

        // If called within a company context, check if user belongs to multiple
        // companies
        if (companyContextId != null && user.getCompany() != null && user.getCompany().getOrganization() != null) {
            UUID orgId = user.getCompany().getOrganization().getId();
            Optional<OrganizationMember> memberOpt = organizationMemberRepository
                    .findByOrganization_IdAndUser_Id(orgId, userId);

            if (memberOpt.isPresent()) {
                OrganizationMember member = memberOpt.get();
                List<MemberCompanyAccess> activeAccesses = memberCompanyAccessRepository
                        .findByOrganizationMember_IdAndActiveTrue(member.getId());

                // If user has access to multiple companies, revoke access only for this company
                if (activeAccesses.size() > 1
                        || activeAccesses.stream().anyMatch(a -> !a.getCompany().getId().equals(companyContextId))) {
                    // Revoke MemberCompanyAccess for this company
                    memberCompanyAccessRepository
                            .findByOrganizationMember_IdAndCompany_Id(member.getId(), companyContextId)
                            .ifPresent(mca -> {
                                mca.setActive(false);
                                memberCompanyAccessRepository.save(mca);
                            });

                    // Remove roles for this company
                    if (userRoleRepository != null) {
                        List<UserRole> companyRoles = userRoleRepository.findAllByUser_IdAndRole_Company_Id(userId,
                                companyContextId);
                        if (companyRoles != null && !companyRoles.isEmpty()) {
                            userRoleRepository.deleteAll(companyRoles);
                        }
                    }

                    // Remove portal access for this company
                    if (userPortalAccessRepository != null) {
                        List<UserPortalAccess> portalAccesses = userPortalAccessRepository
                                .findAllByUser_IdAndCompanyModule_Company_Id(userId, companyContextId);
                        if (portalAccesses != null && !portalAccesses.isEmpty()) {
                            userPortalAccessRepository.deleteAll(portalAccesses);
                        }
                    }

                    // Invalidate sessions for this user in this company
                    sessionRepository.deleteByUser_IdAndCompany_Id(userId, companyContextId);

                    // If user's primary company was this company, reassign to another active
                    // company
                    if (user.getCompany().getId().equals(companyContextId)) {
                        activeAccesses.stream()
                                .filter(a -> !a.getCompany().getId().equals(companyContextId)
                                        && Boolean.TRUE.equals(a.getActive()))
                                .findFirst()
                                .ifPresent(nextAccess -> {
                                    user.setCompany(nextAccess.getCompany());
                                    userRepository.save(user);
                                });
                    }

                    log.info("User {} removed from company {}, remaining active in other companies", userId,
                            companyContextId);
                    return;
                }
            }
        }

        // 1. Clear invitedBy on any other members invited by this user
        if (organizationMemberRepository != null) {
            try {
                organizationMemberRepository.clearInvitedBy(userId);
            } catch (Exception e) {
                log.warn("Failed to clear invitedBy for user {}: {}", userId, e.getMessage());
            }

            // Clean up organization memberships and company accesses for this user
            try {
                List<OrganizationMember> members = organizationMemberRepository.findByUser_Id(userId);
                for (OrganizationMember m : members) {
                    if (memberCompanyAccessRepository != null) {
                        List<MemberCompanyAccess> accesses = memberCompanyAccessRepository
                                .findByOrganizationMember_Id(m.getId());
                        if (accesses != null && !accesses.isEmpty()) {
                            memberCompanyAccessRepository.deleteAll(accesses);
                        }
                    }
                    organizationMemberRepository.delete(m);
                }
            } catch (Exception e) {
                log.warn("Failed to clean organization memberships for user {}: {}", userId, e.getMessage());
            }
        }

        // 2. Clean child user records
        if (userRoleRepository != null) {
            try {
                userRoleRepository.deleteByUser_Id(userId);
            } catch (Exception ignored) {
            }
        }
        if (userPortalAccessRepository != null) {
            try {
                userPortalAccessRepository.deleteByUser_Id(userId);
            } catch (Exception ignored) {
            }
        }
        if (userFeatureRepository != null) {
            try {
                userFeatureRepository.deleteByUser_Id(userId);
            } catch (Exception ignored) {
            }
        }
        if (userPermissionRepository != null) {
            try {
                userPermissionRepository.deleteByUser_Id(userId);
            } catch (Exception ignored) {
            }
        }
        if (userTokenRepository != null) {
            try {
                userTokenRepository.deleteByUser_Id(userId);
            } catch (Exception ignored) {
            }
        }

        List<Session> sessions = sessionRepository.findAllByUser_Id(userId);
        if (!sessions.isEmpty()) {
            sessionRepository.deleteAll(sessions);
        }

        userRepository.delete(user);
        log.info("User {} deleted successfully", userId);
    }

    @Override
    public String verifyEmail(String token) {

        if (token == null || token.isBlank()) {
            throw new BadCredentialsException("Token is required");
        }

        String cleanToken = token.trim();

        UserToken userToken = userTokenRepository.findByToken(cleanToken)
                .orElseThrow(() -> new BadCredentialsException("Invalid token"));

        if (userToken.getTokenType() != TokenType.EMAIL_VERIFICATION) {
            throw new BadCredentialsException("Invalid token type");
        }

        if (Boolean.TRUE.equals(userToken.getUsed())) {
            throw new BadCredentialsException("Token already used");
        }

        if (userToken.getExpiresAt() == null ||
                userToken.getExpiresAt().isBefore(LocalDateTime.now())) {

            throw new TokenExpiredException("Token expired");
        }

        User user = userToken.getUser();

        if (user == null) {
            throw new BadCredentialsException("Invalid token user");
        }
        if (user.getCompany() == null) {
            throw new BadCredentialsException("Company not found");
        }

        if (Boolean.FALSE.equals(user.getCompany().getActive())) {
            throw new BadRequestException("Company inactive");
        }
        if (user.getEmailStatus() == Status.VERIFIED) {

            userToken.setUsed(true);
            userTokenRepository.save(userToken);

            return "Email already verified";
        }

        user.setEmailStatus(Status.VERIFIED);
        user.setAccountStatus(AccountStatus.ACTIVE);

        userToken.setUsed(true);
        userRepository.save(user);
        userTokenRepository.save(userToken);

        return "Email verified successfully";
    }

    @Override
    public String forgotPassword(String email, UUID companyId) {
        try {
            Optional<User> optionalUser = userRepository.findByCompany_IdAndEmailIgnoreCase(companyId, email);

            if (optionalUser.isEmpty()) {
                return "Reset email sent";
            }

            User user = optionalUser.get();
            String tokenValue = jwtService.generateRandomToken();

            Module module = moduleRepository.findByModuleStatus(true).stream()
                    .findFirst()
                    .orElseGet(() -> moduleRepository.findAll().stream()
                            .findFirst()
                            .orElse(null));

            if (module == null) {
                throw new ResourceNotFoundException("No module found for token assignment");
            }

            UserToken token = UserToken.builder()
                    .token(tokenValue)
                    .user(user)
                    .company(user.getCompany())
                    .module(module)
                    .tokenType(TokenType.PASSWORD_RESET)
                    .expiresAt(LocalDateTime.now().plusMinutes(PASSWORD_RESET_MINUTES))
                    .used(false)
                    .build();

            userTokenRepository.save(token);

            String resetUrl = emailBaseUrl + "/reset-password?token=" + tokenValue;
            emailService.sendOtpEmail(user.getEmail(), resetUrl);

        } catch (Exception e) {
            log.error("Error sending reset email: {}", e.getMessage());
        }

        return "Reset email sent";
    }

    @Override
    @Transactional
    public String resetPassword(
            String token,
            String newPassword) {

        if (token == null || token.isBlank()) {
            throw new BadCredentialsException("Token is required");
        }

        if (newPassword == null || newPassword.isBlank()) {
            throw new BadCredentialsException("Password is required");
        }

        String cleanToken = token.trim();

        UserToken userToken = userTokenRepository.findByToken(cleanToken)
                .orElseThrow(() -> new BadCredentialsException("Invalid token"));

        if (userToken.getTokenType() != TokenType.PASSWORD_RESET) {
            throw new BadCredentialsException("Invalid token type");
        }

        if (Boolean.TRUE.equals(userToken.getUsed())) {
            throw new BadCredentialsException("Token already used");
        }

        if (userToken.getExpiresAt() == null ||
                userToken.getExpiresAt().isBefore(LocalDateTime.now())) {

            throw new TokenExpiredException("Token expired");
        }

        User user = userToken.getUser();

        if (user == null) {
            throw new BadCredentialsException("Invalid token user");
        }

        if (user.getCompany() == null) {
            throw new BadCredentialsException("Company not found");
        }

        if (Boolean.FALSE.equals(user.getCompany().getActive())) {
            throw new BadCredentialsException("Company inactive");
        }

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new BadCredentialsException("User inactive");
        }

        user.setPassword(
                passwordEncoder.encode(newPassword));

        userToken.setUsed(true);

        userRepository.save(user);
        userTokenRepository.save(userToken);

        return "Password updated successfully";
    }

    @Override
    @Transactional
    public String changePassword(
            UUID userId,
            String currentPassword,
            String newPassword) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (user.getCompany() == null) {
            throw new BadCredentialsException("Company not found");
        }

        if (Boolean.FALSE.equals(user.getCompany().getActive())) {
            throw new BadCredentialsException("Company inactive");
        }

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new BadCredentialsException("User inactive");
        }

        if (newPassword == null ||
                newPassword.isBlank()) {

            throw new BadRequestException(
                    "New password is required");
        }

        if (passwordEncoder.matches(
                newPassword,
                user.getPassword())) {

            throw new BadRequestException(
                    "New password must be different from current password");
        }

        RequestContext.Context context = RequestContext.get();
        boolean isElevatedOrAdmin = PlatformSecurityUtil.isElevatedAdmin();
        boolean isSelfChange = context != null && userId.equals(context.userId());

        // Enforce currentPassword only when a user changes their own password
        if (!isElevatedOrAdmin && isSelfChange) {
            if (currentPassword == null || currentPassword.isBlank()) {
                throw new BadRequestException("Current password is required");
            }

            if (!passwordEncoder.matches(
                    currentPassword,
                    user.getPassword())) {

                throw new BadCredentialsException(
                        "Current password is incorrect");
            }
        }

        user.setPassword(
                passwordEncoder.encode(newPassword));

        userRepository.save(user);

        sessionRepository.deleteByUser_Id(userId);

        userTokenRepository.deleteByUser_Id(userId);

        return "Password changed successfully";
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String accessToken) {

        if (accessToken == null || accessToken.isBlank()) {
            throw new BadCredentialsException("Access token is required");
        }

        if (!jwtDecoder.isTokenValid(accessToken)) {
            throw new BadCredentialsException(
                    "Invalid or expired access token");
        }

        log.info("Access token validated");

        UUID userId = jwtDecoder.extractUserId(accessToken);

        log.info("Extracted userId={} from access token", userId);

        Session session = sessionRepository
                .findByAccessToken(accessToken)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Session not found"));

        if (session.getAccessTokenValidTill() == null ||
                session.getAccessTokenValidTill()
                        .isBefore(LocalDateTime.now())) {

            throw new TokenExpiredException("Session expired");
        }

        if (session.getCompany() == null) {
            throw new BadCredentialsException("Company not found");
        }

        if (Boolean.FALSE.equals(
                session.getCompany().getActive())) {

            throw new BadCredentialsException(
                    "Company inactive");
        }

        if (session.getModule() == null) {
            throw new BadCredentialsException("Module not found");
        }

        if (Boolean.FALSE.equals(
                session.getModule().getModuleStatus())) {

            throw new BadCredentialsException(
                    "Module inactive");
        }

        User user = userRepository
                .findByIdWithRolesAndPortalAccess(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User not found"));

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {

            throw new BadCredentialsException(
                    "User account is inactive");
        }

        boolean companyMatches = user.getCompany() != null &&
                user.getCompany().getId().equals(session.getCompany().getId());

        if (!companyMatches) {
            if (session.getOrganization() != null) {
                boolean hasOrgAccess = organizationMemberRepository
                        .findByOrganization_IdAndUser_IdAndMembershipStatus(
                                session.getOrganization().getId(), user.getId(), MembershipStatus.ACTIVE)
                        .flatMap(member -> memberCompanyAccessRepository.findActiveCompany(
                                member.getId(), session.getOrganization().getId(), session.getCompany().getId()))
                        .isPresent();
                if (!hasOrgAccess) {
                    throw new BadCredentialsException("Company mismatch");
                }
            } else {
                throw new BadCredentialsException("Company mismatch");
            }
        }

        UserResponse response = userMapper.toResponse(user);
        com.erp.auth_service.dto.response.EffectivePermissionsResponse effective = permissionService
                .getEffectivePermissions(userId);
        response.setFeatures(effective.getFeatures());
        response.setPermissions(effective.getPermissions());

        return response;
    }

    // ═══════════════════════════════════════════════════════════════════════
    // GLOBAL SSO /ME — Common ERP Shell Authorization Context
    // ═══════════════════════════════════════════════════════════════════════

    @Override
    @Transactional
    public SsoMeResponse getSsoMe(String accessToken) {
        return getSsoMe(accessToken, (UUID) null);
    }

    @Override
    @Transactional
    public SsoMeResponse getSsoMe(String accessToken, String companyParam) {
        if (companyParam == null || companyParam.isBlank()) {
            return getSsoMe(accessToken, (UUID) null);
        }
        String clean = companyParam.trim();
        UUID uuid = null;
        try {
            uuid = UUID.fromString(clean);
        } catch (IllegalArgumentException ignored) {
        }
        if (uuid != null) {
            return getSsoMe(accessToken, uuid);
        }
        if (companyRepository != null) {
            Company comp = companyRepository.findByCompanyCode(clean)
                    .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + clean));
            return getSsoMe(accessToken, comp.getId());
        }
        return getSsoMe(accessToken, (UUID) null);
    }

    @Override
    @Transactional
    public SsoMeResponse getSsoMe(String accessToken, UUID requestedCompanyId) {

        if (accessToken == null || accessToken.isBlank()) {
            throw new BadCredentialsException("Access token is required");
        }

        if (!jwtDecoder.isTokenValid(accessToken)) {
            throw new BadCredentialsException("Invalid or expired access token");
        }

        UUID userId = jwtDecoder.extractUserId(accessToken);

        // Validate active session
        Session session = sessionRepository
                .findByAccessToken(accessToken)
                .orElseThrow(() -> new ResourceNotFoundException("Session not found"));

        if (session.getAccessTokenValidTill() == null ||
                session.getAccessTokenValidTill().isBefore(LocalDateTime.now())) {
            throw new TokenExpiredException("Session expired");
        }

        // Load user
        User user = userRepository
                .findByIdWithRolesAndPortalAccess(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new BadCredentialsException("User account is inactive");
        }

        // ── Organization context ───────────────────────────────────────────
        Organization organization = session.getOrganization();
        if (organization == null && session.getCompany() != null) {
            organization = session.getCompany().getOrganization();
        }

        // ── Membership ────────────────────────────────────────────────────
        SsoMeResponse.MembershipContext membershipCtx = null;
        final List<SsoMeResponse.CompanyContext> accessibleCompaniesAcc = new java.util.ArrayList<>();

        if (organization != null) {
            final UUID orgId = organization.getId();
            java.util.Optional<OrganizationMember> memberOpt = organizationMemberRepository
                    .findByOrganization_IdAndUser_IdAndMembershipStatus(
                            orgId, userId, MembershipStatus.ACTIVE);

            if (memberOpt.isPresent()) {
                OrganizationMember member = memberOpt.get();
                Company defaultComp = member.getDefaultCompany();
                boolean defaultValid = defaultComp != null
                        && Boolean.TRUE.equals(defaultComp.getActive())
                        && defaultComp.getOrganization() != null
                        && orgId.equals(defaultComp.getOrganization().getId())
                        && (member.getMemberType() == MemberType.OWNER
                                || memberCompanyAccessRepository
                                        .findActiveCompany(member.getId(), orgId, defaultComp.getId())
                                        .isPresent());
                membershipCtx = SsoMeResponse.MembershipContext.builder()
                        .memberId(member.getId())
                        .memberType(member.getMemberType())
                        .membershipStatus(member.getMembershipStatus())
                        .defaultCompanyId(defaultValid ? defaultComp.getId() : null)
                        .defaultCompanyName(defaultValid ? defaultComp.getCompanyName() : null)
                        .joinedAt(member.getJoinedAt())
                        .build();

                // All companies this member can access in the org
                memberCompanyAccessRepository
                        .findActiveForMember(member.getId(), orgId)
                        .forEach(mca -> {
                            List<com.erp.auth_service.dto.response.RoleResponse> compRoles = new java.util.ArrayList<>();
                            if (userRoleRepository != null) {
                                try {
                                    var urs = userRoleRepository.findAllByUser_IdAndRole_Company_Id(userId,
                                            mca.getCompany().getId());
                                    if (urs != null) {
                                        for (UserRole ur : urs) {
                                            if (ur.getRole() != null && ur.getRole().isStatus()) {
                                                compRoles.add(com.erp.auth_service.dto.response.RoleResponse.builder()
                                                        .id(ur.getRole().getId())
                                                        .name(ur.getRole().getName())
                                                        .status(ur.getRole().isStatus())
                                                        .build());
                                            }
                                        }
                                    }
                                } catch (Exception ignored) {
                                }
                            }
                            if (compRoles.isEmpty() && member.getMemberType() == MemberType.OWNER) {
                                compRoles.add(com.erp.auth_service.dto.response.RoleResponse.builder()
                                        .name("OWNER")
                                        .status(true)
                                        .build());
                            }
                            com.erp.auth_service.dto.response.RoleResponse primaryRole = compRoles.isEmpty() ? null
                                    : compRoles.get(0);

                            accessibleCompaniesAcc.add(
                                    SsoMeResponse.CompanyContext.builder()
                                            .id(mca.getCompany().getId())
                                            .code(mca.getCompany().getCompanyCode())
                                            .name(mca.getCompany().getCompanyName())
                                            .legalName(mca.getCompany().getLegalName())
                                            .active(mca.getCompany().getActive())
                                            .membership(SsoMeResponse.CompanyMembershipContext.builder()
                                                    .id(mca.getId())
                                                    .status(Boolean.TRUE.equals(mca.getActive()) ? "ACTIVE"
                                                            : "INACTIVE")
                                                    .role(primaryRole)
                                                    .roles(compRoles)
                                                    .build())
                                            .build());
                        });
            }
        }

        boolean isSystemAdmin = (user.getUserRoles() != null && user.getUserRoles().stream().anyMatch(
                ur -> ur.getRole() != null && ("SYSTEM_ADMIN".equalsIgnoreCase(ur.getRole().getName())
                        || "ROLE_SYSTEM_ADMIN".equalsIgnoreCase(ur.getRole().getName()))))
                || PlatformSecurityUtil.isElevatedAdmin();

        if (isSystemAdmin && companyRepository != null) {
            List<Company> allActiveCompanies = organization != null
                    ? companyRepository.findByOrganization_IdAndActiveTrue(organization.getId())
                    : companyRepository.findAll().stream().filter(c -> Boolean.TRUE.equals(c.getActive())).toList();
            for (Company comp : allActiveCompanies) {
                if (accessibleCompaniesAcc.stream().noneMatch(c -> c.getId().equals(comp.getId()))) {
                    accessibleCompaniesAcc.add(
                            SsoMeResponse.CompanyContext.builder()
                                    .id(comp.getId())
                                    .code(comp.getCompanyCode())
                                    .name(comp.getCompanyName())
                                    .legalName(comp.getLegalName())
                                    .active(comp.getActive())
                                    .membership(SsoMeResponse.CompanyMembershipContext.builder()
                                            .id(comp.getId())
                                            .status("ACTIVE")
                                            .role(com.erp.auth_service.dto.response.RoleResponse.builder()
                                                    .name("SYSTEM_ADMIN")
                                                    .status(true)
                                                    .build())
                                            .roles(List.of(com.erp.auth_service.dto.response.RoleResponse.builder()
                                                    .name("SYSTEM_ADMIN")
                                                    .status(true)
                                                    .build()))
                                            .build())
                                    .build());
                }
            }
        }

        List<SsoMeResponse.CompanyContext> accessibleCompanies = new java.util.ArrayList<>(accessibleCompaniesAcc);

        // ── Company context ────────────────────────────────────────────────
        Company currentCompany = null;
        if (requestedCompanyId != null && companyRepository != null) {
            java.util.Optional<Company> reqCompOpt = companyRepository.findById(requestedCompanyId);
            if (reqCompOpt.isPresent()) {
                Company candidate = reqCompOpt.get();
                boolean orgMatches = (organization == null || candidate.getOrganization() == null
                        || candidate.getOrganization().getId().equals(organization.getId()));
                boolean isOwnerOrAdmin = isSystemAdmin
                        || (membershipCtx != null && (membershipCtx.getMemberType() == MemberType.OWNER
                                || membershipCtx.getMemberType() == MemberType.ADMIN))
                        || (user.getUserRoles() != null && user.getUserRoles().stream().anyMatch(
                                ur -> ur.getRole() != null && ("OWNER".equalsIgnoreCase(ur.getRole().getName())
                                        || "ADMIN".equalsIgnoreCase(ur.getRole().getName()))));
                boolean hasAccess = isOwnerOrAdmin
                        || accessibleCompanies.stream().anyMatch(c -> c.getId().equals(candidate.getId()))
                        || (user.getCompany() != null && user.getCompany().getId().equals(candidate.getId()))
                        || (session.getCompany() != null && session.getCompany().getId().equals(candidate.getId()));
                if (orgMatches && hasAccess) {
                    currentCompany = candidate;
                } else if (!orgMatches) {
                    throw new ForbiddenException("Access denied: Company does not belong to authorized organization");
                } else {
                    throw new ForbiddenException("Access denied: User does not have access to requested company");
                }
            } else {
                throw new ResourceNotFoundException("Company not found: " + requestedCompanyId);
            }
        }

        if (currentCompany == null && session != null && session.getCompany() != null) {
            Company sessComp = session.getCompany();
            boolean orgMatches = (organization == null || sessComp.getOrganization() == null
                    || sessComp.getOrganization().getId().equals(organization.getId()));
            if (orgMatches) {
                currentCompany = sessComp;
            }
        }

        // Single-company automatic selection:
        // If user has exactly one active company membership, select it automatically.
        // If multiple companies are available, require an explicit valid selection.
        if (currentCompany == null && accessibleCompanies.size() == 1 && companyRepository != null) {
            currentCompany = companyRepository.findById(accessibleCompanies.get(0).getId()).orElse(null);
        }

        if (currentCompany != null && organization == null && currentCompany.getOrganization() != null) {
            organization = currentCompany.getOrganization();
        }

        if (currentCompany != null && session != null
                && (session.getCompany() == null || !currentCompany.getId().equals(session.getCompany().getId()))) {
            session.setCompany(currentCompany);
            sessionRepository.save(session);
        }

        final Company effectiveCompany = currentCompany;
        final UUID effectiveCompanyId = effectiveCompany != null ? effectiveCompany.getId() : null;

        // ── Subscription & Plan Context ───────────────────────────────────
        SsoMeResponse.SubscriptionContext subscriptionCtx = null;
        AccessMode effectiveAccessMode = AccessMode.FULL;
        SubscriptionPlan effectivePlan = null;

        // 1. Organization-level subscription (Authoritative in SaaS multi-tenant)
        Subscription orgSub = null;
        if (organization != null && subscriptionRepository != null) {
            java.util.Optional<Subscription> orgSubOpt = subscriptionRepository
                    .findEffectiveByOrganizationId(organization.getId());
            if (orgSubOpt.isEmpty()) {
                orgSubOpt = subscriptionRepository.findTopByOrganization_IdOrderByCreatedAtDesc(organization.getId());
            }
            if (orgSubOpt.isPresent()) {
                orgSub = orgSubOpt.get();
            }
        }

        // If organization has an ACTIVE paid subscription, it takes top priority!
        if (orgSub != null && orgSub.getStatus() == SubscriptionStatus.ACTIVE) {
            long daysRemaining = 0L;
            if (orgSub.getCurrentPeriodEnd() != null) {
                daysRemaining = java.time.temporal.ChronoUnit.DAYS.between(
                        LocalDateTime.now(), orgSub.getCurrentPeriodEnd());
                if (daysRemaining < 0) {
                    daysRemaining = 0L;
                }
            }

            subscriptionCtx = SsoMeResponse.SubscriptionContext.builder()
                    .id(orgSub.getId())
                    .planCode(orgSub.getPlanCode())
                    .status(orgSub.getStatus())
                    .accessMode(orgSub.getAccessMode())
                    .trialStartedAt(orgSub.getTrialStartedAt())
                    .trialEndsAt(orgSub.getTrialEndsAt())
                    .currentPeriodStart(orgSub.getCurrentPeriodStart())
                    .currentPeriodEnd(orgSub.getCurrentPeriodEnd())
                    .trialing(false)
                    .daysRemaining(daysRemaining)
                    .build();

            effectiveAccessMode = orgSub.getAccessMode();
            if (orgSub.getPlan() != null) {
                effectivePlan = orgSub.getPlan();
            } else if (orgSub.getPlanCode() != null && subscriptionPlanRepository != null) {
                final String planCodeLookup = orgSub.getPlanCode();
                effectivePlan = subscriptionPlanRepository
                        .findByCodeIgnoreCaseAndActiveTrue(planCodeLookup)
                        .or(() -> subscriptionPlanRepository.findByCodeIgnoreCase(planCodeLookup))
                        .orElse(null);
            }
        }

        // 2. If organization does not have an ACTIVE subscription, check
        // Company-specific subscription
        if (subscriptionCtx == null && effectiveCompany != null && companySubscriptionRepository != null) {
            java.util.Optional<CompanySubscription> compSubOpt = companySubscriptionRepository
                    .findTopByCompany_IdAndStatusInOrderByCreatedAtDesc(
                            effectiveCompanyId,
                            java.util.List.of(CompanySubscriptionStatus.ACTIVE, CompanySubscriptionStatus.TRIALING));
            if (compSubOpt.isEmpty()) {
                compSubOpt = companySubscriptionRepository.findTopByCompany_IdOrderByCreatedAtDesc(effectiveCompanyId);
            }

            if (compSubOpt.isPresent()) {
                CompanySubscription compSub = compSubOpt.get();
                boolean isTrialing = compSub.getStatus() == CompanySubscriptionStatus.TRIALING;
                boolean isExpired = compSub.getStatus() == CompanySubscriptionStatus.EXPIRED
                        || (compSub.getEndAt() != null && compSub.getEndAt().isBefore(LocalDateTime.now()));

                if (!isExpired && compSub.getPlan() != null) {
                    effectivePlan = compSub.getPlan();
                }

                long daysRemaining = 0L;
                if (compSub.getEndAt() != null) {
                    daysRemaining = java.time.temporal.ChronoUnit.DAYS.between(LocalDateTime.now(), compSub.getEndAt());
                    if (daysRemaining < 0)
                        daysRemaining = 0L;
                }

                subscriptionCtx = SsoMeResponse.SubscriptionContext.builder()
                        .id(compSub.getId())
                        .planCode(compSub.getPlan() != null ? compSub.getPlan().getCode() : "CUSTOM")
                        .status(isTrialing ? SubscriptionStatus.TRIALING
                                : (isExpired ? SubscriptionStatus.EXPIRED : SubscriptionStatus.ACTIVE))
                        .accessMode(isExpired ? AccessMode.READ_ONLY : AccessMode.FULL)
                        .trialStartedAt(compSub.getStartAt())
                        .trialEndsAt(isTrialing ? compSub.getEndAt() : null)
                        .currentPeriodStart(compSub.getStartAt())
                        .currentPeriodEnd(compSub.getEndAt())
                        .trialing(isTrialing && !isExpired)
                        .daysRemaining(daysRemaining)
                        .build();

                if (isExpired) {
                    effectiveAccessMode = AccessMode.READ_ONLY;
                }
            }
        }

        // 3. Fallback to organization subscription (trialing / expired / pending) if
        // still null
        if (subscriptionCtx == null && orgSub != null) {
            boolean isTrialing = orgSub.getStatus() == SubscriptionStatus.TRIALING
                    && (orgSub.getTrialEndsAt() == null || orgSub.getTrialEndsAt().isAfter(LocalDateTime.now()));

            long daysRemaining = 0L;
            if (isTrialing && orgSub.getTrialEndsAt() != null) {
                daysRemaining = java.time.temporal.ChronoUnit.DAYS.between(
                        LocalDateTime.now(), orgSub.getTrialEndsAt());
                if (daysRemaining < 0)
                    daysRemaining = 0L;
            } else if (orgSub.getStatus() == SubscriptionStatus.ACTIVE && orgSub.getCurrentPeriodEnd() != null) {
                daysRemaining = java.time.temporal.ChronoUnit.DAYS.between(
                        LocalDateTime.now(), orgSub.getCurrentPeriodEnd());
                if (daysRemaining < 0)
                    daysRemaining = 0L;
            }

            AccessMode subAccessMode = orgSub.getAccessMode();
            if (orgSub.getStatus() == SubscriptionStatus.PENDING) {
                subAccessMode = AccessMode.READ_ONLY;
            }

            subscriptionCtx = SsoMeResponse.SubscriptionContext.builder()
                    .id(orgSub.getId())
                    .planCode(orgSub.getPlanCode())
                    .status(orgSub.getStatus())
                    .accessMode(subAccessMode)
                    .trialStartedAt(orgSub.getTrialStartedAt())
                    .trialEndsAt(orgSub.getTrialEndsAt())
                    .currentPeriodStart(orgSub.getCurrentPeriodStart())
                    .currentPeriodEnd(orgSub.getCurrentPeriodEnd())
                    .trialing(isTrialing)
                    .daysRemaining(daysRemaining)
                    .build();

            effectiveAccessMode = subAccessMode;
            if (orgSub.getStatus() == SubscriptionStatus.EXPIRED
                    || (orgSub.getStatus() == SubscriptionStatus.TRIALING && orgSub.getTrialEndsAt() != null
                            && !orgSub.getTrialEndsAt().isAfter(LocalDateTime.now()))
                    || orgSub.getStatus() == SubscriptionStatus.PENDING) {
                effectiveAccessMode = AccessMode.READ_ONLY;
            }

            // Grant plan entitlements ONLY if ACTIVE or legitimately TRIALING (NEVER for
            // PENDING unconfirmed)
            boolean isValidPaidOrTrial = orgSub.getStatus() == SubscriptionStatus.ACTIVE
                    || (orgSub.getStatus() == SubscriptionStatus.TRIALING && isTrialing);

            if (effectivePlan == null && isValidPaidOrTrial && orgSub.getAccessMode() != AccessMode.BLOCKED) {
                if (orgSub.getPlan() != null) {
                    effectivePlan = orgSub.getPlan();
                } else if (orgSub.getPlanCode() != null && subscriptionPlanRepository != null) {
                    final String planCodeLookup = orgSub.getPlanCode();
                    effectivePlan = subscriptionPlanRepository
                            .findByCodeIgnoreCaseAndActiveTrue(planCodeLookup)
                            .or(() -> subscriptionPlanRepository.findByCodeIgnoreCase(planCodeLookup))
                            .orElse(null);
                }
            }
        }

        // Attach plan limits directly to subscriptionCtx for frontend consumption
        if (subscriptionCtx != null && effectivePlan != null) {
            subscriptionCtx.setMaxCompanies(effectivePlan.getMaxCompanies());
            subscriptionCtx.setMaxUsers(effectivePlan.getMaxUsers());
            subscriptionCtx.setMaxUsersPerCompany(effectivePlan.getMaxUsersPerCompany());
            subscriptionCtx.setPlanName(effectivePlan.getName());
        }

        if (organization != null && organization.getAccessMode() != null
                && organization.getAccessMode() != AccessMode.FULL) {
            effectiveAccessMode = organization.getAccessMode();
        }

        // 3. Fallback to default trial plan if still null (ONLY if access mode permits
        // and not expired/read-only)
        if (effectivePlan == null && subscriptionPlanRepository != null
                && effectiveAccessMode != AccessMode.BLOCKED && effectiveAccessMode != AccessMode.READ_ONLY) {
            effectivePlan = subscriptionPlanRepository.findByCodeIgnoreCaseAndActiveTrue("30_DAY_FREE_TRIAL")
                    .or(() -> subscriptionPlanRepository.findFirstByIsTrialTrueAndActiveTrue())
                    .orElse(null);
        }

        // ── Active Plan Modules ────────────────────────────────────────────
        List<Module> planActiveModules = new java.util.ArrayList<>();
        if (effectivePlan != null && Boolean.TRUE.equals(effectivePlan.getActive())
                && subscriptionPlanModuleRepository != null) {
            List<SubscriptionPlanModule> spms = subscriptionPlanModuleRepository
                    .findByPlan_IdAndActiveTrue(effectivePlan.getId());
            for (SubscriptionPlanModule spm : spms) {
                Module m = spm.getModule();
                if (m != null && Boolean.TRUE.equals(m.getModuleStatus())
                        && !"SYSTEM_ADMIN".equalsIgnoreCase(m.getName())) {
                    planActiveModules.add(m);
                }
            }
        }

        // Provision/sync CompanyModule records for currentCompany for all
        // planActiveModules
        if (effectiveCompany != null && companyModuleRepository != null && !planActiveModules.isEmpty()) {
            for (Module m : planActiveModules) {
                java.util.Optional<CompanyModule> cmOpt = companyModuleRepository
                        .findByCompany_IdAndModule_Id(effectiveCompanyId, m.getId());
                if (cmOpt.isEmpty()) {
                    companyModuleRepository.save(CompanyModule.builder()
                            .company(effectiveCompany)
                            .module(m)
                            .active(true)
                            .build());
                } else if (!Boolean.TRUE.equals(cmOpt.get().getActive())) {
                    CompanyModule cm = cmOpt.get();
                    cm.setActive(true);
                    companyModuleRepository.save(cm);
                }
            }
        }

        // ── Authorized modules ────────────────────────────────────────────
        final List<SsoMeResponse.ModuleContext> authorizedModulesAcc = new java.util.ArrayList<>();

        if (isSystemAdmin && moduleRepository != null) {
            // SYSTEM_ADMIN receives global administrative access to all active ERP/CRM
            // modules
            moduleRepository.findAll().stream()
                    .filter(m -> Boolean.TRUE.equals(m.getModuleStatus()))
                    .forEach(m -> authorizedModulesAcc.add(
                            SsoMeResponse.ModuleContext.builder()
                                    .id(m.getId())
                                    .name(m.getName())
                                    .code(m.getName().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "_"))
                                    .host(m.getHost())
                                    .active(true)
                                    .build()));
        } else if (effectiveCompany != null) {
            boolean hasCompanyOwnerOrAdminRole = user.getUserRoles() != null && user.getUserRoles().stream()
                    .anyMatch(ur -> ur.getRole() != null && ur.getRole().isStatus()
                            && (ur.getRole().getCompany() == null
                                    || effectiveCompanyId.equals(ur.getRole().getCompany().getId()))
                            && ("OWNER".equalsIgnoreCase(ur.getRole().getName())
                                    || "ADMIN".equalsIgnoreCase(ur.getRole().getName())));
            boolean isOwner = (membershipCtx != null && (membershipCtx.getMemberType() == MemberType.OWNER
                    || membershipCtx.getMemberType() == MemberType.ADMIN))
                    || hasCompanyOwnerOrAdminRole;

            if (isOwner) {
                // Owner gets ALL active modules from the company's active subscription plan
                if (!planActiveModules.isEmpty()) {
                    for (Module m : planActiveModules) {
                        authorizedModulesAcc.add(
                                SsoMeResponse.ModuleContext.builder()
                                        .id(m.getId())
                                        .name(m.getName())
                                        .code(m.getName().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+",
                                                "_"))
                                        .host(m.getHost())
                                        .active(true)
                                        .build());
                    }

                    // Ensure Owner role exists and has permissions for all plan modules
                    // (read-only on /me: never re-insert a deleted UserRole for the user here)
                    if (roleRepository != null && permissionService != null && effectiveCompany != null) {
                        Role ownerRole = roleRepository
                                .findByCompany_IdAndNameIgnoreCase(effectiveCompanyId, "OWNER")
                                .orElse(null);

                        if (ownerRole != null && ownerRole.getId() != null) {
                            List<String> modNames = planActiveModules.stream().map(Module::getName).toList();
                            permissionService.assignOwnerRolePermissions(ownerRole, modNames, userId);
                        }
                    }
                } else if (companyModuleRepository != null) {
                    // Fallback if no plan modules mapped (e.g. legacy/mock tests)
                    companyModuleRepository.findByCompany_IdAndActiveTrue(effectiveCompanyId).stream()
                            .filter(cm -> cm.getModule() != null
                                    && Boolean.TRUE.equals(cm.getModule().getModuleStatus())
                                    && !"SYSTEM_ADMIN".equalsIgnoreCase(cm.getModule().getName()))
                            .forEach(cm -> authorizedModulesAcc.add(
                                    SsoMeResponse.ModuleContext.builder()
                                            .id(cm.getModule().getId())
                                            .name(cm.getModule().getName())
                                            .code(cm.getModule().getName().toLowerCase(java.util.Locale.ROOT)
                                                    .replaceAll("[^a-z0-9]+", "_"))
                                            .host(cm.getModule().getHost())
                                            .active(Boolean.TRUE.equals(cm.getActive()))
                                            .build()));
                }
            } else {
                // Normal employee: respect user portal access + company modules + plan modules
                List<UserPortalAccess> userAccess = userPortalAccessRepository != null
                        ? userPortalAccessRepository.findAllByUser_Id(userId)
                        : java.util.Collections.emptyList();
                java.util.Set<UUID> allowedCompanyModuleIds = userAccess.stream()
                        .filter(UserPortalAccess::isStatus)
                        .filter(upa -> upa.getCompanyModule() != null
                                && upa.getCompanyModule().getCompany() != null
                                && upa.getCompanyModule().getCompany().getId().equals(effectiveCompanyId))
                        .map(upa -> upa.getCompanyModule().getId())
                        .collect(java.util.stream.Collectors.toSet());

                java.util.Set<UUID> planModuleIds = planActiveModules.stream()
                        .map(Module::getId)
                        .collect(java.util.stream.Collectors.toSet());

                if (companyModuleRepository != null) {
                    companyModuleRepository.findByCompany_IdAndActiveTrue(effectiveCompanyId).stream()
                            .filter(cm -> planModuleIds.isEmpty() || planModuleIds.contains(cm.getModule().getId())) // must
                                                                                                                     // be
                                                                                                                     // in
                                                                                                                     // plan!
                            .filter(cm -> allowedCompanyModuleIds.isEmpty()
                                    || allowedCompanyModuleIds.contains(cm.getId())) // must be granted to user!
                            .filter(cm -> cm.getModule() != null
                                    && Boolean.TRUE.equals(cm.getModule().getModuleStatus())
                                    && !"SYSTEM_ADMIN".equalsIgnoreCase(cm.getModule().getName()))
                            .forEach(cm -> authorizedModulesAcc.add(
                                    SsoMeResponse.ModuleContext.builder()
                                            .id(cm.getModule().getId())
                                            .name(cm.getModule().getName())
                                            .code(cm.getModule().getName().toLowerCase(java.util.Locale.ROOT)
                                                    .replaceAll("[^a-z0-9]+", "_"))
                                            .host(cm.getModule().getHost())
                                            .active(Boolean.TRUE.equals(cm.getActive()))
                                            .build()));
                }
            }
        } else if (membershipCtx != null && membershipCtx.getMemberType() == MemberType.OWNER) {
            // Owner organization session: gets entitled modules from active subscription
            // plan
            for (Module m : planActiveModules) {
                authorizedModulesAcc.add(
                        SsoMeResponse.ModuleContext.builder()
                                .id(m.getId())
                                .name(m.getName())
                                .code(m.getName().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "_"))
                                .host(m.getHost())
                                .active(true)
                                .build());
            }
        }

        List<SsoMeResponse.ModuleContext> authorizedModules = new java.util.ArrayList<>(authorizedModulesAcc);

        // ── Roles ─────────────────────────────────────────────────────────
        List<com.erp.auth_service.dto.response.RoleResponse> roles = user.getUserRoles() == null
                ? new java.util.ArrayList<>()
                : user.getUserRoles().stream()
                        .filter(ur -> ur.getRole() != null && ur.getRole().isStatus())
                        .filter(ur -> effectiveCompanyId == null || ur.getRole().getCompany() == null
                                || effectiveCompanyId.equals(ur.getRole().getCompany().getId()))
                        .map(ur -> com.erp.auth_service.dto.response.RoleResponse.builder()
                                .id(ur.getRole().getId())
                                .name(ur.getRole().getName())
                                .status(ur.getRole().isStatus())
                                .build())
                        .collect(java.util.stream.Collectors.toList());

        if (roles.isEmpty() && userRoleRepository != null && effectiveCompanyId != null) {
            try {
                List<UserRole> dbRoles = userRoleRepository.findAllByUser_IdAndCompany_Id(userId, effectiveCompanyId);
                if (dbRoles != null) {
                    for (UserRole ur : dbRoles) {
                        if (ur.getRole() != null && ur.getRole().isStatus()) {
                            roles.add(com.erp.auth_service.dto.response.RoleResponse.builder()
                                    .id(ur.getRole().getId())
                                    .name(ur.getRole().getName())
                                    .status(ur.getRole().isStatus())
                                    .build());
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }

        if (roles.isEmpty() && membershipCtx != null && membershipCtx.getMemberType() == MemberType.OWNER) {
            UUID ownerRoleId = null;
            if (roleRepository != null && effectiveCompanyId != null) {
                ownerRoleId = roleRepository.findByCompany_IdAndNameIgnoreCase(effectiveCompanyId, "OWNER")
                        .map(Role::getId)
                        .orElse(null);
            }
            roles.add(com.erp.auth_service.dto.response.RoleResponse.builder()
                    .id(ownerRoleId)
                    .name("OWNER")
                    .status(true)
                    .build());
        } else if (membershipCtx != null && membershipCtx.getMemberType() != null && roles.isEmpty()) {
            roles.add(com.erp.auth_service.dto.response.RoleResponse.builder()
                    .name(membershipCtx.getMemberType().name())
                    .status(true)
                    .build());
        }
        if (isSystemAdmin && roles.stream().noneMatch(r -> "SYSTEM_ADMIN".equalsIgnoreCase(r.getName()))) {
            roles.add(0, com.erp.auth_service.dto.response.RoleResponse.builder()
                    .name("SYSTEM_ADMIN")
                    .status(true)
                    .build());
        }
        if (roles.isEmpty()) {
            roles.add(com.erp.auth_service.dto.response.RoleResponse.builder()
                    .name("MEMBER")
                    .status(true)
                    .build());
        }

        // ── Permissions / Features ─────────────────────────────────────────
        com.erp.auth_service.dto.response.EffectivePermissionsResponse effective = permissionService
                .getEffectivePermissions(userId, effectiveCompanyId);

        // ── Nest features+permissions into authorizedModules ───────────────
        authorizedModules = nestFeaturesAndPermissions(authorizedModules, effective);

        // ── Populate accessibleCompanies[].modules ─────────────────────────
        // For each accessible company, load its active modules and nest its
        // company-specific features+permissions
        if (!accessibleCompanies.isEmpty()) {
            java.util.List<SsoMeResponse.CompanyContext> enrichedCompanies = new java.util.ArrayList<>();
            for (SsoMeResponse.CompanyContext cc : accessibleCompanies) {
                java.util.List<SsoMeResponse.ModuleContext> compMods = new java.util.ArrayList<>();
                if (effectiveCompanyId != null && effectiveCompanyId.equals(cc.getId())) {
                    compMods = authorizedModules != null ? authorizedModules : java.util.Collections.emptyList();
                } else if (isSystemAdmin && moduleRepository != null) {
                    final List<SsoMeResponse.ModuleContext> baseMods = new java.util.ArrayList<>();
                    moduleRepository.findAll().stream()
                            .filter(m -> Boolean.TRUE.equals(m.getModuleStatus()))
                            .forEach(m -> baseMods.add(
                                    SsoMeResponse.ModuleContext.builder()
                                            .id(m.getId())
                                            .name(m.getName())
                                            .code(m.getName().toLowerCase(java.util.Locale.ROOT)
                                                    .replaceAll("[^a-z0-9]+", "_"))
                                            .host(m.getHost())
                                            .active(true)
                                            .features(java.util.Collections.emptyList())
                                            .build()));
                    if (permissionService != null) {
                        try {
                            com.erp.auth_service.dto.response.EffectivePermissionsResponse compEffective = permissionService
                                    .getEffectivePermissions(userId, cc.getId());
                            compMods = nestFeaturesAndPermissions(baseMods, compEffective);
                        } catch (Exception ignored) {
                            compMods = baseMods;
                        }
                    } else {
                        compMods = baseMods;
                    }
                } else {
                    try {
                        if (companyModuleRepository != null) {
                            java.util.List<CompanyModule> cms = companyModuleRepository
                                    .findByCompany_IdAndActiveTrue(cc.getId());
                            for (CompanyModule cm : cms) {
                                if (cm.getModule() != null && Boolean.TRUE.equals(cm.getModule().getModuleStatus())
                                        && !"SYSTEM_ADMIN".equalsIgnoreCase(cm.getModule().getName())) {
                                    compMods.add(SsoMeResponse.ModuleContext.builder()
                                            .id(cm.getModule().getId())
                                            .name(cm.getModule().getName())
                                            .code(cm.getModule().getName().toLowerCase(java.util.Locale.ROOT)
                                                    .replaceAll("[^a-z0-9]+", "_"))
                                            .host(cm.getModule().getHost())
                                            .active(Boolean.TRUE.equals(cm.getActive()))
                                            .features(java.util.Collections.emptyList())
                                            .build());
                                }
                            }
                        }
                        if (permissionService != null) {
                            com.erp.auth_service.dto.response.EffectivePermissionsResponse compEffective = permissionService
                                    .getEffectivePermissions(userId, cc.getId());
                            compMods = nestFeaturesAndPermissions(compMods, compEffective);
                        }
                    } catch (Exception ignored) {
                    }
                }
                enrichedCompanies.add(SsoMeResponse.CompanyContext.builder()
                        .id(cc.getId())
                        .code(cc.getCode())
                        .name(cc.getName())
                        .legalName(cc.getLegalName())
                        .active(cc.getActive())
                        .membership(cc.getMembership())
                        .modules(compMods != null ? compMods : java.util.Collections.emptyList())
                        .build());
            }
            accessibleCompanies = enrichedCompanies;
        }

        // ── Build response ─────────────────────────────────────────────────
        return SsoMeResponse.builder()
                .user(SsoMeResponse.UserContext.builder()
                        .id(user.getId())
                        .username(user.getUsername())
                        .email(user.getEmail())
                        .fullName(user.getFullName())
                        .empId(user.getEmpId())
                        .accountStatus(user.getAccountStatus())
                        .emailStatus(user.getEmailStatus())
                        .createdAt(user.getCreatedAt())
                        .build())
                .organization(organization == null ? null
                        : SsoMeResponse.OrganizationContext.builder()
                                .id(organization.getId())
                                .code(organization.getOrganizationCode())
                                .name(organization.getDisplayName())
                                .status(organization.getStatus())
                                .accessMode(organization.getAccessMode())
                                .timezone(organization.getTimezone())
                                .currency(organization.getCurrency())
                                .build())
                .currentCompany(effectiveCompany == null ? null
                        : SsoMeResponse.CompanyContext.builder()
                                .id(effectiveCompany.getId())
                                .code(effectiveCompany.getCompanyCode())
                                .name(effectiveCompany.getCompanyName())
                                .legalName(effectiveCompany.getLegalName())
                                .active(effectiveCompany.getActive())
                                .membership(SsoMeResponse.CompanyMembershipContext.builder()
                                        .status("ACTIVE")
                                        .role(roles.isEmpty() ? null : roles.get(0))
                                        .roles(roles)
                                        .build())
                                .modules(authorizedModules != null ? authorizedModules
                                        : java.util.Collections.emptyList())
                                .build())
                .companies(accessibleCompanies)
                .membership(membershipCtx)
                .subscription(subscriptionCtx)
                .accessMode(effectiveAccessMode.name())
                .modules(authorizedModules != null ? authorizedModules : java.util.Collections.emptyList())
                .roles(roles)
                .features(effective != null ? effective.getFeatures() : java.util.Collections.emptyList())
                .permissions(effective != null ? effective.getPermissions() : java.util.Collections.emptyList())
                .organizations(organization == null ? java.util.Collections.emptyList()
                        : List.of(SsoMeResponse.OrganizationTreeContext.builder()
                                .id(organization.getId())
                                .code(organization.getOrganizationCode())
                                .name(organization.getDisplayName())
                                .membership(membershipCtx)
                                .subscription(subscriptionCtx)
                                .accessMode(effectiveAccessMode.name())
                                .companies(accessibleCompanies)
                                .build()))
                .activeOrganizationId(organization != null ? organization.getId() : null)
                .activeCompanyId(effectiveCompanyId)
                .build();
    }

    private List<SsoMeResponse.ModuleContext> nestFeaturesAndPermissions(
            List<SsoMeResponse.ModuleContext> rawModules,
            com.erp.auth_service.dto.response.EffectivePermissionsResponse effective) {
        if (rawModules == null || rawModules.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        if (effective == null) {
            return rawModules.stream()
                    .map(m -> SsoMeResponse.ModuleContext.builder()
                            .id(m.getId())
                            .name(m.getName())
                            .code(m.getCode())
                            .host(m.getHost())
                            .active(m.isActive())
                            .features(m.getFeatures() != null ? m.getFeatures() : java.util.Collections.emptyList())
                            .build())
                    .collect(java.util.stream.Collectors.toList());
        }

        // Build: moduleName (upper) -> map of featureCode -> FeatureContext
        java.util.Map<String, java.util.Map<String, SsoMeResponse.FeatureContext>> featsByModule = new java.util.HashMap<>();
        if (effective.getPermissions() != null) {
            for (com.erp.auth_service.dto.response.UserPermissionDetailDto perm : effective.getPermissions()) {
                String modKey = perm.getModuleName() != null
                        ? perm.getModuleName().toUpperCase(java.util.Locale.ROOT)
                        : "";
                java.util.Map<String, SsoMeResponse.FeatureContext> featureMap = featsByModule.computeIfAbsent(modKey,
                        k -> new java.util.LinkedHashMap<>());
                featureMap.computeIfAbsent(perm.getFeatureCode(), fc -> SsoMeResponse.FeatureContext.builder()
                        .code(perm.getFeatureCode())
                        .name(perm.getFeatureCode())
                        .featureCode(perm.getFeatureCode())
                        .featureName(perm.getFeatureCode())
                        .permissions(new java.util.ArrayList<>())
                        .build())
                        .getPermissions().add(perm);
            }
        }
        // Patch feature names from effective.getFeatures()
        if (effective.getFeatures() != null) {
            for (com.erp.auth_service.dto.response.UserFeatureDto feat : effective.getFeatures()) {
                String modKey = feat.getModuleName() != null
                        ? feat.getModuleName().toUpperCase(java.util.Locale.ROOT)
                        : "";
                java.util.Map<String, SsoMeResponse.FeatureContext> featureMap = featsByModule.get(modKey);
                if (featureMap != null && featureMap.containsKey(feat.getFeatureCode())) {
                    SsoMeResponse.FeatureContext fc = featureMap.get(feat.getFeatureCode());
                    fc.setName(feat.getFeatureName());
                    fc.setFeatureName(feat.getFeatureName());
                }
            }
        }

        List<SsoMeResponse.ModuleContext> result = new java.util.ArrayList<>();
        for (SsoMeResponse.ModuleContext mc : rawModules) {
            String modKey = mc.getName() != null
                    ? mc.getName().toUpperCase(java.util.Locale.ROOT)
                    : "";
            java.util.Map<String, SsoMeResponse.FeatureContext> featureMap = featsByModule.get(modKey);
            if (featureMap == null) {
                for (java.util.Map.Entry<String, java.util.Map<String, SsoMeResponse.FeatureContext>> entry : featsByModule
                        .entrySet()) {
                    if (modKey.startsWith(entry.getKey()) || entry.getKey().startsWith(modKey)) {
                        featureMap = entry.getValue();
                        break;
                    }
                }
            }
            java.util.List<SsoMeResponse.FeatureContext> featureList = featureMap != null
                    ? new java.util.ArrayList<>(featureMap.values())
                    : java.util.Collections.emptyList();
            result.add(SsoMeResponse.ModuleContext.builder()
                    .id(mc.getId())
                    .name(mc.getName())
                    .code(mc.getCode())
                    .host(mc.getHost())
                    .active(mc.isActive())
                    .features(featureList)
                    .build());
        }
        return result;
    }

    @Override
    public Status verifyEmailAdmin(UUID id, Status status) {

        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if ("System001".equalsIgnoreCase(user.getUsername())) {
            throw new BadRequestException("You can't update System001 email status");
        }

        user.setEmailStatus(status);
        userRepository.save(user);

        return user.getEmailStatus();
    }

    // helper method
    private static String generate(int length) {
        if (length < 8) {
            throw new IllegalArgumentException("Password length must be >= 8");
        }

        StringBuilder password = new StringBuilder(length);
        password.append(UPPER.charAt(RANDOM.nextInt(UPPER.length())));
        password.append(LOWER.charAt(RANDOM.nextInt(LOWER.length())));
        password.append(DIGITS.charAt(RANDOM.nextInt(DIGITS.length())));
        password.append(SPECIAL.charAt(RANDOM.nextInt(SPECIAL.length())));

        for (int i = 4; i < length; i++) {
            password.append(ALL.charAt(RANDOM.nextInt(ALL.length())));
        }

        return shuffle(password.toString());
    }

    private static String shuffle(String input) {
        char[] array = input.toCharArray();
        for (int i = array.length - 1; i > 0; i--) {
            int j = RANDOM.nextInt(i + 1);
            char temp = array[i];
            array[i] = array[j];
            array[j] = temp;
        }
        return new String(array);
    }
}
