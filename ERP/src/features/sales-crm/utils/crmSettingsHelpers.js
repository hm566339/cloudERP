export const DEFAULT_CRM_SETTINGS = {
  quotationValidityDays: 30,
  autoConvertOnApproval: true,
  defaultPipelineId: '',
  baseCurrency: 'INR',
  taxDisplayMode: 'EXCLUSIVE',
  maxSalesRepDiscountPct: 10,
  staleDealThresholdDays: 7,
  requireClosedLostReason: true,

  leadQualificationScoreThreshold: 50,
  hotLeadScoreThreshold: 75,
  slaFirstResponseHours: 4,
  followUpCadenceDays: 3,
  duplicateLeadHandling: 'MERGE_BY_CONTACT',

  autoAssignLeads: true,
  defaultLeadAssignmentMode: 'ROUND_ROBIN_POOL',
  defaultRoundRobinPoolId: '',
  autoCreateOpportunityOnConversion: true,
  autoScheduleStageFollowUpTasks: true,
  workingTimezone: 'Asia/Kolkata',
  businessHoursStart: '10:00',
  businessHoursEnd: '19:00',

  notifyAssigneeOnLeadOrTask: true,
  activityReminderMinutesBefore: 30,
};

export function normalizeCrmSettingsForm(s) {
  if (!s) return { ...DEFAULT_CRM_SETTINGS };
  return {
    quotationValidityDays: s.quotationValidityDays ?? s.defaultQuotationValidityDays ?? DEFAULT_CRM_SETTINGS.quotationValidityDays,
    autoConvertOnApproval: s.autoConvertOnApproval ?? s.autoConvertApprovedQuotationToSalesOrder ?? DEFAULT_CRM_SETTINGS.autoConvertOnApproval,
    defaultPipelineId: s.defaultPipelineId ?? s.defaultSalesPipelineId ?? '',
    baseCurrency: s.baseCurrency ?? s.defaultCurrency ?? DEFAULT_CRM_SETTINGS.baseCurrency,
    taxDisplayMode: s.taxDisplayMode ?? DEFAULT_CRM_SETTINGS.taxDisplayMode,
    maxSalesRepDiscountPct: s.maxSalesRepDiscountPct ?? DEFAULT_CRM_SETTINGS.maxSalesRepDiscountPct,
    staleDealThresholdDays: s.staleDealThresholdDays ?? DEFAULT_CRM_SETTINGS.staleDealThresholdDays,
    requireClosedLostReason: s.requireClosedLostReason ?? DEFAULT_CRM_SETTINGS.requireClosedLostReason,

    leadQualificationScoreThreshold: s.leadQualificationScoreThreshold ?? DEFAULT_CRM_SETTINGS.leadQualificationScoreThreshold,
    hotLeadScoreThreshold: s.hotLeadScoreThreshold ?? DEFAULT_CRM_SETTINGS.hotLeadScoreThreshold,
    slaFirstResponseHours: s.slaFirstResponseHours ?? s.firstTouchSlaHours ?? DEFAULT_CRM_SETTINGS.slaFirstResponseHours,
    followUpCadenceDays: s.followUpCadenceDays ?? DEFAULT_CRM_SETTINGS.followUpCadenceDays,
    duplicateLeadHandling: s.duplicateLeadHandling ?? DEFAULT_CRM_SETTINGS.duplicateLeadHandling,

    autoAssignLeads: s.autoAssignLeads ?? DEFAULT_CRM_SETTINGS.autoAssignLeads,
    defaultLeadAssignmentMode: s.defaultLeadAssignmentMode ?? DEFAULT_CRM_SETTINGS.defaultLeadAssignmentMode,
    defaultRoundRobinPoolId: s.defaultRoundRobinPoolId ?? '',
    autoCreateOpportunityOnConversion: s.autoCreateOpportunityOnConversion ?? DEFAULT_CRM_SETTINGS.autoCreateOpportunityOnConversion,
    autoScheduleStageFollowUpTasks: s.autoScheduleStageFollowUpTasks ?? DEFAULT_CRM_SETTINGS.autoScheduleStageFollowUpTasks,
    workingTimezone: s.workingTimezone ?? DEFAULT_CRM_SETTINGS.workingTimezone,
    businessHoursStart: (s.businessHoursStart || DEFAULT_CRM_SETTINGS.businessHoursStart).slice(0, 5),
    businessHoursEnd: (s.businessHoursEnd || DEFAULT_CRM_SETTINGS.businessHoursEnd).slice(0, 5),

    notifyAssigneeOnLeadOrTask: s.notifyAssigneeOnLeadOrTask ?? DEFAULT_CRM_SETTINGS.notifyAssigneeOnLeadOrTask,
    activityReminderMinutesBefore: s.activityReminderMinutesBefore ?? DEFAULT_CRM_SETTINGS.activityReminderMinutesBefore,
  };
}

export function validateCrmSettingsForm(formData) {
  if (!Number.isFinite(Number(formData.quotationValidityDays)) || Number(formData.quotationValidityDays) <= 0) {
    return 'Default Quotation Validity (Days) must be greater than 0.';
  }
  if (!Number.isFinite(Number(formData.staleDealThresholdDays)) || Number(formData.staleDealThresholdDays) <= 0) {
    return 'Stale Deal Threshold (Days) must be greater than 0.';
  }
  if (!Number.isFinite(Number(formData.slaFirstResponseHours)) || Number(formData.slaFirstResponseHours) <= 0) {
    return 'First Touch SLA Deadline (Hours) must be greater than 0.';
  }
  if (!Number.isFinite(Number(formData.followUpCadenceDays)) || Number(formData.followUpCadenceDays) <= 0) {
    return 'Follow-Up Cadence (Days) must be greater than 0.';
  }
  const qualScore = Number(formData.leadQualificationScoreThreshold);
  if (!Number.isFinite(qualScore) || qualScore < 0 || qualScore > 100) {
    return 'Lead Qualification Score Threshold must be between 0 and 100.';
  }
  const hotScore = Number(formData.hotLeadScoreThreshold);
  if (!Number.isFinite(hotScore) || hotScore < 0 || hotScore > 100) {
    return 'Hot Lead Score Threshold must be between 0 and 100.';
  }
  const maxDiscount = Number(formData.maxSalesRepDiscountPct);
  if (!Number.isFinite(maxDiscount) || maxDiscount < 0 || maxDiscount > 100) {
    return 'Max Sales Rep Discount Limit (%) must be between 0 and 100.';
  }
  const reminderMins = Number(formData.activityReminderMinutesBefore);
  if (!Number.isFinite(reminderMins) || reminderMins < 0) {
    return 'Activity Reminder Lead Time (Minutes) cannot be negative.';
  }
  if (!formData.baseCurrency || formData.baseCurrency.trim().length !== 3) {
    return 'Default Currency must be a valid 3-letter ISO code (e.g. INR, USD).';
  }
  return null;
}

export function buildCrmSettingsPayload(formData) {
  const start = formData.businessHoursStart || '10:00';
  const end = formData.businessHoursEnd || '19:00';
  return {
    ...formData,
    quotationValidityDays: Number(formData.quotationValidityDays),
    maxSalesRepDiscountPct: Number(formData.maxSalesRepDiscountPct),
    staleDealThresholdDays: Number(formData.staleDealThresholdDays),
    leadQualificationScoreThreshold: Number(formData.leadQualificationScoreThreshold),
    hotLeadScoreThreshold: Number(formData.hotLeadScoreThreshold),
    slaFirstResponseHours: Number(formData.slaFirstResponseHours),
    followUpCadenceDays: Number(formData.followUpCadenceDays),
    activityReminderMinutesBefore: Number(formData.activityReminderMinutesBefore),
    baseCurrency: (formData.baseCurrency || 'INR').trim().toUpperCase(),
    defaultPipelineId: formData.defaultPipelineId || null,
    defaultRoundRobinPoolId: formData.defaultRoundRobinPoolId || null,
    autoAssignLeads: formData.defaultLeadAssignmentMode === 'ROUND_ROBIN_POOL',
    businessHoursStart: start.length === 5 ? `${start}:00` : start,
    businessHoursEnd: end.length === 5 ? `${end}:00` : end,
  };
}
