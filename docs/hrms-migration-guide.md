# HRMS PostgreSQL 16 Migration Guide

## Migration Order (`docs/hrms-architecture/migrations/`)
1. `V1__hrms_extensions_and_enums.sql` — Enables `pgcrypto`, `btree_gist`, and creates 19 enums.
2. `V2__hrms_core_tables.sql` — Creates 51 tables in dependency order with `TIMESTAMPTZ`, `UNIQUE (company_id, id)`, and composite multi-tenant FKs.
3. `V3__hrms_constraints_and_exclusions.sql` — Adds `CHECK` constraints and `btree_gist` exclusion constraints (`hr_statutory_rule_key` immutable helper).
4. `V4__hrms_partial_unique_and_supporting_indexes.sql` — Creates partial unique indexes (`WHERE is_deleted = FALSE`), `NULLS NOT DISTINCT` biometric mapping index, and operational indexes.
5. `V5__hrms_triggers_and_functions.sql` — Installs `hr_set_updated_at()`, `hr_protect_finalized_payroll_run()`, `hr_protect_finalized_payroll_item()`, and `hr_block_withdrawn_face_verification()`.

## Execution Commands
```powershell
# Apply migrations sequentially via psql
Get-ChildItem "docs\hrms-architecture\migrations\V*.sql" | Sort-Object Name | ForEach-Object {
  psql -h localhost -p 5432 -U postgres -d hrms_db -v ON_ERROR_STOP=1 -f $_.FullName
}

# Run 24-case automated constraint & trigger test suite
psql -h localhost -p 5432 -U postgres -d hrms_db -v ON_ERROR_STOP=1 -f "docs\hrms-architecture\tests\hrms_pg16_test_suite.sql"

# Rollback (disposable/dev only)
psql -h localhost -p 5432 -U postgres -d hrms_db -v ON_ERROR_STOP=1 -f "docs\hrms-architecture\migrations\rollback\R1__drop_hrms_schema.sql"
```
