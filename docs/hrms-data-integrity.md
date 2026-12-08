# HRMS Data Integrity & Multi-Tenant Isolation

- **Composite Tenant Foreign Keys:** Every parent entity defines `UNIQUE (company_id, id)`. All child FKs reference `(company_id, parent_id) -> parent(company_id, id)` (`MATCH SIMPLE`), preventing cross-company data references at the database layer.
- **Partial Unique Indexes (`WHERE is_deleted = FALSE`):** Applied to `branches`, `departments`, `designations`, `shifts`, `employees(company_id, employee_code)` & `(company_id, LOWER(work_email))`, `attendance_records`, `face_recognition_cameras`, `biometric_devices`, `leave_policies`, `leave_types`, `salary_components`, `salary_structures`, `employee_loans`.
- **Single-Active Partial Indexes:** `employee_salaries(company_id, employee_id) WHERE is_current = TRUE AND is_deleted = FALSE`; `employee_face_profiles(company_id, employee_id) WHERE is_active = TRUE AND is_deleted = FALSE`.
- **PG16 `NULLS NOT DISTINCT`:** `employee_biometric_mappings(company_id, device_id, biometric_user_id) NULLS NOT DISTINCT WHERE is_deleted = FALSE`.
- **Exclusion Constraints (`btree_gist`):** Prevents overlapping date ranges on `employee_shifts` (primary), `employee_salaries`, `statutory_rule_configs`, and approved full-day `leave_applications`.
- **CHECK Constraints:** Enforces chronological employee dates, non-negative hours/amounts, `net_pay = GREATEST(0, gross_earnings - total_deductions)`, balanced accounting `total_debit = total_credit`, and valid loan/advance bounds.
