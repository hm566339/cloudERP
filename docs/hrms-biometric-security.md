# HRMS Biometric Security & Data Privacy

- **Zero Raw Biometric Images:** `employee_face_profiles` stores only AES-256-GCM encrypted numeric embeddings (`embedding_encrypted`) and `template_hash`; `employee_biometric_mappings` stores device-side `biometric_user_id` and `card_number`. Raw fingerprint or face images are never stored.
- **Consent & Immediate Revocation:**
  - `employee_face_profiles` tracks `consent_given`, `consent_timestamp`, `consent_withdrawn_at`, `revoked_by`, and `revocation_reason`.
  - Database trigger `trg_face_log_consent_guard` blocks inserting a `MATCHED` verification log if the employee has no active, consented, non-withdrawn face profile.
- **Sensitive PII Encryption:** `employees.pan_encrypted`, `employees.bank_account_encrypted`, `face_recognition_cameras.device_secret_encrypted`, and `biometric_devices.api_key_encrypted` are encrypted at rest via application-managed AES-256-GCM keys (never stored in DB source).
- **Access & Audit:** Identity/RBAC remain owned by `ERP_System`; sensitive mutations are recorded in `hrms_audit_logs`.
