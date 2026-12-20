import React from 'react';
import KeyValueGrid from '../../../components/common/KeyValueGrid';
import StatusBadge from '../../../components/common/StatusBadge';

const formatCurrency = (amount) => {
  if (amount == null) return '-';
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
  }).format(amount);
};

export default function BankTransactionDetails({ transaction }) {
  if (!transaction) return null;

  const bankLabel = transaction.bankAccount?.bankName
    ? `${transaction.bankAccount.bankName}${transaction.bankAccount.accountNumber ? ` (${transaction.bankAccount.accountNumber.slice(-4)})` : ''}`
    : '-';

  return (
    <KeyValueGrid
      items={[
        { label: 'Bank Account', value: bankLabel },
        { label: 'UTR / Txn ID', value: transaction.utrNo, mono: true },
        { label: 'Reference No', value: transaction.referenceNo, mono: true },
        {
          label: 'Reconciliation Status',
          value: (
            <StatusBadge
              status={transaction.reconciled ? 'RECONCILED' : 'PENDING'}
              label={transaction.reconciled ? 'Reconciled' : 'Unreconciled'}
            />
          ),
        },
        { label: 'Debit (Out)', value: formatCurrency(transaction.debitAmount) },
        { label: 'Credit (In)', value: formatCurrency(transaction.creditAmount) },
        { label: 'Running Balance', value: formatCurrency(transaction.runningBalance) },
        {
          label: 'GL Journal Entry',
          value: transaction.glJournalEntryId ? (
            <span className="text-[var(--color-primary)] font-mono">
              JNL-{transaction.glJournalEntryId}
            </span>
          ) : (
            '-'
          ),
        },
        {
          label: 'Narration / Description',
          value: transaction.narration,
          className: 'sm:col-span-2',
        },
      ]}
    />
  );
}
