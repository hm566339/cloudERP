import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

import { CHAT_RETURN_STORAGE_KEY } from '../hooks/useChatNavigation.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

describe('Company Chat Navigation & Toggle Back Suite', () => {
  it('1. CHAT_RETURN_STORAGE_KEY is configured with constant string', () => {
    assert.equal(CHAT_RETURN_STORAGE_KEY, 'mark2:last-non-chat-url');
  });

  it('2. CompanyLayout header utilizes useChatNavigation toggleChat button with active styling', () => {
    const layoutPath = path.resolve(__dirname, '../../../layouts/CompanyLayout.jsx');
    const content = fs.readFileSync(layoutPath, 'utf-8');

    assert.ok(
      content.includes("import { useChatNavigation } from '../features/chat/hooks/useChatNavigation'"),
      'CompanyLayout must import useChatNavigation'
    );
    assert.ok(
      content.includes('useChatNavigation(companyId)'),
      'CompanyLayout must initialize useChatNavigation with companyId'
    );
    assert.ok(
      content.includes('onClick={toggleChat}'),
      'CompanyLayout chat icon button must invoke toggleChat onClick'
    );
    assert.ok(
      content.includes('isChatActive'),
      'CompanyLayout chat icon button must condition styles on isChatActive'
    );
  });

  it('3. OwnerTopHeader header utilizes useChatNavigation toggleChat button with active styling', () => {
    const headerPath = path.resolve(__dirname, '../../../layouts/OwnerTopHeader.jsx');
    const content = fs.readFileSync(headerPath, 'utf-8');

    assert.ok(
      content.includes("import { useChatNavigation } from '../features/chat/hooks/useChatNavigation'"),
      'OwnerTopHeader must import useChatNavigation'
    );
    assert.ok(
      content.includes('useChatNavigation(activeCompanyId)'),
      'OwnerTopHeader must initialize useChatNavigation with activeCompanyId'
    );
    assert.ok(
      content.includes('onClick={toggleChat}'),
      'OwnerTopHeader chat icon button must invoke toggleChat onClick'
    );
  });

  it('4. AccountantLayout header utilizes useChatNavigation toggleChat button', () => {
    const headerPath = path.resolve(__dirname, '../../../layouts/AccountantLayout.jsx');
    const content = fs.readFileSync(headerPath, 'utf-8');

    assert.ok(
      content.includes("import { useChatNavigation } from '../features/chat/hooks/useChatNavigation'"),
      'AccountantLayout must import useChatNavigation'
    );
    assert.ok(
      content.includes('useChatNavigation(companyId)'),
      'AccountantLayout must initialize useChatNavigation with companyId'
    );
    assert.ok(
      content.includes('onClick={toggleChat}'),
      'AccountantLayout chat icon button must invoke toggleChat onClick'
    );
  });

  it('5. ChannelSidebar provides mobile back button when onBack prop is supplied', () => {
    const sidebarPath = path.resolve(__dirname, '../components/ChannelSidebar.jsx');
    const content = fs.readFileSync(sidebarPath, 'utf-8');

    assert.ok(content.includes('onBack'), 'ChannelSidebar must accept onBack prop');
    assert.ok(
      content.includes('onClick={onBack}'),
      'ChannelSidebar must trigger onBack on mobile back button'
    );
  });

  it('6. ChatPage wires useChatNavigation toggleChat to ChannelSidebar onBack prop', () => {
    const pagePath = path.resolve(__dirname, '../pages/ChatPage.jsx');
    const content = fs.readFileSync(pagePath, 'utf-8');

    assert.ok(
      content.includes("import { useChatNavigation } from '../hooks/useChatNavigation'"),
      'ChatPage must import useChatNavigation'
    );
    assert.ok(
      content.includes('useChatNavigation(currentCompanyId)'),
      'ChatPage must initialize useChatNavigation with currentCompanyId'
    );
    assert.ok(
      content.includes('onBack={toggleChat}'),
      'ChatPage must pass toggleChat to ChannelSidebar onBack'
    );
  });
});
