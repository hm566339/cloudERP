import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const crmRoot = path.resolve('ERP/src/features/sales-crm');

test('ActivityFormModal supports Call Log duration chips, outcomes, performer, and next follow-up', () => {
  const src = fs.readFileSync(path.join(crmRoot, 'components/ActivityFormModal.jsx'), 'utf8');
  assert.match(src, /DURATION_CHIPS\s*=\s*\[2,\s*5,\s*10,\s*15,\s*30\]/);
  assert.match(src, /CALLBACK_REQUESTED/);
  assert.match(src, /NOT_INTERESTED/);
  assert.match(src, /performedByName/);
  assert.match(src, /nextFollowUpDate/);
  assert.match(src, /defaultEntityPhone/);
});

test('LeadsPage and LeadDetailsPage expose Log Call action wired to ActivityFormModal', () => {
  const leadsSrc = fs.readFileSync(path.join(crmRoot, 'pages/LeadsPage.jsx'), 'utf8');
  assert.match(leadsSrc, /key:\s*'log-call'/);
  assert.match(leadsSrc, /defaultActivityType="CALL"/);

  const detailSrc = fs.readFileSync(path.join(crmRoot, 'pages/LeadDetailsPage.jsx'), 'utf8');
  assert.match(detailSrc, /label:\s*'Log Call'/);
  assert.match(detailSrc, /onLogCall=/);
});

test('LeadActivitiesSection and ActivitiesPage display call duration, outcome, and employee name', () => {
  const sectionSrc = fs.readFileSync(
    path.join(crmRoot, 'components/detail/sections/LeadActivitiesSection.jsx'),
    'utf8'
  );
  assert.match(sectionSrc, /act\.performedByName\s*\|\|\s*act\.createdByName/);
  assert.match(sectionSrc, /act\.durationMinutes/);
  assert.match(sectionSrc, /act\.callOutcome\s*\|\|\s*act\.outcome/);

  const pageSrc = fs.readFileSync(path.join(crmRoot, 'pages/ActivitiesPage.jsx'), 'utf8');
  assert.match(pageSrc, /a\.performedByName\s*\|\|\s*a\.createdByName/);
  assert.match(pageSrc, /a\.durationMinutes/);
});
