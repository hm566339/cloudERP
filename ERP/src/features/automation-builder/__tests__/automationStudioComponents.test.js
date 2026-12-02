import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const studioDir = path.resolve(__dirname, '../components/studio');
const pagePath = path.resolve(__dirname, '../pages/AutomationListPage.jsx');
const emptyStatePath = path.resolve(__dirname, '../components/common/EmptyState.jsx');

describe('Automation Studio Component Refactor & Mark2 Theme Compliance Suite', () => {
  it('1. Exports standard status filter list and trigger icons cleanly', () => {
    const toolbarSrc = fs.readFileSync(path.join(studioDir, 'AutomationFilterToolbar.jsx'), 'utf8');
    assert.ok(
      toolbarSrc.includes("export const AUTOMATION_STATUS_FILTERS = ['ALL', 'ACTIVE', 'DRAFT', 'INACTIVE']"),
      'AutomationFilterToolbar must export standard status filters'
    );
    const cardSrc = fs.readFileSync(path.join(studioDir, 'WorkflowTemplateCard.jsx'), 'utf8');
    ['ERP_EVENT', 'WEBHOOK', 'SCHEDULE', 'MANUAL'].forEach((type) => {
      assert.ok(cardSrc.includes(`'${type}'`), `WorkflowTemplateCard must handle trigger type ${type}`);
    });
  });

  it('2. Uses shared Mark2 ERP theme tokens and removes off-theme indigo-600 accents', () => {
    const filesToCheck = [
      path.join(studioDir, 'AutomationStudioHeader.jsx'),
      path.join(studioDir, 'AutomationFilterToolbar.jsx'),
      path.join(studioDir, 'WorkflowTemplateCard.jsx'),
      path.join(studioDir, 'CreateWorkflowModal.jsx'),
      emptyStatePath,
      pagePath,
    ];

    filesToCheck.forEach((filePath) => {
      const src = fs.readFileSync(filePath, 'utf8');
      assert.equal(
        src.includes('indigo-600'),
        false,
        `${path.basename(filePath)} must not use off-theme indigo-600 accents`
      );
    });

    const headerSrc = fs.readFileSync(path.join(studioDir, 'AutomationStudioHeader.jsx'), 'utf8');
    assert.ok(headerSrc.includes('PageHeader'), 'AutomationStudioHeader must wrap shared PageHeader');
    assert.ok(headerSrc.includes('Button'), 'AutomationStudioHeader must use shared Button');
  });

  it('3. Enforces card 2-line title wrapping, min-w-[130px] folder selector, Delete Folder, and responsive grid', () => {
    const cardSrc = fs.readFileSync(path.join(studioDir, 'WorkflowTemplateCard.jsx'), 'utf8');
    assert.ok(cardSrc.includes('min-w-0'), 'Card must use min-w-0 to prevent horizontal overflow');
    assert.ok(cardSrc.includes('line-clamp-2'), 'Card title and description must use line-clamp-2');
    assert.ok(cardSrc.includes('leading-snug'), 'Card title must use leading-snug for clean 2-line wrapping');
    assert.ok(cardSrc.includes('shrink-0'), 'Status badges must use shrink-0 so they never clip');
    assert.ok(cardSrc.includes('leading-relaxed'), 'Description must use leading-relaxed to prevent bottom clipping');
    assert.ok(cardSrc.includes('min-w-[135px]'), 'Folder selector must have min-w-[135px] so folder names never clip to ".."');
    assert.equal(cardSrc.includes('max-w-[200px]'), false, 'Card title must not hardcode narrow max-w-[200px]');

    const folderSectionSrc = fs.readFileSync(path.join(studioDir, 'WorkflowFolderSection.jsx'), 'utf8');
    assert.ok(
      folderSectionSrc.includes('grid-cols-1 md:grid-cols-2 xl:grid-cols-3'),
      'WorkflowFolderSection must use responsive 1/2/3 column grid'
    );
    assert.ok(
      folderSectionSrc.includes('Delete Folder'),
      'WorkflowFolderSection must expose Delete Folder action for custom folders'
    );

    const pageSrc = fs.readFileSync(pagePath, 'utf8');
    assert.ok(
      pageSrc.includes('WorkflowFolderSection'),
      'AutomationListPage must render WorkflowFolderSection groups'
    );
    assert.ok(
      pageSrc.includes('activeCompanyId'),
      'AutomationListPage must scope workflow fetching by activeCompanyId on tenant switch'
    );
  });
});
