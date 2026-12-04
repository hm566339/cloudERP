package com.erp.auth_service.controller;

import com.erp.auth_service.config.RazorpayProperties;
import com.erp.auth_service.dto.request.OrganizationSignupRequest;
import com.erp.auth_service.dto.response.OrganizationSignupResponse;
import com.erp.auth_service.dto.response.ResponseWrapper;
import com.erp.auth_service.dto.subscription.RazorpayOrderDto;
import com.erp.auth_service.exception.BadRequestException;
import com.erp.auth_service.exception.ResourceNotFoundException;
import com.erp.auth_service.model.*;
import com.erp.auth_service.repository.*;
import com.erp.auth_service.service.OrganizationService;
import com.erp.auth_service.service.PaymentWebhookService;
import com.erp.auth_service.service.razorpay.RazorpayService;
import com.erp.auth_service.utility.AccessMode;
import com.erp.auth_service.utility.CompanySubscriptionStatus;
import com.erp.auth_service.utility.OrganizationStatus;
import com.erp.auth_service.utility.SubscriptionStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping({"/api/billing/v1", "/api/sso/billing/v1"})
@RequiredArgsConstructor
@Slf4j
public class PublicBillingController {

    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final PaymentRepository paymentRepository;
    private final OrganizationRepository organizationRepository;
    private final CompanyRepository companyRepository;
    private final CompanySubscriptionRepository companySubscriptionRepository;
    private final EnterpriseInquiryRepository enterpriseInquiryRepository;
    private final OrganizationService organizationService;
    private final RazorpayService razorpayService;
    private final RazorpayProperties razorpayProperties;
    private final PaymentWebhookService paymentWebhookService;
    private final ObjectMapper objectMapper;

    @GetMapping("/plans")
    public ResponseEntity<ResponseWrapper<List<Map<String, Object>>>> getPublicPlans() {
        List<SubscriptionPlan> plans = subscriptionPlanRepository.findByActiveTrueAndDeletedFalse().stream()
                .sorted(Comparator.comparingInt(p -> p.getSortOrder() != null ? p.getSortOrder() : 99))
                .toList();

        List<Map<String, Object>> payload = new ArrayList<>();
        for (SubscriptionPlan plan : plans) {
            BigDecimal monthly = plan.resolvePriceForCycle("MONTHLY");
            BigDecimal annual = plan.resolvePriceForCycle("ANNUAL");
            BigDecimal annualMonthlyEq = annual.compareTo(BigDecimal.ZERO) > 0
                    ? annual.divide(BigDecimal.valueOf(12), 0, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", plan.getId());
            item.put("code", plan.getCode());
            item.put("name", plan.getName());
            item.put("description", plan.getDescription());
            item.put("billingCycle", plan.getBillingCycle());
            item.put("isTrial", Boolean.TRUE.equals(plan.getIsTrial()));
            item.put("durationDays", plan.getDurationDays());
            item.put("monthlyPriceInr", monthly);
            item.put("annualPriceInr", annual);
            item.put("annualMonthlyEquivalentInr", annualMonthlyEq);
            item.put("annualDiscountPct", plan.getAnnualDiscountPct());
            item.put("currency", plan.getCurrency() != null ? plan.getCurrency() : "INR");
            item.put("maxCompanies", plan.getMaxCompanies());
            item.put("maxUsersPerCompany", plan.getMaxUsersPerCompany());
            item.put("featureFlags", parseFeatureFlags(plan.getFeatureFlagsJson()));
            payload.add(item);
        }
        return ResponseEntity.ok(ResponseWrapper.success(payload));
    }

    @PostMapping("/trial/start")
    public ResponseEntity<ResponseWrapper<OrganizationSignupResponse>> startTrial(
            @Valid @RequestBody OrganizationSignupRequest request) {
        OrganizationSignupResponse response = organizationService.signup(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ResponseWrapper.success(response));
    }

    @PostMapping("/checkout/create-order")
    @Transactional
    public ResponseEntity<ResponseWrapper<Map<String, Object>>> createCheckoutOrder(
            @RequestBody Map<String, Object> body) {
        String planCode = body.get("planCode") != null ? String.valueOf(body.get("planCode")).trim() : null;
        if (planCode == null || planCode.isBlank()) {
            throw new BadRequestException("planCode is required");
        }
        String billingCycle = body.get("billingCycle") != null
                ? String.valueOf(body.get("billingCycle")).trim().toUpperCase()
                : "MONTHLY";

        SubscriptionPlan plan = resolvePlanByCodeOrAlias(planCode);
        if (!Boolean.TRUE.equals(plan.getActive()) || Boolean.TRUE.equals(plan.getDeleted())) {
            throw new BadRequestException("Selected subscription plan is not active: " + planCode);
        }
        if (Boolean.TRUE.equals(plan.getIsTrial()) || plan.getPrice() == null || plan.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Use /trial/start for free trial provisioning.");
        }

        // Compute authoritative amount strictly on the server
        BigDecimal authoritativeAmount = plan.resolvePriceForCycle(billingCycle);
        long amountInPaise = authoritativeAmount.multiply(BigDecimal.valueOf(100))
                .setScale(0, RoundingMode.HALF_UP)
                .longValue();

        Organization organization;
        if (body.get("organizationId") != null && !String.valueOf(body.get("organizationId")).isBlank()) {
            UUID orgId = UUID.fromString(String.valueOf(body.get("organizationId")));
            organization = organizationRepository.findById(orgId)
                    .orElseThrow(() -> new ResourceNotFoundException("Organization not found: " + orgId));
        } else {
            // Brand-new organization onboarding + checkout
            OrganizationSignupRequest signupReq = objectMapper.convertValue(body.get("signup") != null ? body.get("signup") : body,
                    OrganizationSignupRequest.class);
            OrganizationSignupResponse created = organizationService.signup(signupReq);
            organization = organizationRepository.findById(created.getOrganization().getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Newly created organization not found"));
        }

        Map<String, String> notes = new HashMap<>();
        notes.put("organization_id", organization.getId().toString());
        notes.put("organization_code", organization.getOrganizationCode());
        notes.put("plan_id", plan.getId().toString());
        notes.put("plan_code", plan.getCode());
        notes.put("billing_cycle", billingCycle);
        notes.put("payment_type", "PLAN_CHECKOUT");

        String receipt = "rcpt_" + organization.getId().toString().substring(0, 8) + "_" + System.currentTimeMillis();
        RazorpayOrderDto rzpOrder = razorpayService.createOrder(authoritativeAmount, "INR", receipt, notes);

        Subscription pendingSub = subscriptionRepository.save(Subscription.builder()
                .organization(organization)
                .plan(plan)
                .planCode(plan.getCode())
                .billingCycle(billingCycle)
                .planVersionCode(plan.getPlanVersion() != null ? plan.getPlanVersion() : "v1")
                .price(authoritativeAmount)
                .priceAtSubscription(authoritativeAmount)
                .currency("INR")
                .status(SubscriptionStatus.PENDING)
                .accessMode(AccessMode.FULL)
                .razorpayOrderId(rzpOrder.getId())
                .build());

        paymentRepository.save(Payment.builder()
                .organization(organization)
                .subscription(pendingSub)
                .provider("razorpay")
                .providerPaymentId(rzpOrder.getId())
                .razorpayOrderId(rzpOrder.getId())
                .amount(authoritativeAmount)
                .currency("INR")
                .status("PENDING")
                .build());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("keyId", razorpayProperties.getKeyId());
        result.put("orderId", rzpOrder.getId());
        result.put("amountInPaise", amountInPaise);
        result.put("amountInr", authoritativeAmount);
        result.put("currency", "INR");
        result.put("billingCycle", billingCycle);
        result.put("planCode", plan.getCode());
        result.put("planName", plan.getName());
        result.put("organizationId", organization.getId());
        result.put("organizationCode", organization.getOrganizationCode());
        result.put("loginUrl", "/erp/o/" + organization.getOrganizationCode() + "/login");

        return ResponseEntity.ok(ResponseWrapper.success(result));
    }

    @PostMapping("/checkout/verify")
    @Transactional
    public ResponseEntity<ResponseWrapper<Map<String, Object>>> verifyCheckout(
            @RequestBody Map<String, Object> body) {
        String orderId = body.get("orderId") != null ? String.valueOf(body.get("orderId")).trim() : null;
        String paymentId = body.get("paymentId") != null ? String.valueOf(body.get("paymentId")).trim() : null;
        String signature = body.get("signature") != null ? String.valueOf(body.get("signature")).trim() : null;

        if (orderId == null || orderId.isBlank() || paymentId == null || paymentId.isBlank() || signature == null || signature.isBlank()) {
            throw new BadRequestException("orderId, paymentId, and signature are required");
        }

        boolean validSignature = razorpayService.verifyPaymentSignature(orderId, paymentId, signature);
        if (!validSignature) {
            throw new BadRequestException("Invalid payment signature. Verification failed.");
        }

        Payment payment = paymentRepository.findByRazorpayOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment order not found: " + orderId));
        Subscription subscription = payment.getSubscription();
        Organization organization = payment.getOrganization();
        SubscriptionPlan plan = subscription.getPlan();

        // Idempotent guard
        if ("SUCCESS".equalsIgnoreCase(payment.getStatus()) && subscription.getStatus() == SubscriptionStatus.ACTIVE) {
            return ResponseEntity.ok(ResponseWrapper.success(buildActivatedResponse(organization, subscription, plan)));
        }

        LocalDateTime now = LocalDateTime.now();
        String cycle = subscription.getBillingCycle() != null ? subscription.getBillingCycle() : "MONTHLY";
        LocalDateTime periodEnd = ("ANNUAL".equalsIgnoreCase(cycle) || "ENTERPRISE".equalsIgnoreCase(plan.getCode()))
                ? now.plusYears(1)
                : now.plusMonths(1);

        payment.setRazorpayPaymentId(paymentId);
        payment.setProviderPaymentId(paymentId);
        payment.setRazorpaySignature(signature);
        payment.setStatus("SUCCESS");
        payment.setPaidAt(now);
        paymentRepository.save(payment);

        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setAccessMode(AccessMode.FULL);
        subscription.setCurrentPeriodStart(now);
        subscription.setCurrentPeriodEnd(periodEnd);
        subscription.setNextBillingDate(periodEnd);
        subscriptionRepository.save(subscription);

        organization.setStatus(OrganizationStatus.ACTIVE);
        organization.setAccessMode(AccessMode.FULL);
        organizationRepository.save(organization);

        for (Company comp : companyRepository.findByOrganization_Id(organization.getId())) {
            CompanySubscription compSub = companySubscriptionRepository
                    .findTopByCompany_IdOrderByCreatedAtDesc(comp.getId())
                    .orElseGet(() -> CompanySubscription.builder().company(comp).build());
            compSub.setPlan(plan);
            compSub.setStartAt(now);
            compSub.setEndAt(periodEnd);
            compSub.setStatus(CompanySubscriptionStatus.ACTIVE);
            companySubscriptionRepository.save(compSub);
        }

        return ResponseEntity.ok(ResponseWrapper.success(buildActivatedResponse(organization, subscription, plan)));
    }

    @PostMapping("/webhooks/payment")
    public ResponseEntity<Void> receivePaymentWebhook(
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String razorpaySignature,
            @RequestHeader(value = "X-Webhook-Signature", required = false) String genericSignature,
            @RequestBody String payload) {
        String signature = (razorpaySignature != null && !razorpaySignature.isBlank()) ? razorpaySignature : genericSignature;
        paymentWebhookService.process("razorpay", signature, payload);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/enterprise/inquiry")
    public ResponseEntity<ResponseWrapper<Map<String, Object>>> submitEnterpriseInquiry(
            @RequestBody Map<String, Object> body) {
        String fullName = body.get("fullName") != null ? String.valueOf(body.get("fullName")).trim() : "";
        String email = body.get("email") != null ? String.valueOf(body.get("email")).trim() : "";
        String companyName = body.get("companyName") != null ? String.valueOf(body.get("companyName")).trim() : "";

        if (fullName.isBlank() || email.isBlank() || companyName.isBlank()) {
            throw new BadRequestException("fullName, email, and companyName are required");
        }

        EnterpriseInquiry inquiry = enterpriseInquiryRepository.save(EnterpriseInquiry.builder()
                .fullName(fullName)
                .email(email)
                .phone(body.get("phone") != null ? String.valueOf(body.get("phone")).trim() : null)
                .companyName(companyName)
                .companiesCount(parseIntOrNull(body.get("companiesCount")))
                .usersCount(parseIntOrNull(body.get("usersCount")))
                .notes(body.get("notes") != null ? String.valueOf(body.get("notes")).trim() : null)
                .status("NEW")
                .build());

        return ResponseEntity.status(HttpStatus.CREATED).body(ResponseWrapper.success(Map.of(
                "id", inquiry.getId(),
                "status", inquiry.getStatus(),
                "message", "Enterprise inquiry submitted successfully. Our solutions team will contact you shortly."
        )));
    }

    private SubscriptionPlan resolvePlanByCodeOrAlias(String planCode) {
        String normalized = planCode.trim().toUpperCase();
        if ("TRIAL".equals(normalized)) {
            normalized = "30_DAY_FREE_TRIAL";
        }
        final String lookup = normalized;
        return subscriptionPlanRepository.findByCodeIgnoreCaseAndDeletedFalse(lookup)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription plan not found: " + planCode));
    }

    private Map<String, Object> buildActivatedResponse(Organization org, Subscription sub, SubscriptionPlan plan) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("status", sub.getStatus().name());
        res.put("organizationId", org.getId());
        res.put("organizationCode", org.getOrganizationCode());
        res.put("planCode", plan.getCode());
        res.put("billingCycle", sub.getBillingCycle());
        res.put("currentPeriodEnd", sub.getCurrentPeriodEnd());
        res.put("loginUrl", "/erp/o/" + org.getOrganizationCode() + "/login");
        return res;
    }

    private Map<String, Object> parseFeatureFlags(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            return objectMapper.convertValue(node, Map.class);
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private Integer parseIntOrNull(Object val) {
        if (val == null) return null;
        try {
            return Integer.parseInt(String.valueOf(val).trim());
        } catch (Exception e) {
            return null;
        }
    }
}
