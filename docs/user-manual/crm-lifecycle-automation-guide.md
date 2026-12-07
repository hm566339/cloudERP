# CRM Lifecycle & Automation Guide

A complete, client-ready user manual covering all **5 tabs** of the **CRM** bar in Mark2 ERP (`cloudERP` / `mark2.in`):

1. **Leads**
2. **Accounts**
3. **Contacts**
4. **Opportunities**
5. **Tasks & Activities**

---

## End-to-End CRM Lead-to-Revenue Flow Diagram

```mermaid
flowchart TD
    A["1. Lead Capture (Manual, CSV Import, Webhooks, Facebook, Instagram, IndiaMART, TradeIndia)"] --> B["Auto-Score (HOT >= 75, WARM >= 40, COLD < 40) & Round-Robin Pool Assignment"]
    B --> C["Leads Automations: First-Touch SLA Alert, Instant Call Task, Hot Lead Demo (>= 70), Channel Intake"]
    C --> D{"Lead Qualified (LEAD_QUALIFIED)?"}
    D -- "Yes" --> E["Auto-Create / Link 2. Account (B2B) & 3. Contact"]
    D -- "Convert Lead" --> F["LeadConvertModal: Create Account, Contact & 4. Opportunity"]
    F --> G["Opportunity Kickoff Activity & Qualification Call Task"]
    E --> H["4. Opportunities Pipeline (Kanban Stages + Stage History)"]
    G --> H
    H --> I["5. Tasks & Activities (Follow-Up Tasks, Calls, Meetings, Notes)"]
    H -- "Stage -> Proposal / Negotiation" --> J["High-Priority Proposal Follow-Up Task"]
    H -- "Close Deal: WON" --> K{"Deal Value > 100,000?"}
    K -- "Yes" --> L["Alert Sales Manager & Accountant (Ready for Invoicing & Onboarding)"]
    K -- "No" --> M["Notify Sales Manager (Deal Won)"]
    H -- "Close Deal: LOST" --> N["Record Lost Reason & Notes"]
```

---

## 1. Leads
**Screen Route:** CRM → **Leads** (`LeadsPage`, `LeadDetailsPage`, `LeadFormModal`, `LeadImportModal`, `LeadAssignModal`, `LeadConvertModal`)

### 1.1 English Flowchart (`flowchart TD`) & Walkthrough

```mermaid
flowchart TD
    A["Capture Lead (Form, CSV Import, or Channel Integration)"] --> B["Auto-Calculate Lead Score & Grade (HOT >= 75, WARM >= 40, COLD < 40)"]
    B --> C{"Owner Assigned?"}
    C -- "Blank & Round-Robin Pool Configured" --> D["Auto-Assign Next Rep via Round-Robin Pool"]
    C -- "Assigned Manually" --> E["Save Lead & Emit LEAD_CREATED / CRM_LEAD_CREATED"]
    D --> E
    E --> F["Run Instant Follow-Up, SLA Alert, Inbound Intake & Hot Lead (>= 70) Flows"]
    F --> G{"Status Updated to QUALIFIED?"}
    G -- "Yes (LEAD_QUALIFIED)" --> H["Auto-Create / Link CRM Account & Contact"]
    G -- "Click Convert" --> I["Convert Lead -> Account, Contact & Opportunity (CRM_LEAD_CONVERTED)"]
    G -- "Duplicate Found" --> J["Merge Duplicate Leads into Primary Lead"]
    G -- "Unqualified / Lost" --> K["Mark Lost / Disqualified with Reason"]
```

**Step-by-Step Flow Explanation:**
1. **Capture or Import Leads:** Create leads manually, bulk-upload `.csv` files (`LeadImportModal` — defaults imported leads to score `50` / `WARM` and requires a Name/Organization and Phone/Email), or ingest from **Facebook Lead Ads**, **Instagram**, **IndiaMART**, **TradeIndia**, or **Webhooks**.
2. **Auto-Scoring & Round-Robin Routing:** `CrmLeadServiceImpl` computes a lead score (`>= 75` = `HOT`, `>= 40` = `WARM`, `< 40` = `COLD`). If no owner is selected and a `defaultRoundRobinPoolId` is configured, the system assigns the next representative automatically.
3. **Qualify, Merge, or Convert:** Update lead status (`LEAD_QUALIFIED` triggers automatic Account & Contact creation/linking), merge duplicates (`LeadMergeRequest`), or convert directly via `LeadConvertModal` into an Account, Contact, and Opportunity.

### 1.2 User Input Fields When Creating / Importing / Converting

**Lead Creation & Edit Fields (`LeadCreateRequest` / `LeadUpdateRequest`)**

| Field | Required? | Input Type, Defaults & Rules |
| :--- | :--- | :--- |
| `firstName` | **Yes** | Text (`@NotBlank`). Optional `salutation` and `lastName`. |
| `email` / `phone` / `alternatePhone` | No | Contact details (CSV import requires at least `phone` or `email`). |
| `organizationName` / `designation` / `website` / `industry` / `companySize` / `annualRevenue` | No | Organization profile fields. |
| `gstin` / `pan` | No | Tax identifiers. |
| `addressLine1`, `addressLine2`, `city`, `state`, `stateCode`, `postalCode`, `country` | No | Address fields. |
| `leadSourceId` / `leadStatusId` / `ownerUserId` / `assignedTeamId` | No | Source, status, owner (auto-assigned via round-robin if omitted), and team. |
| `campaignId` / `utmSource` / `utmMedium` / `utmCampaign` / `utmContent` / `utmTerm` | No | Marketing attribution fields. |
| `tenantIntegrationId` / `externalLeadId` / `externalLeadUrl` / `rawInquiryText` | No | Integration ingestion metadata. |
| `inquiredProducts[]` / `tagIds[]` | No | Product interest rows (`productName` required, `productId`, `productCode`, `quantity`, `uom`, `estimatedBudget`, `specifications`). |

**Lead Conversion (`LeadConvertRequest`) & List Filters (`LeadFilterRequest`)**

| Field | Required? | Input Type, Defaults & Rules |
| :--- | :--- | :--- |
| `createAccount` / `accountName` | No | Boolean (default `true`) and Account name. |
| `createOpportunity` / `opportunityName` | No | Boolean (default `true`) and Opportunity name. |
| `pipelineId` / `stageId` / `dealValue` / `expectedCloseDate` | Conditional | Target pipeline, initial stage, deal value, and expected close date when creating an Opportunity. |
| **List Filters** | No | `search`, `statusId`, `stage`, `rating` (`HOT`/`WARM`/`COLD`), `ownerId`, `sourceId`, `scoreMin`/`scoreMax`, `isConverted`, `fromDate`/`toDate`. |

### 1.3 Business, Validation & Automation Rules
- **Built-In Leads Automations (`workflow-service`):**
  1. `CRM_LEAD_CREATED_ASSIGN_ALERT` (`LEAD_CREATED`): Notifies Sales Manager and assigned rep for first-touch SLA follow-up.
  2. `CRM_NEW_LEAD_INSTANT_FOLLOWUP` (`CRM_LEAD_CREATED`): Automatically schedules an immediate first-call task.
  3. `CRM_HOT_LEAD_PRIORITY_ALERT` (`CRM_LEAD_CREATED`): When lead score `>= 70`, schedules a priority discovery demo task and logs an automated Hot Lead activity.
  4. `CRM_INBOUND_CHANNEL_LEAD_INTAKE` (`CRM_LEAD_CREATED`): Logs an automated intake activity for leads captured via Facebook Lead Ads, Instagram, IndiaMART, TradeIndia, or Webhooks.
  5. `CRM_QUALIFIED_LEAD_TO_ACCOUNT_AND_CONTACT` (`LEAD_QUALIFIED`): Auto-creates or links a CRM Account and Contact (B2B vs. Individual routing) and notifies the assigned rep.
  6. *(Additional related flows)*: `CRM_LEAD_CONVERTED_KICKOFF` (`CRM_LEAD_CONVERTED`) and `CRM_INTEGRATION_SYNC_FAILURE_ALERT` (`CRM_INTEGRATION_SYNC_FAILED`).

---

## 2. Accounts
**Screen Route:** CRM → **Accounts** (`AccountsPage`, `AccountDetailsPage`, `AccountFormModal`)

### 2.1 English Flowchart (`flowchart TD`) & Walkthrough

```mermaid
flowchart TD
    A["Create CRM Account (Manual or Auto via LEAD_QUALIFIED / Lead Convert)"] --> B["Enter Account Name, Type, Business Type, Tier, GSTIN/PAN & Addresses"]
    B --> C["Save CRM Account"]
    C --> D["Link Contacts, Opportunities, Tasks & Activities"]
    D --> E["Track Parent-Child Account Hierarchy & Ownership"]
```

**Step-by-Step Flow Explanation:**
1. **Create or Auto-Create Account:** Accounts are created manually via `AccountFormModal` or automatically when a Lead is qualified (`LEAD_QUALIFIED`) or converted (`LeadConvertModal`).
2. **Manage Hierarchy & Addresses:** Configure `parentAccountId`, `accountType` (default `PROSPECT`), `businessType` (default `PVT_LTD`), `tier` (default `TIER_2`), GSTIN/PAN, and separate Billing & Shipping addresses.
3. **Link Pipeline Activity:** View all associated Contacts, Opportunities, Tasks, and Activities from `AccountDetailsPage`.

### 2.2 User Input Fields (`AccountCreateRequest` & `AddressRequest`)

| Field | Required? | Input Type, Defaults & Rules |
| :--- | :--- | :--- |
| `accountName` | **Yes** | Text (`@NotBlank`). |
| `accountType` | No | `AccountType` enum (default `PROSPECT`). |
| `businessType` / `tier` | No | `BusinessType` (default `PVT_LTD`), `AccountTier` (default `TIER_2`). |
| `parentAccountId` / `ownerUserId` | No | Parent Account UUID and owner user UUID. |
| `industry` / `gstin` / `pan` / `website` / `phone` / `email` / `annualRevenue` / `employeeCount` / `creditRating` | No | Company profile and financial metadata. |
| `billingAddress` / `shippingAddress` | No | `AddressRequest`: `addressLine1`, `city`, `state`, `stateCode`, `postalCode` (all `@NotBlank`), `addressLine2`, `country` (default `"India"`), `gstinForAddress`, `isDefault`. |

### 2.3 Business, Validation & Automation Rules
- **1 Accounts Automation (`CRM_QUALIFIED_LEAD_TO_ACCOUNT_AND_CONTACT`):** Triggered on `LEAD_QUALIFIED`, automatically creates or links a CRM Account (for B2B leads) and Contact, and notifies the assigned sales rep.

---

## 3. Contacts
**Screen Route:** CRM → **Contacts** (`ContactsPage`, `ContactFormModal`)

### 3.1 English Flowchart (`flowchart TD`) & Walkthrough

```mermaid
flowchart TD
    A["Create Contact (Manual or Auto via LEAD_QUALIFIED / Lead Convert)"] --> B["Enter First Name, Optional Account Link, Decision Role & Primary Flag"]
    B --> C["Save Contact (Default Role = EVALUATOR)"]
    C --> D["Link as Primary Contact on Opportunities & Log Calls/Meetings"]
```

**Step-by-Step Flow Explanation:**
1. **Create or Auto-Create Contact:** Add a Contact manually (`ContactFormModal`) or automatically via Lead Qualification (`LEAD_QUALIFIED`) / Lead Conversion.
2. **Set Decision Role & Primary Contact:** Link to a CRM `accountId`, set `decisionMakerRole` (defaults to `EVALUATOR`), and toggle `isPrimaryContact` if they are the main stakeholder.

### 3.2 User Input Fields (`ContactCreateRequest`)

| Field | Required? | Input Type, Defaults & Rules |
| :--- | :--- | :--- |
| `firstName` | **Yes** | Text (`@NotBlank`). Optional `salutation` and `lastName`. |
| `accountId` / `ownerUserId` | No | Linked CRM Account UUID and owner UUID. |
| `designation` / `departmentName` | No | Job title and department. |
| `email` / `phone` / `mobile` / `linkedinUrl` | No | Contact channels. |
| `isPrimaryContact` | No | Boolean (default `false`). |
| `decisionMakerRole` | No | `DecisionMakerRole` enum (default `EVALUATOR`). |

### 3.3 Business, Validation & Automation Rules
- **1 Contacts Automation (`CRM_QUALIFIED_LEAD_TO_ACCOUNT_AND_CONTACT`):** Triggered on `LEAD_QUALIFIED`, automatically creates or links the CRM Contact (for both B2B and Individual leads) and notifies the assigned rep.

---

## 4. Opportunities
**Screen Route:** CRM → **Opportunities** (`OpportunityFormModal`, `OpportunityDetailDrawer`)

### 4.1 English Flowchart (`flowchart TD`) & Walkthrough

```mermaid
flowchart TD
    A["Create Opportunity (Manual or via Lead Conversion)"] --> B["Select Pipeline, Initial Stage, Deal Value & Expected Close Date"]
    B --> C["Log Initial Stage History & Emit OPPORTUNITY_CREATED"]
    C --> D["Automation: Create Stage-Specific Follow-Up Task"]
    D --> E["Move Across Kanban Pipeline Stages (updateStage)"]
    E -- "Enters Proposal or Negotiation" --> F["Automation: Create High-Priority Proposal Follow-Up Task"]
    E -- "Close Deal: WON" --> G["Set wonAt & Emit OPPORTUNITY_WON"]
    G --> H{"Deal Value > 100,000?"}
    H -- "Yes" --> I["Alert Sales Manager & Accountant (Invoicing & Onboarding)"]
    H -- "No" --> J["Notify Sales Manager"]
    E -- "Close Deal: LOST" --> K["Set lostAt, lostReasonId & lostNotes (OPPORTUNITY_LOST)"]
```

**Step-by-Step Flow Explanation:**
1. **Create Deal:** Enter Opportunity Name, Pipeline, Account, Primary Contact, Deal Value, Currency (default `INR`), and Expected Close Date. If `currentStageId` is omitted, the first stage in the pipeline is selected and its `winProbabilityPct` is inherited.
2. **Progress Stages on Kanban:** Drag/move deals across stages (`updateStage`). Every stage change records `CrmOpportunityStageHistory` and triggers stage follow-up tasks.
3. **Close Won or Lost:** Closing a deal as `WON` records `wonAt` and fires `OPPORTUNITY_WON` (high-value deals `> 100,000` alert both Sales Manager and Accountant for billing/onboarding). Closing as `LOST` records `lostAt`, `lostReasonId`, and `lostNotes`.

### 4.2 User Input Fields (`OpportunityCreateRequest`, `OpportunityStageUpdateRequest`, `OpportunityCloseRequest`)

| Field | Required? | Input Type, Defaults & Rules |
| :--- | :--- | :--- |
| `opportunityName` | **Yes** | Text (`@NotBlank`). |
| `pipelineId` | **Yes** | Target Pipeline UUID (`@NotNull`). |
| `currentStageId` | No | Stage UUID within the pipeline (defaults to the first stage by `stageOrder`). |
| `accountId` / `primaryContactId` / `originLeadId` | No | Linked Account, Contact, and originating Lead UUIDs. |
| `dealValue` / `currency` | **Yes** | Decimal (`@NotNull`); `currency` defaults to `"INR"`. |
| `expectedCloseDate` | **Yes** | Date (`@NotNull`). |
| `probabilityPct` / `dealType` / `ownerUserId` / `assignedTeamId` | No | Probability defaults to stage's `winProbabilityPct`; `dealType` defaults to `NEW_BUSINESS`. |
| `items[]` | No | Line items: `productName` (`@NotBlank`), `productId`, `productCode`, `description`, `quantity`, `uom`, `unitPrice`, `discountPct`, `taxPct`. |
| `status` / `lostReasonId` / `lostNotes` / `winNotes` | On Close | `status` (`WON` or `LOST`, `@NotNull`) on `OpportunityCloseRequest`. |

### 4.3 Business, Validation & Automation Rules
- **4 Opportunities Automations (`workflow-service`):**
  1. `CRM_OPPORTUNITY_STAGE_FOLLOWUP` (`OPPORTUNITY_CREATED,OPPORTUNITY_STAGE_CHANGED`): Creates stage-specific follow-up tasks when an Opportunity is created or changes stage.
  2. `CRM_OPPORTUNITY_PROPOSAL_FOLLOWUP` (`CRM_OPPORTUNITY_STAGE_CHANGED`): Creates a high-priority follow-up task when an Opportunity enters **Proposal** or **Negotiation**.
  3. `CRM_OPPORTUNITY_WON_NOTIFY` (`OPPORTUNITY_WON`): Branches on `$trigger.amount > 100000` — high-value wins alert **Sales Manager & Accountant** (`SALES_MANAGER,ACCOUNTANT`); standard wins notify **Sales Manager**.
  4. `CRM_LEAD_CONVERTED_KICKOFF` (`CRM_LEAD_CONVERTED`): Logs a conversion kickoff note and creates a qualification call task when a Lead converts into an Opportunity.

---

## 5. Tasks & Activities
**Screen Route:** CRM → **Tasks & Activities** (`TasksPage`, `TaskFormModal`, `ActivityFormModal`, `TasksActivitiesHeader`)

### 5.1 English Flowchart (`flowchart TD`) & Walkthrough

```mermaid
flowchart TD
    A["Create Task or Log Activity (Manual or Automated by CRM Workflow)"] --> B["Link to Entity (Lead, Account, Contact, or Opportunity)"]
    B -- "Task Created" --> C["Save Task (Priority, Due Date, Assignee) & Emit CRM_TASK_CREATED"]
    C --> D["Automation: Notify Assignee & Sales Team"]
    D --> E["Complete Task -> Status = COMPLETED, Set completedAt & Emit CRM_TASK_COMPLETED"]
    B -- "Activity Logged" --> F["Save Activity (CALL, EMAIL, MEETING, NOTE) on Entity Timeline"]
```

**Step-by-Step Flow Explanation:**
1. **Create Tasks:** Schedule follow-up tasks linked to any Lead, Account, Contact, or Opportunity (`entityType` and `entityId` required), with task type (default `FOLLOW_UP`), priority (default `MEDIUM`), due date/time, reminder, and assignee.
2. **Log Activities:** Record timeline interactions (`CALL`, `EMAIL`, `MEETING`, `NOTE`) manually or automatically via CRM workflows (`isAutomated`).
3. **Complete Tasks:** Marking a task complete sets `status = COMPLETED`, timestamps `completedAt`, and emits `CRM_TASK_COMPLETED`.

### 5.2 User Input Fields (`TaskRequest` & `ActivityRequest`)

| Field | Required? | Input Type, Defaults & Rules |
| :--- | :--- | :--- |
| **Task: `title`** | **Yes** | Text (`@NotBlank`). |
| **Task: `entityType` & `entityId`** | **Yes** | Target entity type & UUID (required in `CrmTaskServiceImpl`). |
| **Task: `taskType` / `priority`** | No | `TaskType` (default `FOLLOW_UP`), `TaskPriority` (default `MEDIUM`). |
| **Task: `dueDate` / `dueTime` / `reminderAt` / `assignedToUserId` / `description`** | No | Scheduling and assignee fields (`dueInDays` / `dueOffset` also supported for automated tasks). |
| **Activity: `activityType` & `subject`** | **Yes** | `activityType` (e.g., `CALL`, `EMAIL`, `MEETING`, `NOTE`) and `subject` (`@NotBlank`). |
| **Activity: `description` / `notes` / `activityAt` / `isAutomated`** | No | Timeline notes and timestamp. |

### 5.3 Business, Validation & Automation Rules
- **1 Tasks & Activities Automation (`CRM_TASK_FOLLOWUP_ALERT`):** Triggered on `CRM_TASK_CREATED`, notifies the assignee and Sales team whenever a new CRM Action Task is created.
- **Task Completion Event:** Completing a task records `completedAt` and publishes `CRM_TASK_COMPLETED`.
