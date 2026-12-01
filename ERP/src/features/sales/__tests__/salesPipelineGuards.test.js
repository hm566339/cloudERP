import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

import {
  canApproveQuotationRole,
  canTransferQuotationToPiRole,
  evaluateQuotationPiTransferEligibility,
  evaluatePiToSalesOrderEligibility,
  evaluateSalesOrderToInvoiceEligibility,
  evaluateReceiptCreationEligibility,
} from '../utils/salesPipelineGuards.js';

describe('Sales Pipeline Role & Prerequisite Guards Test Suite', () => {
  it('1. Enforces Sales Manager / approver roles on Quotation approval', () => {
    assert.equal(canApproveQuotationRole({ roleName: 'sales_manager' }), true);
    assert.equal(canApproveQuotationRole({ roleName: 'finance_manager' }), true);
    assert.equal(
      canApproveQuotationRole({ roleName: 'sales_executive', currentUserId: 'u-mgr' }, { salesManagerId: 'u-mgr' }),
      true
    );
    assert.equal(canApproveQuotationRole({ roleName: 'cashier' }), false);
    assert.equal(canApproveQuotationRole({ roleName: 'viewer' }), false);
    assert.equal(canApproveQuotationRole({ roleName: 'sales_manager', isReadOnly: true }), false);
  });

  it('2. Restricts Quotation -> Proforma Invoice (PI) transfer by role and permission', () => {
    assert.equal(canTransferQuotationToPiRole({ roleName: 'sales_manager' }), true);
    assert.equal(canTransferQuotationToPiRole({ roleName: 'sales_executive' }), true);
    assert.equal(canTransferQuotationToPiRole({ roleName: 'accountant' }), true);
    assert.equal(canTransferQuotationToPiRole({ roleName: 'viewer' }), false);
    assert.equal(canTransferQuotationToPiRole({ roleName: 'auditor' }), false);
    assert.equal(canTransferQuotationToPiRole({ roleName: 'cashier' }), false);
    assert.equal(
      canTransferQuotationToPiRole({
        roleName: 'custom_user',
        hasPermission: (mod, act) => mod === 'PROFORMA_INVOICES' && act === 'TRANSFER_PI',
      }),
      true
    );
  });

  it('3. Blocks Quotation -> PI transfer when approval is pending, expired, or unauthorized', () => {
    const validQuote = {
      status: 'ACCEPTED',
      validUntil: '2099-12-31',
      salesManagerId: 'mgr-1',
      approvedBy: 'mgr-1',
    };
    assert.equal(evaluateQuotationPiTransferEligibility(validQuote, { roleName: 'sales_manager' }).allowed, true);

    assert.equal(evaluateQuotationPiTransferEligibility(validQuote, { roleName: 'viewer' }).code, 'UNAUTHORIZED_ROLE');

    assert.equal(
      evaluateQuotationPiTransferEligibility(
        { ...validQuote, approvedBy: null },
        { roleName: 'sales_manager' }
      ).code,
      'MANAGER_APPROVAL_REQUIRED'
    );

    assert.equal(
      evaluateQuotationPiTransferEligibility(
        { status: 'PENDING_APPROVAL', validUntil: '2099-12-31' },
        { roleName: 'sales_manager' }
      ).code,
      'PENDING_APPROVAL'
    );

    assert.equal(
      evaluateQuotationPiTransferEligibility(
        { status: 'ACCEPTED', validUntil: '2020-01-01' },
        { roleName: 'sales_manager' },
        new Date('2026-12-01')
      ).code,
      'EXPIRED'
    );
  });

  it('4. Blocks Sales Orders, Sales Invoices, and Receipt Vouchers when prerequisites fail', () => {
    const adminRbac = { isSuperAdmin: true, canCreate: () => true };

    assert.equal(
      evaluatePiToSalesOrderEligibility({ status: 'DRAFT' }, adminRbac).code,
      'INVALID_PI_STATUS'
    );
    assert.equal(
      evaluatePiToSalesOrderEligibility(
        { status: 'CONFIRMED', quotation: { status: 'REJECTED' } },
        adminRbac
      ).code,
      'UPSTREAM_QUOTATION_BLOCKED'
    );
    assert.equal(
      evaluatePiToSalesOrderEligibility({ status: 'CONFIRMED', quotation: { status: 'CONVERTED' } }, adminRbac).allowed,
      true
    );

    assert.equal(
      evaluateSalesOrderToInvoiceEligibility({ status: 'PENDING_APPROVAL' }, adminRbac).code,
      'INVALID_ORDER_STATUS'
    );
    assert.equal(
      evaluateSalesOrderToInvoiceEligibility(
        { status: 'CONFIRMED', source: { quotation: { status: 'CANCELLED' } } },
        adminRbac
      ).code,
      'UPSTREAM_QUOTATION_BLOCKED'
    );

    assert.equal(
      evaluateReceiptCreationEligibility({ status: 'DRAFT' }, 'PROFORMA_INVOICE', adminRbac).code,
      'INVALID_PI_STATUS'
    );
    assert.equal(
      evaluateReceiptCreationEligibility({ status: 'DRAFT' }, 'SALES_INVOICE', adminRbac).code,
      'INVALID_INVOICE_STATUS'
    );
    assert.equal(
      evaluateReceiptCreationEligibility({ status: 'POSTED' }, 'SALES_INVOICE', adminRbac).allowed,
      true
    );
  });
});
