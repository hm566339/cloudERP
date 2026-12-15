package com.erp.auth_service.config;

import com.erp.auth_service.model.Feature;
import com.erp.auth_service.repository.FeatureRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Order(3)
@RequiredArgsConstructor
@Slf4j
public class FeatureBootstrap implements CommandLineRunner {

        private final FeatureRepository featureRepository;
        private final com.erp.auth_service.repository.FeaturePermissionRepository featurePermissionRepository;

        private static final List<String> DEFAULT_ACTIONS = List.of("READ", "WRITE", "DELETE");

        private record FeatureDefinition(String code, String name, String moduleName, String description,
                        List<String> actions) {
                FeatureDefinition(String code, String name, String moduleName, String description) {
                        this(code, name, moduleName, description, DEFAULT_ACTIONS);
                }
        }

        private static final List<FeatureDefinition> DEFAULT_FEATURES = List.of(
                        new FeatureDefinition("DASHBOARD", "Dashboard Access", "CORE",
                                        "Access to operational and executive dashboard analytics"),
                        new FeatureDefinition("PROFILE", "User Profile", "CORE",
                                        "Access to view and update user profile information"),
                        new FeatureDefinition("PAYMENTS", "Payment Operations", "ACCOUNT",
                                        "Access to payment creation, disbursement, and settlement"),
                        new FeatureDefinition("REPORTS", "System Reports", "ACCOUNT",
                                        "Access to financial, operational, and inventory reports",
                                        List.of("READ", "WRITE", "DELETE", "EXPORT")),
                        new FeatureDefinition("HSN_SAC", "HSN/SAC Master", "ACCOUNT",
                                        "Access to manage HSN and SAC tax codes",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "EXPORT")),
                        new FeatureDefinition("USER_MANAGEMENT", "User Administration", "SSO",
                                        "Access to manage users, permissions, and company roles"),
                        new FeatureDefinition("ORGANIZATION", "Organization Management", "CORE",
                                        "Access to view and manage organization settings and appearance",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE")),
                        new FeatureDefinition("ORGANIZATION_APPEARANCE", "Organization Appearance", "CORE",
                                        "Access to view and manage organization appearance and branding settings",
                                        List.of("READ", "WRITE", "UPDATE")),
                        new FeatureDefinition("PERMISSION", "Permission Management", "SSO",
                                        "Access to permission and action catalog",
                                        List.of("READ", "WRITE", "DELETE")),
                        new FeatureDefinition("ORGANIZATION_PERMISSIONS", "Organization Permission Catalog", "SSO",
                                        "Access to view and manage organization permission catalog and matrix",
                                        List.of("READ", "WRITE")),
                        new FeatureDefinition("ORGANIZATION_ROLE_TEMPLATES", "Organization Role Templates", "SSO",
                                        "Access to manage organization role templates and company role mapping",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE")),
                        new FeatureDefinition("ORGANIZATION_MEMBERS", "Organization Members", "SSO",
                                        "Access to manage organization members and invitations",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE")),
                        new FeatureDefinition("NOTIFICATIONS", "Notification Services", "CORE",
                                        "Access to receive and manage system alerts and emails"),
                        new FeatureDefinition("WORKFLOW_DEFINITIONS", "Workflow Definitions", "WORKFLOW",
                                        "Access to create, configure, activate, and manage workflow definitions",
                                        List.of("READ", "CREATE", "UPDATE", "WRITE", "DELETE", "ACTIVATE",
                                                        "DEACTIVATE")),
                        new FeatureDefinition("WORKFLOW_TRANSACTIONS", "Workflow Transactions", "WORKFLOW",
                                        "Access to view, initiate, and manage workflow transactions",
                                        List.of("READ", "CREATE", "UPDATE", "WRITE", "DELETE", "CANCEL")),
                        new FeatureDefinition("WORKFLOW_TASKS", "Workflow Tasks", "WORKFLOW",
                                        "Access to approve, reject, return, delegate, and manage workflow tasks",
                                        List.of("READ", "WRITE", "APPROVE", "REJECT", "RETURN", "DELEGATE")),
                        new FeatureDefinition("WORKFLOW_NOTIFICATIONS", "Workflow Notifications", "WORKFLOW",
                                        "Access to workflow notification services",
                                        List.of("READ", "WRITE", "UPDATE")),
                        new FeatureDefinition("WORKFLOW_ATTACHMENTS", "Workflow Attachments", "WORKFLOW",
                                        "Access to workflow attachments",
                                        List.of("READ", "CREATE", "WRITE", "DELETE")),
                        new FeatureDefinition("WORKFLOW_CALLBACKS", "Workflow Callbacks", "WORKFLOW",
                                        "Access to workflow callback logs and retry operations",
                                        List.of("READ", "WRITE", "UPDATE")),
                        new FeatureDefinition("WORKFLOW_DOCUMENT_FLOWS", "Workflow Document Flows", "WORKFLOW",
                                        "Access to workflow document flows and configurations",
                                        List.of("READ", "CREATE", "UPDATE", "WRITE", "DELETE")),
                        // ── Manufacturing Features ──────────────────────────────────────────────
                        new FeatureDefinition("MANUFACTURING", "Manufacturing Module", "MANUFACTURING",
                                        "Access to the Manufacturing module — production orders, BOMs, and operations",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "SUBMIT", "APPROVE",
                                                        "REJECT", "RELEASE", "COMPLETE", "CONSUME", "RESERVE",
                                                        "CANCEL")),
                        new FeatureDefinition("MFG_BOM", "Bill of Materials", "MANUFACTURING",
                                        "Access to create, view, edit, submit and manage Bills of Materials",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "SUBMIT", "APPROVE",
                                                        "REJECT")),
                        new FeatureDefinition("MFG_PRODUCTION", "Production Orders", "MANUFACTURING",
                                        "Access to create, submit, approve, reject, release and manage Production Orders",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "SUBMIT", "APPROVE",
                                                        "REJECT", "RELEASE", "CANCEL")),
                        new FeatureDefinition("MFG_OPERATIONS", "Production Operations", "MANUFACTURING",
                                        "Access to record material consumption, production completion and scrap",
                                        List.of("READ", "CREATE", "WRITE", "COMPLETE", "CONSUME", "RESERVE",
                                                        "CANCEL")),
                        new FeatureDefinition("MFG_BATCHES", "Batches & Quality", "MANUFACTURING",
                                        "Access to view and manage manufacturing batches and quality checks",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE")),
                        new FeatureDefinition("MFG_WORK_CENTERS", "Work Centers", "MANUFACTURING",
                                        "Access to view and manage manufacturing work centers",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE")),
                        new FeatureDefinition("MFG_JOB_CARDS", "Job Cards", "MANUFACTURING",
                                        "Access to view and manage shop floor job cards",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE")),
                        new FeatureDefinition("MFG_WIP", "WIP Tracking", "MANUFACTURING",
                                        "Access to view work-in-progress tracking and production costs",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE")),
                        // ── CRM Features ──────────────────────────────────────────────────────────
                        new FeatureDefinition("CRM", "CRM Module", "CRM",
                                        "Access to the Customer Relationship Management module",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "MANAGE")),
                        new FeatureDefinition("CRM_LEADS", "CRM Leads", "CRM",
                                        "Access to lead management, qualification, assignment, conversion and import",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "ASSIGN", "MERGE", "CONVERT", "IMPORT", "EXPORT")),
                        new FeatureDefinition("CRM_ACCOUNTS", "CRM Accounts & Contacts", "CRM",
                                        "Access to corporate accounts, contacts, and ERP customer onboarding",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "ONBOARD", "EXPORT")),
                        new FeatureDefinition("CRM_OPPORTUNITIES", "CRM Deals & Pipelines", "CRM",
                                        "Access to sales pipelines, kanban board, stage progression, and deals",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "CLOSE", "EXPORT")),
                        new FeatureDefinition("CRM_QUOTATIONS", "CRM Quotations", "CRM",
                                        "Access to commercial quotations, GST calculation, approvals, and order conversion",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "SUBMIT_APPROVAL", "APPROVE", "CONVERT_ORDER", "EXPORT")),
                        new FeatureDefinition("CRM_ACTIVITIES", "CRM Activities & Tasks", "CRM",
                                        "Access to customer interaction timeline, schedule follow-ups, and tasks",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "COMPLETE")),
                        new FeatureDefinition("CRM_COMMUNICATION", "CRM Omnichannel Communication", "CRM",
                                        "Access to WhatsApp, SMS, Email threads, and telephony CDRs",
                                        List.of("READ", "CREATE", "WRITE", "SEND")),
                        new FeatureDefinition("COMMUNICATION_CHAT", "Internal Company Chat & Quotation Requests", "CORE",
                                        "Access to internal company chat channels, quotation requests, and real-time STOMP messaging",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "SEND")),
                        new FeatureDefinition("CRM_INTEGRATIONS", "CRM Integrations & Ingestion", "CRM",
                                        "Access to marketplace connectors, inbound webhooks, and manual sync",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "EXECUTE")),
                        new FeatureDefinition("CRM_AUTOMATION", "CRM Automation Engine", "CRM",
                                        "Access to rule-based automation triggers, actions, and round-robin pools",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "MANAGE", "EXECUTE")),
                        new FeatureDefinition("CRM_CAMPAIGNS", "CRM Campaigns & Marketing Attribution", "CRM",
                                        "Access to marketing campaigns, spend tracking, ROI, and multi-touch attribution",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "EXPORT")),
                        new FeatureDefinition("CRM_SETTINGS", "CRM Settings & Master Data", "CRM",
                                        "Access to tenant CRM operations, custom fields, lead statuses, sources, and tags",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "MANAGE")),
                        // ── HR & Payroll Features ─────────────────────────────────────────────────
                        new FeatureDefinition("HR", "HR & Payroll Module", "HR",
                                        "Access to the Human Resources & Payroll module",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "MANAGE")),
                        new FeatureDefinition("HR_ORG", "HR Organization & Shifts", "HR",
                                        "Access to branches, departments, designations, shifts, and HR company settings",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE")),
                        new FeatureDefinition("EMPLOYEES", "Employee Directory & Profiles", "HR",
                                        "Access to employee records, personal profiles, contacts, documents, and history",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE")),
                        new FeatureDefinition("ATTENDANCE", "Attendance & Corrections", "HR",
                                        "Access to daily attendance records, punch logs, and attendance corrections",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "SUBMIT_APPROVAL", "APPROVE")),
                        new FeatureDefinition("FACE_BIOMETRIC", "Face Recognition & Biometrics", "HR",
                                        "Access to face cameras, consent-managed face profiles, and biometric devices/logs",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE")),
                        new FeatureDefinition("LEAVE", "Leave Management", "HR",
                                        "Access to leave policies, types, balances, ledger entries, and applications",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "SUBMIT_APPROVAL", "APPROVE")),
                        new FeatureDefinition("HOLIDAYS", "Holiday Calendar", "HR",
                                        "Access to company and branch holiday calendars",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE")),
                        new FeatureDefinition("PAYROLL", "Payroll & Statutory", "HR",
                                        "Access to statutory rules, salary structures, payroll runs, items, and GL postings",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "SUBMIT_APPROVAL", "APPROVE", "POST", "REVERSE")),
                        new FeatureDefinition("FNF_SETTLEMENTS", "F&F Settlements", "HR",
                                        "Access to full and final employee exit settlements",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "APPROVE")),
                        new FeatureDefinition("PAYSLIPS", "Payslips", "HR",
                                        "Access to employee payslips",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE")),
                        new FeatureDefinition("ESS", "Employee Self-Service & Requests", "HR",
                                        "Access to HR announcements and employee self-service requests",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE", "SUBMIT_APPROVAL", "APPROVE")),
                        new FeatureDefinition("WORKFORCE", "Workforce Allocations", "HR",
                                        "Access to manufacturing order and operation workforce allocations",
                                        List.of("READ", "CREATE", "WRITE", "UPDATE", "DELETE")),
                        new FeatureDefinition("HR_REPORTS", "HR & Payroll Reports", "HR",
                                        "Access to HR, attendance, leave, and payroll reports",
                                        List.of("READ", "EXPORT")),
                        new FeatureDefinition("HR_AUDIT_LOGS", "HR Audit Logs", "HR",
                                        "Access to view HRMS audit trails",
                                        List.of("READ")));

        @Override
        public void run(String... args) {
                log.info("Starting FBAC Feature and Action-Level Permissions Bootstrap...");

                for (FeatureDefinition def : DEFAULT_FEATURES) {
                        Feature feature = featureRepository.findByCodeIgnoreCase(def.code())
                                        .map(existing -> {
                                                if ("CORE".equalsIgnoreCase(def.moduleName())
                                                                && !"CORE".equalsIgnoreCase(existing.getModuleName())) {
                                                        existing.setModuleName("CORE");
                                                        return featureRepository.save(existing);
                                                }
                                                return existing;
                                        })
                                        .orElseGet(() -> {
                                                Feature newFeature = Feature.builder()
                                                                .code(def.code().toUpperCase())
                                                                .name(def.name())
                                                                .moduleName(def.moduleName().toUpperCase())
                                                                .description(def.description())
                                                                .active(true)
                                                                .build();
                                                Feature saved = featureRepository.save(newFeature);
                                                log.info("Registered FBAC Feature: code={}, module={}", def.code(),
                                                                def.moduleName());
                                                return saved;
                                        });

                        List<String> actions = def.actions() != null && !def.actions().isEmpty() ? def.actions()
                                        : DEFAULT_ACTIONS;
                        for (String action : actions) {
                                String permissionCode = feature.getCode() + ":" + action;
                                featurePermissionRepository.findByPermissionCodeIgnoreCase(permissionCode)
                                                .ifPresentOrElse(
                                                                existing -> log.debug(
                                                                                "Feature permission [{}] already exists.",
                                                                                permissionCode),
                                                                () -> {
                                                                        com.erp.auth_service.model.FeaturePermission fp = com.erp.auth_service.model.FeaturePermission
                                                                                        .builder()
                                                                                        .feature(feature)
                                                                                        .action(action)
                                                                                        .permissionCode(permissionCode)
                                                                                        .description(action
                                                                                                        + " access for feature "
                                                                                                        + feature.getName())
                                                                                        .active(true)
                                                                                        .build();
                                                                        featurePermissionRepository.save(fp);
                                                                        log.info("Registered Feature Permission: {}",
                                                                                        permissionCode);
                                                                });
                        }
                }

                log.info("FBAC Feature Catalog and Action Permissions bootstrap completed successfully.");
        }
}
