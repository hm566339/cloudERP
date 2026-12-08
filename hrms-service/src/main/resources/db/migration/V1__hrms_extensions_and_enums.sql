-- ==============================================================================
-- V1: HRMS PostgreSQL 16 Extensions and Enums
-- Target DB: hrms_db (PostgreSQL 16)
-- ==============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TYPE employment_type_enum AS ENUM ('FULL_TIME', 'PART_TIME', 'CONTRACT', 'INTERN', 'CONSULTANT');
CREATE TYPE employee_status_enum AS ENUM ('ACTIVE', 'PROBATION', 'NOTICE_PERIOD', 'RESIGNED', 'TERMINATED', 'INACTIVE');
CREATE TYPE attendance_status_enum AS ENUM ('PRESENT', 'ABSENT', 'HALF_DAY', 'LATE', 'LEAVE', 'WEEKLY_OFF', 'HOLIDAY', 'WORK_FROM_HOME');
CREATE TYPE punch_type_enum AS ENUM ('IN', 'OUT', 'AUTO');
CREATE TYPE punch_source_enum AS ENUM ('FACE_CAMERA', 'BIOMETRIC', 'WEB_ESS', 'MOBILE_ESS', 'MANUAL');
CREATE TYPE face_verification_status_enum AS ENUM ('MATCHED', 'UNREGISTERED', 'SPOOF_REJECTED', 'LOW_QUALITY', 'DUPLICATE_IGNORED', 'CONSENT_WITHDRAWN', 'ERROR');
CREATE TYPE biometric_connection_mode_enum AS ENUM ('API_POLL', 'PUSH_WEBHOOK', 'SDK_BRIDGE', 'CSV_IMPORT');
CREATE TYPE device_status_enum AS ENUM ('ONLINE', 'OFFLINE', 'ERROR', 'MAINTENANCE');
CREATE TYPE approval_status_enum AS ENUM ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED');
CREATE TYPE holiday_type_enum AS ENUM ('NATIONAL', 'REGIONAL', 'COMPANY', 'OPTIONAL');
CREATE TYPE salary_component_type_enum AS ENUM ('EARNING', 'DEDUCTION', 'EMPLOYER_CONTRIBUTION');
CREATE TYPE statutory_rule_type_enum AS ENUM ('PF', 'ESI', 'PROFESSIONAL_TAX', 'TDS', 'LWF', 'GRATUITY');
CREATE TYPE payroll_run_type_enum AS ENUM ('REGULAR', 'OFF_CYCLE', 'BONUS', 'FNF_SETTLEMENT', 'ADJUSTMENT');
CREATE TYPE payroll_run_status_enum AS ENUM ('DRAFT', 'PROCESSING', 'PENDING_APPROVAL', 'APPROVED', 'PAID', 'CANCELLED');
CREATE TYPE payment_status_enum AS ENUM ('PENDING', 'PAID', 'ON_HOLD', 'FAILED');
CREATE TYPE outbox_status_enum AS ENUM ('PENDING', 'PROCESSING', 'PROCESSED', 'FAILED', 'DEAD_LETTER');
CREATE TYPE integration_sync_status_enum AS ENUM ('NOT_STARTED', 'PENDING', 'SYNCED', 'FAILED', 'REVERSED');
CREATE TYPE posting_type_enum AS ENUM ('ORIGINAL', 'REVERSAL', 'ADJUSTMENT');
CREATE TYPE leave_ledger_tx_type_enum AS ENUM ('ANNUAL_ALLOCATION', 'ACCRUAL', 'PENDING_RESERVE', 'PENDING_RELEASE', 'USAGE', 'CANCELLATION_REVERSAL', 'ADJUSTMENT', 'CARRY_FORWARD', 'ENCASHMENT');
