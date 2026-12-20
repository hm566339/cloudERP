import React from 'react';
import { format } from 'date-fns';
import KeyValueGrid from '../../../components/common/KeyValueGrid';
import StatusBadge from '../../../components/common/StatusBadge';

const formatCurrency = (amount) => {
  if (amount == null) return '-';
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
  }).format(amount);
};

export default function BankAccountDetails({ account }) {
  if (!account) return null;

  const formatDate = (dateString) => {
    if (!dateString) return '-';
    try {
      return format(new Date(dateString), 'MMM dd, yyyy h:mm a');
    } catch {
      return dateString;
    }
  };

  const isActive = Boolean(account.isActive || account.status === 'ACTIVE');

  return (
    <KeyValueGrid
      items={[
        { label: 'Bank Name', value: account.bankName },
        { label: 'Account Number', value: account.accountNumber, mono: true },
        { label: 'Status', value: <StatusBadge isActive={isActive} /> },
        { label: 'Branch Name', value: account.branchName },
        { label: 'IFSC Code', value: account.ifscCode, mono: true },
        { label: 'Swift Code', value: account.swiftCode, mono: true },
        { label: 'UPI ID', value: account.upiId, mono: true },
        { label: 'Opening Balance', value: formatCurrency(account.openingBalance) },
        {
          label: 'Current Balance',
          value: (
            <span className="font-semibold text-emerald-600 dark:text-emerald-400 tabular-nums">
              {formatCurrency(account.currentBalance)}
            </span>
          ),
        },
        {
          label: 'Linked GL Account',
          value: account.glAccountName ? `${account.glAccountCode} - ${account.glAccountName}` : '-',
        },
        { label: 'Transaction Count', value: account.transactionCount ?? 0 },
        { label: 'Created At', value: formatDate(account.createdAt) },
      ]}
    />
  );
}
