-- Global SystemAdmin CRM Defaults & Starter Automation Templates
CREATE TABLE IF NOT EXISTS system_crm_default_config (
    id uuid DEFAULT gen_random_uuid() NOT NULL PRIMARY KEY,
    config_key varchar(50) NOT NULL UNIQUE DEFAULT 'GLOBAL',
    sla_first_response_hours integer NOT NULL DEFAULT 4,
    quotation_validity_days integer NOT NULL DEFAULT 30,
    lead_qualification_score_threshold integer NOT NULL DEFAULT 50,
    base_currency varchar(3) NOT NULL DEFAULT 'INR',
    auto_assign_leads boolean NOT NULL DEFAULT true,
    auto_convert_on_approval boolean NOT NULL DEFAULT true,
    enable_deduplication boolean NOT NULL DEFAULT true,
    business_hours_start time DEFAULT '09:30:00',
    business_hours_end time DEFAULT '18:30:00',
    working_days varchar(50) DEFAULT 'MON,TUE,WED,THU,FRI,SAT',
    starter_templates_json text,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_by uuid
);

INSERT INTO system_crm_default_config (
    config_key,
    sla_first_response_hours,
    quotation_validity_days,
    lead_qualification_score_threshold,
    base_currency,
    auto_assign_leads,
    auto_convert_on_approval,
    enable_deduplication,
    business_hours_start,
    business_hours_end,
    working_days,
    starter_templates_json
)
VALUES (
    'GLOBAL',
    4,
    30,
    50,
    'INR',
    true,
    true,
    true,
    '09:30:00',
    '18:30:00',
    'MON,TUE,WED,THU,FRI,SAT',
    '[{"templateCode":"LEAD_CREATED_FOLLOWUP_TASK","name":"First-Touch Follow-Up Task on Lead Created","triggerEvent":"LEAD_CREATED","actionType":"CREATE_TASK","filterConditionsJson":"{}","actionPayloadJson":"{\"taskTitle\":\"First-Touch Follow-Up Call\",\"taskType\":\"CALL\",\"priority\":\"HIGH\",\"dueOffsetHours\":4}","description":"Automatically creates a first-touch follow-up call task when a new lead is created.","enabled":true},{"templateCode":"EXTERNAL_LEAD_INSTANT_ALERT","name":"Instant Notification on External Integration Lead","triggerEvent":"LEAD_CREATED","actionType":"SEND_NOTIFICATION","filterConditionsJson":"tenantIntegrationId != null","actionPayloadJson":"{\"title\":\"New External Lead Received\",\"channel\":\"COMPANY_CHAT\",\"priority\":\"HIGH\"}","description":"Sends an instant alert when a lead is ingested from Meta Lead Ads, IndiaMART, TradeIndia, or Webhooks.","enabled":true},{"templateCode":"LEAD_QUALIFIED_QUOTE_TASK","name":"Prepare Quotation on Lead Qualified","triggerEvent":"LEAD_STATUS_CHANGED","actionType":"CREATE_TASK","filterConditionsJson":"isQualified == true","actionPayloadJson":"{\"taskTitle\":\"Prepare & Send Commercial Quotation\",\"taskType\":\"PROPOSAL\",\"priority\":\"MEDIUM\",\"dueOffsetHours\":24}","description":"Creates a quotation preparation task as soon as a lead is marked Qualified.","enabled":false}]'
)
ON CONFLICT (config_key) DO NOTHING;
