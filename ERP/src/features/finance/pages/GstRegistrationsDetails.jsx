import React from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { ArrowLeft, MapPin, Building, Briefcase, FileText, Calendar, CheckCircle } from 'lucide-react';
import { useGetGstRegistrationByIdQuery } from '../../../api/account/accounting.api';
import { useRoutePath } from "../../../hooks/useRoutePath";
import DetailsPageHeader from '../../../components/common/DetailsPageHeader';
import DetailsSummaryStrip from '../../../components/common/DetailsSummaryStrip';
import DetailsSection from '../../../components/common/DetailsSection';
import KeyValueGrid from '../../../components/common/KeyValueGrid';
import PageContainer from '../../../components/layout/PageContainer';

export default function GstRegistrationsDetails() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { buildPath } = useRoutePath();
  const { data: responseData, isLoading, error } = useGetGstRegistrationByIdQuery(id);

  const data = responseData?.data || responseData;

  const getTypeBadge = (type) => {
    switch (type) {
      case 'REGULAR': return <span className="px-3 py-1 text-xs font-semibold rounded-md border bg-blue-50 dark:bg-blue-950/40 text-blue-700 dark:text-blue-400 border-blue-200 dark:border-blue-800/60">Regular</span>;
      case 'COMPOSITION': return <span className="px-3 py-1 text-xs font-semibold rounded-md border bg-[var(--color-primary-light)] dark:bg-[var(--color-primary-light)] text-[var(--color-primary)] dark:text-[var(--color-primary)] border-[var(--color-primary)]/40 dark:border-[var(--color-primary)]/40">Composition</span>;
      case 'UNREGISTERED': return <span className="px-3 py-1 text-xs font-semibold rounded-md border bg-zinc-50 dark:bg-[#1D212C] text-zinc-700 dark:text-zinc-300 border-zinc-200 dark:border-[#2A2F3D]">Unregistered</span>;
      default: return <span className="px-3 py-1 text-xs font-semibold rounded-md border bg-zinc-50 dark:bg-[#1D212C] text-zinc-700 dark:text-zinc-300 border-zinc-200 dark:border-[#2A2F3D]">{type}</span>;
    }
  };

  if (isLoading) {
    return (
      <div className="flex h-full items-center justify-center bg-zinc-50/50 dark:bg-[#0F1117] min-h-screen">
        <div className="animate-spin rounded-full h-8 w-8 border-b-2 border-zinc-900 dark:border-blue-500"></div>
      </div>
    );
  }

  if (error || !data) {
    return (
      <div className="flex flex-col h-full items-center justify-center bg-zinc-50/50 dark:bg-[#0F1117] min-h-screen gap-4">
        <div className="text-zinc-500 dark:text-zinc-400 font-medium text-lg">Failed to load GST Registration details</div>
        <button onClick={() => navigate(-1)} className="btn-secondary">Go Back</button>
      </div>
    );
  }

  return (
    <div className="pb-0 bg-[var(--color-bg)] min-h-full">
      <DetailsPageHeader
        onBack={() => navigate(-1)}
        title={data.legalName}
        badge={data.registrationType ? { label: data.registrationType, status: 'ACTIVE' } : undefined}
        metadata={[
          { icon: MapPin, label: `${data.stateCode?.stateName || 'No State'} (${data.stateCode?.stateCode || '-'})` },
          ...(data.default ? [{ icon: CheckCircle, label: 'Default Registration' }] : []),
        ]}
        bottomSlot={
          <DetailsSummaryStrip
            className="mb-2.5"
            items={[
              { label: 'GSTIN', value: data.gstin },
              { label: 'PAN', value: data.pan },
              { label: 'Trade Name', value: data.tradeName },
              { label: 'Registered Date', value: data.registeredDate },
            ]}
          />
        }
      />

      <PageContainer maxWidth="w-full" className="gap-0">
        <DetailsSection title="Association Details" icon={Building}>
          <KeyValueGrid
            className="lg:grid-cols-2 xl:grid-cols-2"
            items={[
              { label: 'Company', value: data.company?.name },
              { label: 'Company ID', value: data.company?.id, mono: true },
              { label: 'Branch', value: data.branch?.name },
              { label: 'Branch ID', value: data.branch?.id, mono: true },
            ]}
          />
        </DetailsSection>

        <DetailsSection
          title="State Code Configuration"
          icon={MapPin}
          isEmpty={!data.stateCode}
        >
          {data.stateCode && (
            <KeyValueGrid
              items={[
                { label: 'State Code', value: data.stateCode.stateCode, mono: true },
                { label: 'State Name', value: data.stateCode.stateName },
                { label: 'Country Code', value: data.stateCode.countryCode },
                { label: 'Union Territory', value: data.stateCode.unionTerritory ? 'Yes' : 'No' },
              ]}
            />
          )}
        </DetailsSection>
      </PageContainer>
    </div>
  );
}
