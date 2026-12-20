import React from 'react';
import CustomSelect from '../../common/CustomSelect';

export function SettingsSelect({ label, id, description, options = [], value, onChange, disabled, className = '', ...props }) {
  return (
    <div className={`mb-2.5 last:mb-0 ${className}`}>
      {label && (
        <label htmlFor={id} className="block text-xs font-medium text-[var(--color-text-secondary)] mb-1">
          {label}
        </label>
      )}
      <CustomSelect
        id={id}
        options={options}
        value={value}
        onChange={onChange}
        disabled={disabled}
        size="md"
        {...props}
      />
      {description && <p className="text-xs text-[var(--color-text-muted)] mt-1">{description}</p>}
    </div>
  );
}
