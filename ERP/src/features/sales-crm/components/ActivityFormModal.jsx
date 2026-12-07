import React, { useState, useEffect, useMemo } from 'react';
import { Modal, FormField, Input, Select, Textarea, Button } from '../../../components/common';
import ComboBox from '../../../components/common/ComboBox';
import { Phone, Users, FileText, Mail, AlertCircle, Plus, Link2 } from 'lucide-react';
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

export default function ActivityFormModal({
  isOpen,
  onClose,
  companyId,
  defaultEntityType = null,
  defaultEntityId = '',
  defaultEntityLabel = '',
  entityType = null,
  entityId = '',
  entityLabel = '',
  onSuccess,
}) {
  const resolvedDefaultType = (defaultEntityType || entityType || '').toUpperCase();
  const resolvedDefaultId = defaultEntityId || entityId || '';
  const resolvedDefaultLabel = defaultEntityLabel || entityLabel || '';
  const isPrelinked = Boolean(resolvedDefaultType && resolvedDefaultId);

  const [relatedEntityType, setRelatedEntityType] = useState(resolvedDefaultType || 'LEAD');
  const [relatedEntityId, setRelatedEntityId] = useState(resolvedDefaultId || '');
  const [formData, setFormData] = useState({
    activityType: 'CALL',
    subject: '',
    description: '',
    outcome: 'CONNECTED',
    durationMinutes: 10,
  });

  const [errorMsg, setErrorMsg] = useState(null);
  const [logActivity, { isLoading }] = useLogCrmActivityMutation();

  useEffect(() => {
    if (isOpen) {
      setRelatedEntityType(resolvedDefaultType || 'LEAD');
      setRelatedEntityId(resolvedDefaultId || '');
      setFormData({
        activityType: 'CALL',
        subject: '',
        description: '',
        outcome: 'CONNECTED',
        durationMinutes: 10,
      });
      setErrorMsg(null);
    }
  }, [isOpen, resolvedDefaultType, resolvedDefaultId]);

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

    if (!formData.subject.trim()) {
      setErrorMsg('Activity subject is required.');
      return;
    }

    try {
      setErrorMsg(null);
      await logActivity({
        companyId,
        data: {
          entityType: targetEntityType,
          entityId: targetEntityId,
          relatedEntityType: targetEntityType,
          relatedEntityId: targetEntityId,
          activityType: formData.activityType,
          subject: formData.subject.trim(),
          description: formData.description.trim(),
          outcome: formData.outcome,
          durationMinutes: Number(formData.durationMinutes) || 0,
        },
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
                className={`p-2.5 rounded-lg border text-xs font-semibold flex flex-col items-center gap-1 transition-all ${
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
          <div className="grid grid-cols-2 gap-3">
            <FormField label="Call Outcome">
              <Select
                value={formData.outcome}
                onChange={(e) => setFormData({ ...formData, outcome: e.target.value })}
              >
                <option value="CONNECTED">Connected / Discussed</option>
                <option value="BUSY">Line Busy</option>
                <option value="NO_ANSWER">No Answer</option>
                <option value="LEFT_VOICEMAIL">Left Voicemail</option>
                <option value="WRONG_NUMBER">Wrong Number</option>
              </Select>
            </FormField>
            <FormField label="Duration (Minutes)">
              <Input
                type="number"
                min="1"
                value={formData.durationMinutes}
                onChange={(e) => setFormData({ ...formData, durationMinutes: e.target.value })}
              />
            </FormField>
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
