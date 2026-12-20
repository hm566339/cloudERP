import React, { useMemo } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { ArrowLeft, RefreshCw, MapPin, Building2, Map, Clock, ShieldCheck, FileText } from 'lucide-react';
import { useGetGstStateByIdQuery } from '../../../api/account/accounting.api';
import { format } from 'date-fns';
import { useRoutePath } from "../../../hooks/useRoutePath";
import DetailsPageHeader from '../../../components/common/DetailsPageHeader';
import DetailsSummaryStrip from '../../../components/common/DetailsSummaryStrip';
import DetailsSection from '../../../components/common/DetailsSection';
import KeyValueGrid from '../../../components/common/KeyValueGrid';
import PageContainer from '../../../components/layout/PageContainer';

const SummaryCard = ({ title, value, icon: Icon, colorClass }) => (
  <div className="bg-[var(--color-surface)] p-3 rounded-none border border-zinc-200 dark:border-[#2A2F3D] flex flex-col justify-center">
    <div className="flex justify-between items-start mb-2">
      <p className="text-xs font-bold text-zinc-500 dark:text-zinc-400 uppercase tracking-wider">{title}</p>
      {Icon && <Icon size={16} className="text-zinc-400 dark:text-zinc-500" />}
    </div>
    <p className={`text-xl font-bold ${colorClass || 'text-zinc-900 dark:text-[#E6E8EE]'} truncate`} title={value}>
      {value || '-'}
    </p>
  </div>
);

const DetailSection = ({ title, icon: Icon, children }) => (
  <div className="bg-[var(--color-surface)] rounded-none border border-zinc-200 dark:border-[#2A2F3D] overflow-hidden">
    <div className="p-4 border-b border-zinc-100 dark:border-[#2A2F3D] bg-zinc-50/50 dark:bg-[#1D212C]/50 flex items-center gap-2">
      {Icon && <Icon size={18} className="text-blue-500 dark:text-[#4C8DFF]" />}
      <h2 className="text-sm font-bold text-zinc-800 dark:text-zinc-200 uppercase tracking-wide">{title}</h2>
    </div>
    <div className="p-3 grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 gap-0">
      {children}
    </div>
  </div>
);

const ReadOnlyField = ({ label, value, isBoolean }) => {
  let displayValue = value || '-';
  if (isBoolean) {
    displayValue = value ? 'Yes' : 'No';
  }
  return (
    <div className="bg-zinc-50 dark:bg-[#1D212C] p-3 rounded-none border border-zinc-100 dark:border-[#2A2F3D] flex flex-col justify-center">
      <p className="text-[11px] font-bold text-zinc-500 dark:text-zinc-400 uppercase tracking-wider mb-1.5">{label}</p>
      <p className="text-sm font-bold text-zinc-900 dark:text-[#E6E8EE]">{displayValue}</p>
    </div>
  );
};

const LoadingSkeleton = () => (
  <div className="flex flex-col min-h-screen bg-zinc-50/50 dark:bg-[#0F1117]">
    <div className="h-24 bg-white dark:bg-[#161922] border-b border-zinc-200 dark:border-[#2A2F3D] animate-pulse" />
    <div className="p-3 w-full w-full space-y-0">
      <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
        {[1, 2, 3, 4].map(i => <div key={i} className="h-24 bg-zinc-200 dark:bg-[#1D212C] rounded-xl animate-pulse" />)}
      </div>
      <div className="h-48 bg-zinc-200 dark:bg-[#1D212C] rounded-xl animate-pulse" />
      <div className="h-48 bg-zinc-200 dark:bg-[#1D212C] rounded-xl animate-pulse" />
    </div>
  </div>
);

const ErrorState = ({ onRetry }) => (
  <div className="flex flex-col min-h-screen bg-zinc-50/50 dark:bg-[#0F1117] items-center justify-center p-3">
    <div className="bg-[var(--color-surface)] p-8 rounded-none border border-zinc-200 dark:border-[#2A2F3D] flex flex-col items-center max-w-md w-full text-center">
      <ShieldCheck size={48} className="text-red-400 mb-4" />
      <h3 className="text-lg font-bold text-zinc-900 dark:text-[#E6E8EE] mb-2">Unable to load GST State details.</h3>
      <p className="text-sm text-zinc-500 dark:text-zinc-400 mb-6">There was a problem fetching the data from the server.</p>
      <button onClick={onRetry} className="btn-primary w-full">Retry</button>
    </div>
  </div>
);

const EmptyState = ({ onBack }) => (
  <div className="flex flex-col min-h-screen bg-zinc-50/50 dark:bg-[#0F1117] items-center justify-center p-3">
    <div className="bg-[var(--color-surface)] p-8 rounded-none border border-zinc-200 dark:border-[#2A2F3D] flex flex-col items-center max-w-md w-full text-center">
      <MapPin size={48} className="text-zinc-300 dark:text-zinc-600 mb-4" />
      <h3 className="text-lg font-bold text-zinc-900 dark:text-[#E6E8EE] mb-2">GST State not found.</h3>
      <p className="text-sm text-zinc-500 dark:text-zinc-400 mb-6">The requested state code might have been deleted or does not exist.</p>
      <button onClick={onBack} className="btn-secondary w-full">Go Back</button>
    </div>
  </div>
);

export default function GstStateMasterDetails() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { buildPath } = useRoutePath();
  
  const companyId = JSON.parse(localStorage.getItem('selected_company'))?.id || JSON.parse(localStorage.getItem('auth_user'))?.companyCode;
  
  const { data: apiResponse, isLoading, isError, refetch, isFetching } = useGetGstStateByIdQuery(
    { id, companyId },
    { skip: !id }
  );

  const stateData = useMemo(() => {
    if (!apiResponse) return null;
    return apiResponse.data || apiResponse;
  }, [apiResponse]);

  if (isLoading) return <LoadingSkeleton />;
  if (isError) return <ErrorState onRetry={refetch} />;
  if (!stateData) return <EmptyState onBack={() => navigate(buildPath('/accounts/tax/gst-state-master'))} />;

  const formatTimestamp = (dateString) => {
    if (!dateString) return '-';
    try {
      return format(new Date(dateString), 'dd MMM yyyy hh:mm a');
    } catch (e) {
      return dateString;
    }
  };

  return (
    <div className="pb-0 bg-[var(--color-bg)] min-h-full">
      <DetailsPageHeader
        onBack={() => navigate(buildPath('/accounts/tax/gst-state-master'))}
        title="GST State Details"
        metadata={[{ icon: MapPin, label: stateData.state?.stateName || '-' }]}
        actions={[
          { label: 'Refresh', icon: RefreshCw, variant: 'secondary', onClick: refetch },
        ]}
        bottomSlot={
          <DetailsSummaryStrip
            className="mb-2.5"
            items={[
              { label: 'State Code', value: stateData.state?.stateCode },
              { label: 'State Name', value: stateData.state?.stateName, variant: 'info' },
              { label: 'Country', value: stateData.country?.countryCode || 'IN', variant: 'success' },
              {
                label: 'Registration Allowed',
                value: stateData.gstInformation?.registrationAllowed !== false ? 'Yes' : 'No',
                variant: stateData.gstInformation?.registrationAllowed !== false ? 'success' : 'danger',
              },
            ]}
          />
        }
      />

      <PageContainer maxWidth="w-full" className="gap-0">
        <DetailsSection title="State Information" icon={MapPin}>
          <KeyValueGrid
            items={[
              { label: 'State Code', value: stateData.state?.stateCode, mono: true },
              { label: 'State Name', value: stateData.state?.stateName },
              { label: 'Short Name', value: stateData.state?.shortName || stateData.state?.displayName },
              { label: 'ISO State Code', value: stateData.state?.isoStateCode || stateData.state?.stateCode, mono: true },
              { label: 'Union Territory', value: stateData.state?.unionTerritory ? 'Yes' : 'No' },
              { label: 'Capital City', value: stateData.state?.capitalCity },
              { label: 'Region', value: stateData.state?.region },
            ]}
          />
        </DetailsSection>

        <DetailsSection title="Country & GST Information" icon={Building2}>
          <KeyValueGrid
            items={[
              { label: 'Country Code', value: stateData.country?.countryCode || 'IN', mono: true },
              { label: 'Country Name', value: stateData.country?.countryName || 'India' },
              { label: 'GST State Code', value: stateData.gstInformation?.gstStateCode || stateData.state?.stateCode, mono: true },
              { label: 'GST State Name', value: stateData.gstInformation?.gstStateName || stateData.state?.stateName },
              { label: 'Registration Allowed', value: stateData.gstInformation?.registrationAllowed !== false ? 'Yes' : 'No' },
              { label: 'Default Place Of Supply', value: stateData.gstInformation?.defaultPlaceOfSupply || stateData.state?.stateName },
              { label: 'Reverse Charge Applicable', value: stateData.gstInformation?.reverseChargeApplicable ? 'Yes' : 'No' },
            ]}
          />
        </DetailsSection>

        <DetailsSection title="Address Metadata & Audit" icon={Clock}>
          <KeyValueGrid
            items={[
              { label: 'Time Zone', value: stateData.addressMetadata?.timeZone || 'IST (UTC+5:30)' },
              { label: 'Currency Code', value: stateData.addressMetadata?.currencyCode || 'INR', mono: true },
              { label: 'Currency Name', value: stateData.addressMetadata?.currencyName || 'Indian Rupee' },
              { label: 'Created By', value: stateData.audit?.createdBy },
              { label: 'Created At', value: formatTimestamp(stateData.audit?.createdAt) },
              { label: 'Updated By', value: stateData.audit?.updatedBy },
              { label: 'Updated At', value: formatTimestamp(stateData.audit?.updatedAt) },
            ]}
          />
        </DetailsSection>
      </PageContainer>
    </div>
  );
}
