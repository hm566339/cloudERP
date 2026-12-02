import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

import {
  NODE_REGISTRY,
  getNodeMetadata,
  getNodesByCategory,
  getAllCategories,
} from '../registry/nodeRegistry.js';
import { NODE_CATEGORIES, NODE_TYPES } from '../constants/nodeTypes.js';

describe('Automation Node Registry Test Suite', () => {
  it('1. Verifies all required node types are registered', () => {
    const requiredTypes = [
      NODE_TYPES.TRIGGER_MANUAL,
      NODE_TYPES.TRIGGER_WEBHOOK,
      NODE_TYPES.TRIGGER_SCHEDULE,
      NODE_TYPES.TRIGGER_EVENT,
      NODE_TYPES.CONDITION_IF,
      NODE_TYPES.FLOW_DELAY,
      NODE_TYPES.TRANSFORM_SET,
      NODE_TYPES.HTTP_REQUEST,
      NODE_TYPES.COMMUNICATION_EMAIL,
      NODE_TYPES.ERP_CRM_LEAD,
      NODE_TYPES.ERP_INVENTORY_STOCK,
      NODE_TYPES.ERP_MANUFACTURING_ORDER,
      NODE_TYPES.ERP_APPROVAL_SUBMIT,
      NODE_TYPES.ERP_ACCOUNT_INVOICE_CREATE,
    ];

    requiredTypes.forEach((type) => {
      const meta = getNodeMetadata(type);
      assert.ok(meta, `Node type "${type}" must be registered in NODE_REGISTRY`);
      assert.equal(meta.type, type);
      assert.ok(meta.label, `Node "${type}" must have a human-readable label`);
      assert.ok(meta.category, `Node "${type}" must have a category`);
      assert.ok(meta.ports, `Node "${type}" must define ports`);
    });
  });

  it('2. Verifies trigger nodes have 0 incoming inputs and isTrigger=true', () => {
    const triggerTypes = [
      NODE_TYPES.TRIGGER_MANUAL,
      NODE_TYPES.TRIGGER_WEBHOOK,
      NODE_TYPES.TRIGGER_SCHEDULE,
      NODE_TYPES.TRIGGER_EVENT,
    ];

    triggerTypes.forEach((type) => {
      const meta = getNodeMetadata(type);
      assert.equal(meta.isTrigger, true, `${type} must have isTrigger=true`);
      assert.equal(meta.ports.inputs.length, 0, `${type} must have 0 input ports`);
      assert.ok(meta.ports.outputs.length >= 1, `${type} must have at least 1 output port`);
    });
  });

  it('3. Verifies If/Else condition node defines true and false output ports', () => {
    const ifNode = getNodeMetadata(NODE_TYPES.CONDITION_IF);
    assert.ok(ifNode);
    assert.equal(ifNode.ports.inputs.length, 1);
    assert.equal(ifNode.ports.outputs.length, 2);

    const portIds = ifNode.ports.outputs.map((p) => p.id);
    assert.ok(portIds.includes('true'), 'Condition node must have "true" port');
    assert.ok(portIds.includes('false'), 'Condition node must have "false" port');
  });

  it('4. Verifies category query helpers return expected nodes', () => {
    const categories = getAllCategories();
    assert.equal(categories.length, 5);

    const triggers = getNodesByCategory(NODE_CATEGORIES.TRIGGER);
    assert.equal(triggers.length, 4);

    const connectors = getNodesByCategory(NODE_CATEGORIES.CONNECTOR);
    assert.ok(connectors.length >= 2);

    const erpActions = getNodesByCategory(NODE_CATEGORIES.ERP);
    assert.ok(erpActions.length >= 3);
  });

  it('5. Verifies ERP Domain Event trigger exposes full Sales lifecycle event options', () => {
    const eventTrigger = getNodeMetadata(NODE_TYPES.TRIGGER_EVENT);
    const eventField = eventTrigger.schema.find((f) => f.name === 'eventType');
    const values = eventField.options.map((o) => o.value);

    [
      'QUOTATION_ACCEPTED',
      'PROFORMA_INVOICE_CONFIRMED',
      'SALES_ORDER_CREATED',
      'DELIVERY_CHALLAN_CONFIRMED',
      'SALES_INVOICE_GENERATED',
      'PAYMENT_RECEIVED',
    ].forEach((expected) => {
      assert.ok(values.includes(expected), `TRIGGER_EVENT options must include ${expected}`);
    });
  });

  it('6. Verifies ERP Domain Event trigger and Approval Submit expose Purchase & Expense options', () => {
    const eventTrigger = getNodeMetadata(NODE_TYPES.TRIGGER_EVENT);
    const eventField = eventTrigger.schema.find((f) => f.name === 'eventType');
    const eventValues = eventField.options.map((o) => o.value);

    [
      'PURCHASE_REQUISITION_CREATED',
      'PURCHASE_REQUISITION_SUBMITTED',
      'PURCHASE_ORDER_CREATED',
      'PURCHASE_ORDER_APPROVED',
      'GOODS_RECEIPT_POSTED',
      'AP_INVOICE_CREATED',
      'AP_INVOICE_POSTED',
      'AP_PAYMENT_POSTED',
      'EXPENSE_REQUEST_CREATED',
      'EXPENSE_REQUEST_SUBMITTED',
      'EXPENSE_REQUEST_APPROVED',
      'EXPENSE_REQUEST_REJECTED',
    ].forEach((expected) => {
      assert.ok(eventValues.includes(expected), `TRIGGER_EVENT options must include ${expected}`);
    });

    const approvalNode = getNodeMetadata(NODE_TYPES.ERP_APPROVAL_SUBMIT);
    const moduleField = approvalNode.schema.find((f) => f.name === 'moduleName');
    const docTypeField = approvalNode.schema.find((f) => f.name === 'documentType');
    const moduleValues = moduleField.options.map((o) => o.value);
    const docTypeValues = docTypeField.options.map((o) => o.value);

    ['PURCHASE', 'EXPENSES'].forEach((mod) => {
      assert.ok(moduleValues.includes(mod), `ERP_APPROVAL_SUBMIT moduleName must include ${mod}`);
    });

    [
      'PURCHASE_REQUISITION',
      'PURCHASE_ORDER',
      'GOODS_RECEIPT',
      'AP_INVOICE',
      'EXPENSE_REQUEST',
    ].forEach((docType) => {
      assert.ok(docTypeValues.includes(docType), `ERP_APPROVAL_SUBMIT documentType must include ${docType}`);
    });
  });
});
