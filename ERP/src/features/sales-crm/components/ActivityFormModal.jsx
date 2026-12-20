import React, { useState, useEffect, useMemo } from 'react';
import { Modal, FormField, Input, Select, Textarea, Button } from '../../../components/common';
import ComboBox from '../../../components/common/ComboBox';
import { Phone, Users, FileText, Mail, AlertCircle, Plus, Link2, Clock, User, Calendar } from 'lucide-react';
import { useAppSelector } from '../../../app/hooks';
import {
  useLogCrmActivityMutation,
  useGetLeadsQuery,
  useGetCrmContactsQuery,
  useGetCrmOpportunitiesQuery,
} from '../../../api/sales-crm/crm.api';

const ENTITY_TYPE_OPTIONS = [
  { value: 'LEAD', label: 'Lead' },
  { value: 'CONTACT', label: 'Contact' },
  { value: 'OPPORTUNITY', label: 'Opportunity' },
];

const toArray = (res) => {
  if (Array.isArray(res)) return res;
  if (Array.isArray(res?.data)) return res.data;
  if (Array.isArray(res?.data?.content)) return res.data.content;
  if (Array.isArray(res?.content)) return res.content;
  return [];
};

const buildRecordOption = (type, item) => {
  if (!item?.id) return null;
  if (type === 'LEAD') {
    const label =
      item.fullName ||
      item.displayName ||
      [item.firstName, item.lastName].filter(Boolean).join(' ') ||
      item.companyName ||
      item.email ||
      'Unnamed Lead';
    const subLabel = [item.companyName, item.leadNumber, item.email].filter(Boolean).join(' • ');
    return { value: item.id, label, subLabel };
  }
  if (type === 'CONTACT') {
    const label =
      item.fullName ||
      item.displayName ||
      [item.firstName, item.lastName].filter(Boolean).join(' ') ||
      item.email ||
      'Unnamed Contact';
    const subLabel = [item.accountName, item.email, item.phone].filter(Boolean).join(' • ');
    return { value: item.id, label, subLabel };
  }
  if (type === 'OPPORTUNITY') {
    const label = item.opportunityName || item.title || item.name || 'Unnamed Opportunity';
    const subLabel = [item.accountName, item.stage, item.opportunityCode].filter(Boolean).join(' • ');
    return { value: item.id, label, subLabel };
  }
  return null;
};

const DURATION_CHIPS = [2, 5, 10, 15, 30];

export default function ActivityFormModal({
  isOpen,
  onClose,
  companyId,
  defaultEntityType = null,
  defaultEntityId = '',
  defaultEntityLabel = '',
  defaultEntityPhone = '',
  defaultActivityType = 'CALL',
  entityType = null,
  entityId = '',
  entityLabel = '',
  onSuccess,
}) {
  const authUser = useAppSelector((state) => state.auth?.user);
  const currentEmployeeName =
    authUser?.fullName || authUser?.name || authUser?.username || authUser?.email || 'Current Employee';
  const currentEmployeeId = authUser?.id || authUser?.userId || null;

  const resolvedDefaultType = (defaultEntityType || entityType || '').toUpperCase();
  const resolvedDefaultId = defaultEntityId || entityId || '';
  const resolvedDefaultLabel = defaultEntityLabel || entityLabel || '';
  const resolvedDefaultActivityType = (defaultActivityType || 'CALL').toUpperCase();
  const isPrelinked = Boolean(resolvedDefaultType && resolvedDefaultId);

  const [relatedEntityType, setRelatedEntityType] = useState(resolvedDefaultType || 'LEAD');
  const [relatedEntityId, setRelatedEntityId] = useState(resolvedDefaultId || '');
  const [scheduleFollowUp, setScheduleFollowUp] = useState(false);
  const [nextFollowUpDate, setNextFollowUpDate] = useState('');
  const [formData, setFormData] = useState({
    activityType: resolvedDefaultActivityType,
    subject: '',
    description: '',
    outcome: 'CONNECTED',
    durationMinutes: 5,
  });

  const [errorMsg, setErrorMsg] = useState(null);
  const [logActivity, { isLoading }] = useLogCrmActivityMutation();

  useEffect(() => {
    if (isOpen) {
      setRelatedEntityType(resolvedDefaultType || 'LEAD');
      setRelatedEntityId(resolvedDefaultId || '');
      setScheduleFollowUp(false);
      setNextFollowUpDate('');
      setFormData({
        activityType: resolvedDefaultActivityType,
        subject:
          resolvedDefaultActivityType === 'CALL' && resolvedDefaultLabel
            ? `Call with ${resolvedDefaultLabel}`
            : '',
        description: '',
        outcome: 'CONNECTED',
        durationMinutes: 5,
      });
      setErrorMsg(null);
    }
  }, [isOpen, resolvedDefaultType, resolvedDefaultId, resolvedDefaultActivityType, resolvedDefaultLabel]);

  const activeType = isPrelinked ? resolvedDefaultType : relatedEntityType;
  const needLookupForLabel = !isPrelinked || !resolvedDefaultLabel;

  const { data: leadsRes, isFetching: isFetchingLeads } = useGetLeadsQuery(
    { companyId, size: 100 },
    { skip: !isOpen || !companyId || !needLookupForLabel || activeType !== 'LEAD' }
  );

  const { data: contactsRes, isFetching: isFetchingContacts } = useGetCrmContactsQuery(
    { companyId, size: 100 },
    { skip: !isOpen || !companyId || !needLookupForLabel || activeType !== 'CONTACT' }
  );

  const { data: oppsRes, isFetching: isFetchingOpps } = useGetCrmOpportunitiesQuery(
    { companyId, size: 100 },
    { skip: !isOpen || !companyId || !needLookupForLabel || activeType !== 'OPPORTUNITY' }
  );

  const isFetchingRecords =
    (activeType === 'LEAD' && isFetchingLeads) ||
    (activeType === 'CONTACT' && isFetchingContacts) ||
    (activeType === 'OPPORTUNITY' && isFetchingOpps);

  const recordOptions = useMemo(() => {
    const raw =
      activeType === 'LEAD'
        ? toArray(leadsRes)
        : activeType === 'CONTACT'
        ? toArray(contactsRes)
        : activeType === 'OPPORTUNITY'
        ? toArray(oppsRes)
        : [];
    return raw.map((item) => buildRecordOption(activeType, item)).filter(Boolean);
  }, [activeType, leadsRes, contactsRes, oppsRes]);

  const prelinkedDisplayLabel = useMemo(() => {
    if (resolvedDefaultLabel) return resolvedDefaultLabel;
    const matched = recordOptions.find((o) => o.value === resolvedDefaultId);
    return matched?.label || 'Selected Record';
  }, [resolvedDefaultLabel, recordOptions, resolvedDefaultId]);

  const selectedEntityTypeLabel =
    ENTITY_TYPE_OPTIONS.find((opt) => opt.value === activeType)?.label || activeType;

  const handleSubmit = async (e) => {
    e.preventDefault();
    const targetEntityType = isPrelinked ? resolvedDefaultType : relatedEntityType;
    const targetEntityId = isPrelinked ? resolvedDefaultId : relatedEntityId;

    if (!targetEntityType || !targetEntityId) {
      setErrorMsg('Please select a related Lead, Contact, or Opportunity.');
      return;
    }

    const resolvedSubject =
      formData.subject.trim() ||
      (formData.activityType === 'CALL' ? `Outbound Call - ${formData.outcome}` : '');

    if (!resolvedSubject) {
      setErrorMsg('Activity subject is required.');
      return;
    }

    try {
      setErrorMsg(null);
      const payload = {
        entityType: targetEntityType,
        entityId: targetEntityId,
        relatedEntityType: targetEntityType,
        relatedEntityId: targetEntityId,
        activityType: formData.activityType,
        subject: resolvedSubject,
        description: formData.description.trim(),
        performedByUserId: currentEmployeeId || undefined,
        performedByName: currentEmployeeName,
      };
      if (formData.activityType === 'CALL') {
        payload.outcome = formData.outcome;
        payload.callOutcome = formData.outcome;
        payload.durationMinutes = Math.max(0, Number(formData.durationMinutes) || 0);
      }
      if (scheduleFollowUp && nextFollowUpDate) {
        payload.nextFollowUpDate =
          nextFollowUpDate.length === 16 ? `${nextFollowUpDate}:00` : nextFollowUpDate;
      }
      await logActivity({
        companyId,
        data: payload,
      }).unwrap();
      onSuccess?.();
      onClose();
    } catch (err) {
      setErrorMsg(err?.data?.message || err.message || 'Failed to log activity');
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Log Customer Activity"
      maxWidth="max-w-md"
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        {errorMsg && (
          <div className="p-3 bg-rose-50 dark:bg-rose-950/20 border border-rose-200 dark:border-rose-800 rounded-lg text-xs text-rose-700 dark:text-rose-400 flex items-center gap-2">
            <AlertCircle size={15} className="shrink-0" />
            <span>{errorMsg}</span>
          </div>
        )}

        <div className="grid grid-cols-4 gap-2">
          {[
            { id: 'CALL', label: 'Call', icon: Phone },
            { id: 'MEETING', label: 'Meeting', icon: Users },
            { id: 'EMAIL', label: 'Email', icon: Mail },
            { id: 'NOTE', label: 'Note', icon: FileText },
          ].map((type) => {
            const Icon = type.icon;
            const isSelected = formData.activityType === type.id;
            return (
              <button
                key={type.id}
                type="button"
                onClick={() => setFormData({ ...formData, activityType: type.id })}
                className={`p-2.5 rounded-lg border text-xs font-semibold flex flex-col items-center gap-1 transition-colors ${
                  isSelected
                    ? 'border-primary bg-primary/10 text-primary dark:text-primary-light'
                    : 'border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] text-zinc-600 dark:text-[#A0A6B5]'
                }`}
              >
                <Icon size={16} />
                <span>{type.label}</span>
              </button>
            );
          })}
        </div>

        {isPrelinked ? (
          <div className="flex items-center justify-between gap-2 px-3 py-2 rounded-lg bg-zinc-50 dark:bg-[#1C202B] border border-zinc-200 dark:border-[#2A2F3D]">
            <div className="flex items-center gap-2 min-w-0">
              <Link2 size={14} className="text-primary shrink-0" />
              <span className="text-[11px] font-medium text-zinc-500 dark:text-[#A0A6B5] shrink-0">
                Linked To:
              </span>
              <span className="px-1.5 py-0.5 rounded text-[10px] font-bold uppercase bg-primary/10 text-primary shrink-0">
                {resolvedDefaultType}
              </span>
              <span className="text-xs font-semibold text-zinc-900 dark:text-white truncate" title={prelinkedDisplayLabel}>
                {prelinkedDisplayLabel}
              </span>
            </div>
          </div>
        ) : (
          <div className="space-y-2">
            <FormField label="Related To" required>
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-2">
                <Select
                  aria-label="Related Entity Type"
                  value={relatedEntityType}
                  onChange={(e) => {
                    setRelatedEntityType(e.target.value);
                    setRelatedEntityId('');
                    setErrorMsg(null);
                  }}
                >
                  {ENTITY_TYPE_OPTIONS.map((opt) => (
                    <option key={opt.value} value={opt.value}>
                      {opt.label}
                    </option>
                  ))}
                </Select>
                <div className="sm:col-span-2">
                  <ComboBox
                    value={relatedEntityId}
                    onChange={(val) => {
                      setRelatedEntityId(val);
                      if (val) setErrorMsg(null);
                    }}
                    options={recordOptions}
                    required
                    placeholder={
                      isFetchingRecords
                        ? `Loading ${selectedEntityTypeLabel.toLowerCase()}s...`
                        : `Search ${selectedEntityTypeLabel.toLowerCase()} by name...`
                    }
                  />
                </div>
              </div>
            </FormField>
          </div>
        )}

        <FormField label="Subject" required>
          <Input
            type="text"
            required
            placeholder="e.g. Discovery call on warehouse requirements"
            value={formData.subject}
            onChange={(e) => setFormData({ ...formData, subject: e.target.value })}
          />
        </FormField>

        {formData.activityType === 'CALL' && (
          <div className="space-y-3 p-3 rounded-xl bg-zinc-50/80 dark:bg-[#1C202B] border border-zinc-200/80 dark:border-[#2A2F3D]">
            <div className="flex flex-wrap items-center justify-between gap-2 text-[11px] text-zinc-600 dark:text-[#A0A6B5]">
              <span className="inline-flex items-center gap-1.5 font-medium">
                <User size={12} className="text-primary" />
                Called By: <strong className="text-zinc-900 dark:text-white">{currentEmployeeName}</strong>
              </span>
              {defaultEntityPhone && (
                <span className="inline-flex items-center gap-1 font-mono text-zinc-700 dark:text-zinc-200">
                  <Phone size={11} className="text-emerald-600" />
                  {defaultEntityPhone}
                </span>
              )}
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <FormField label="Call Outcome">
                <Select
                  value={formData.outcome}
                  onChange={(e) => setFormData({ ...formData, outcome: e.target.value })}
                >
                  <option value="CONNECTED">Connected / Discussed</option>
                  <option value="NO_ANSWER">No Answer</option>
                  <option value="BUSY">Line Busy</option>
                  <option value="LEFT_VOICEMAIL">Left Voicemail</option>
                  <option value="CALLBACK_REQUESTED">Callback Requested</option>
                  <option value="NOT_INTERESTED">Not Interested</option>
                  <option value="WRONG_NUMBER">Wrong Number</option>
                </Select>
              </FormField>
              <FormField label="Call Duration (Minutes)">
                <Input
                  type="number"
                  min="0"
                  step="1"
                  value={formData.durationMinutes}
                  onChange={(e) => setFormData({ ...formData, durationMinutes: e.target.value })}
                />
              </FormField>
            </div>

            <div className="flex flex-wrap items-center gap-1.5">
              <span className="text-[11px] text-zinc-500 dark:text-[#A0A6B5] inline-flex items-center gap-1 mr-1">
                <Clock size={11} /> Quick duration:
              </span>
              {DURATION_CHIPS.map((mins) => (
                <button
                  key={mins}
                  type="button"
                  onClick={() => setFormData({ ...formData, durationMinutes: mins })}
                  className={`px-2 py-0.5 rounded-full text-[11px] font-semibold border transition-colors ${
                    Number(formData.durationMinutes) === mins
                      ? 'bg-primary text-white border-primary'
                      : 'bg-white dark:bg-[#161922] text-zinc-600 dark:text-[#A0A6B5] border-zinc-200 dark:border-[#2A2F3D] hover:border-primary/50'
                  }`}
                >
                  {mins} min
                </button>
              ))}
            </div>

            <div className="pt-1 border-t border-zinc-200/70 dark:border-[#2A2F3D] space-y-2">
              <label className="inline-flex items-center gap-2 text-xs font-medium text-zinc-700 dark:text-[#E6E8EE] cursor-pointer">
                <input
                  type="checkbox"
                  checked={scheduleFollowUp}
                  onChange={(e) => setScheduleFollowUp(e.target.checked)}
                  className="rounded border-zinc-300 text-primary focus:ring-primary"
                />
                <Calendar size={13} className="text-primary" />
                <span>Schedule Next Follow-up</span>
              </label>
              {scheduleFollowUp && (
                <Input
                  type="datetime-local"
                  value={nextFollowUpDate}
                  onChange={(e) => setNextFollowUpDate(e.target.value)}
                />
              )}
            </div>
          </div>
        )}

        <FormField label="Notes & Key Takeaways">
          <Textarea
            rows={3}
            placeholder="Summarize key points discussed, client pain points, or next scheduled steps..."
            value={formData.description}
            onChange={(e) => setFormData({ ...formData, description: e.target.value })}
          />
        </FormField>

        <div className="flex items-center justify-end gap-2 pt-3 border-t border-zinc-100 dark:border-[#2A2F3D]">
          <Button
            type="button"
            variant="secondary"
            size="sm"
            onClick={onClose}
          >
            Cancel
          </Button>
          <Button
            type="submit"
            variant="primary"
            size="sm"
            loading={isLoading}
            icon={Plus}
          >
            Log Activity
          </Button>
        </div>
      </form>
    </Modal>
  );
}
