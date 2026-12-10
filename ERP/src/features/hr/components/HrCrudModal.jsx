import React, { useState, useEffect } from 'react';
import { MapPin } from 'lucide-react';
import { Modal, FormField, Input, Select, Button } from '../../../components/common';

export function extractHrApiError(err, fallback = 'Operation failed.') {
  if (!err) return fallback;
  const data = err?.data || err?.response?.data;
  if (data?.message) return data.message;
  if (err?.message) return err.message;
  return fallback;
}

export default function HrCrudModal({
  isOpen,
  onClose,
  title,
  fields = [],
  initialData = null,
  onSubmit,
  isSubmitting = false,
  maxWidth = 'max-w-xl',
}) {
  const [formData, setFormData] = useState({});
  const [formError, setFormError] = useState('');
  const [isLocating, setIsLocating] = useState(false);

  useEffect(() => {
    if (!isOpen) return;
    setFormError('');
    const next = {};
    fields.forEach((f) => {
      const raw = initialData?.[f.name];
      if (raw !== undefined && raw !== null) {
        next[f.name] = f.type === 'json' && typeof raw === 'object' ? JSON.stringify(raw, null, 2) : raw;
      } else if (f.defaultValue !== undefined) {
        next[f.name] = f.defaultValue;
      } else if (f.type === 'checkbox') {
        next[f.name] = false;
      } else {
        next[f.name] = '';
      }
    });
    setFormData(next);
  }, [isOpen, initialData, fields]);

  const handleChange = (field, value) => {
    setFormData((prev) => ({ ...prev, [field.name]: value }));
  };

  const handleFormSubmit = async (e) => {
    e.preventDefault();
    setFormError('');

    const payload = {};
    for (const f of fields) {
      if (f.type === 'geolocate') continue;
      let val = formData[f.name];
      if (f.required && (val === '' || val === null || val === undefined)) {
        setFormError(`${f.label} is required.`);
        return;
      }
      if (val === '' || val === undefined) {
        if (f.omitWhenEmpty !== false) continue;
        payload[f.name] = null;
        continue;
      }
      if (f.type === 'number') {
        const num = Number(val);
        if (!Number.isFinite(num)) {
          setFormError(`${f.label} must be a valid number.`);
          return;
        }
        payload[f.name] = num;
      } else if (f.type === 'checkbox') {
        payload[f.name] = Boolean(val);
      } else if (f.type === 'json') {
        try {
          payload[f.name] = typeof val === 'string' ? JSON.parse(val) : val;
        } catch {
          setFormError(`${f.label} must be valid JSON.`);
          return;
        }
      } else if (f.type === 'csv-numbers') {
        payload[f.name] = String(val)
          .split(',')
          .map((s) => Number(s.trim()))
          .filter((n) => Number.isFinite(n));
      } else {
        payload[f.name] = val;
      }
    }

    try {
      await onSubmit(payload);
    } catch (err) {
      setFormError(extractHrApiError(err, 'Failed to save record.'));
    }
  };

  return (
    <Modal isOpen={isOpen} onClose={onClose} title={title} maxWidth={maxWidth}>
      <form onSubmit={handleFormSubmit} className="space-y-4">
        {formError && (
          <div className="p-3 rounded-lg border border-rose-200 bg-rose-50 text-rose-700 dark:border-rose-900/50 dark:bg-rose-950/30 dark:text-rose-300 text-xs font-medium">
            {formError}
          </div>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          {fields.map((f) => {
            const colSpan = f.fullWidth || f.type === 'textarea' || f.type === 'json' ? 'sm:col-span-2' : '';
            if (f.type === 'geolocate') {
              const handleUseCurrentLocation = () => {
                if (typeof navigator === 'undefined' || !navigator.geolocation) {
                  setFormError('Browser geolocation is not available.');
                  return;
                }
                setIsLocating(true);
                setFormError('');
                navigator.geolocation.getCurrentPosition(
                  (pos) => {
                    setFormData((prev) => ({
                      ...prev,
                      [f.latField || 'latitude']: Number(pos.coords.latitude.toFixed(6)),
                      [f.lngField || 'longitude']: Number(pos.coords.longitude.toFixed(6)),
                    }));
                    setIsLocating(false);
                  },
                  (err) => {
                    setFormError(err?.message || 'Unable to capture current GPS location.');
                    setIsLocating(false);
                  },
                  { enableHighAccuracy: true, timeout: 8000, maximumAge: 60000 }
                );
              };
              return (
                <div key={f.name} className={`flex items-center justify-between gap-2 p-2.5 rounded-lg border border-dashed border-zinc-300 dark:border-[#2A2F3D] bg-zinc-50/70 dark:bg-[#1D212C]/50 ${colSpan}`}>
                  <span className="text-xs text-zinc-600 dark:text-[#A0A6B5]">
                    {f.helperText || 'Capture branch/factory GPS coordinates from your current device.'}
                  </span>
                  <Button type="button" size="sm" variant="secondary" onClick={handleUseCurrentLocation} disabled={isLocating}>
                    <MapPin size={14} className="mr-1.5" />
                    {isLocating ? 'Locating...' : (f.label || 'Use Current Location')}
                  </Button>
                </div>
              );
            }
            if (f.type === 'checkbox') {
              return (
                <div key={f.name} className={`flex items-center gap-2 pt-2 ${colSpan}`}>
                  <input
                    id={`hr-field-${f.name}`}
                    type="checkbox"
                    checked={Boolean(formData[f.name])}
                    onChange={(e) => handleChange(f, e.target.checked)}
                    className="h-4 w-4 rounded border-zinc-300 text-primary focus:ring-primary"
                  />
                  <label htmlFor={`hr-field-${f.name}`} className="text-xs font-medium text-zinc-700 dark:text-[#E6E8EE]">
                    {f.label}
                  </label>
                </div>
              );
            }

            return (
              <div key={f.name} className={colSpan}>
                <FormField label={f.label} required={f.required} helperText={f.helperText}>
                  {f.type === 'select' ? (
                    <Select
                      name={f.name}
                      value={formData[f.name] ?? ''}
                      onChange={(e) => handleChange(f, e.target.value)}
                      required={f.required}
                    >
                      <option value="">{f.placeholder || `Select ${f.label}`}</option>
                      {(f.options || []).map((opt) => (
                        <option key={opt.value} value={opt.value}>
                          {opt.label}
                        </option>
                      ))}
                    </Select>
                  ) : f.type === 'textarea' || f.type === 'json' ? (
                    <textarea
                      name={f.name}
                      rows={f.rows || 3}
                      value={formData[f.name] ?? ''}
                      onChange={(e) => handleChange(f, e.target.value)}
                      placeholder={f.placeholder}
                      required={f.required}
                      className="w-full rounded-lg border border-zinc-200 dark:border-[#2A2F3D] bg-white dark:bg-[#161922] px-3 py-2 text-xs text-zinc-900 dark:text-[#E6E8EE] focus:outline-none focus:ring-2 focus:ring-primary/30 font-mono"
                    />
                  ) : (
                    <Input
                      type={f.type || 'text'}
                      name={f.name}
                      step={f.step}
                      value={formData[f.name] ?? ''}
                      onChange={(e) => handleChange(f, e.target.value)}
                      placeholder={f.placeholder}
                      required={f.required}
                    />
                  )}
                </FormField>
              </div>
            );
          })}
        </div>

        <div className="flex items-center justify-end gap-2 pt-3 border-t border-zinc-200 dark:border-[#2A2F3D]">
          <Button type="button" variant="secondary" onClick={onClose} disabled={isSubmitting}>
            Cancel
          </Button>
          <Button type="submit" disabled={isSubmitting}>
            {isSubmitting ? 'Saving...' : (initialData?.id ? 'Update' : 'Create')}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
