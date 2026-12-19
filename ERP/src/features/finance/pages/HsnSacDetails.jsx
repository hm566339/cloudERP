import React from 'react';
import { useParams, Link, useNavigate } from 'react-router-dom';
import { ArrowLeft, Tag, Calendar, Activity, Info, BarChart } from 'lucide-react';
import { useApiQuery } from '../../../hooks/useApi';
import { useRoutePath } from '../../../hooks/useRoutePath';
import { hsnSacMasterApi } from '../../../api/account';
import { DetailsSkeleton } from '../../../components/common/SkeletonLoader';
import DetailsPageHeader from '../../../components/common/DetailsPageHeader';
import DetailsSection from '../../../components/common/DetailsSection';
import KeyValueGrid from '../../../components/common/KeyValueGrid';
import PageContainer from '../../../components/layout/PageContainer';

const HsnSacDetails = () => {
  const { buildPath } = useRoutePath();
  const navigate = useNavigate();
  const { id } = useParams();

  const { data, isLoading, error, refetch } = useApiQuery(hsnSacMasterApi.getHsnSacById, id);

  if (isLoading) return <DetailsSkeleton />;

  if (error || !data) {
    return (
      <div className="p-8 text-center text-red-500">
        <h2>Failed to load HSN/SAC details.</h2>
        <p className="text-sm mt-2">{error?.response?.data?.message || error?.message || 'Unknown error occurred.'}</p>
        <button onClick={() => refetch()} className="btn-secondary mt-4">Retry</button>
      </div>
    );
  }

  const item = data?.data || data;

  return (
    <div className="pb-0 bg-[var(--color-bg)] min-h-full">
      <DetailsPageHeader
        onBack={() => navigate(buildPath('/accounts/masters/hsn-sac'))}
        title={item.code}
        badge={{ isActive: !item.deleted, label: item.deleted ? 'Deleted' : 'Active' }}
        metadata={[
          { icon: Tag, label: `Type: ${item.type || '-'}` },
          { label: `GST Slab: ${item.gstSlabName || '-'}` },
        ]}
      />

      <PageContainer maxWidth="w-full">
        <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
          {/* Basic Information */}
          <DetailsSection title="Basic Information" icon={Info}>
            <KeyValueGrid
              className="lg:grid-cols-2 xl:grid-cols-2"
              items={[
                { label: 'Code', value: item.code, mono: true },
                { label: 'Type', value: item.type },
                { label: 'Description', value: item.description, className: 'sm:col-span-2' },
              ]}
            />
          </DetailsSection>

          {/* GST Information */}
          <DetailsSection title="GST Information" icon={BarChart}>
            <KeyValueGrid
              className="lg:grid-cols-2 xl:grid-cols-2"
              items={[
                { label: 'Linked GST Slab', value: item.gstSlabName, className: 'sm:col-span-2' },
                { label: 'CGST Rate', value: item.cgstRate != null ? `${item.cgstRate}%` : '-', mono: true },
                { label: 'SGST Rate', value: item.sgstRate != null ? `${item.sgstRate}%` : '-', mono: true },
                { label: 'IGST Rate', value: item.igstRate != null ? `${item.igstRate}%` : '-', mono: true },
                { label: 'CESS Rate', value: item.cessRate != null ? `${item.cessRate}%` : '-', mono: true },
              ]}
            />
          </DetailsSection>

          {/* Usage Statistics */}
          <DetailsSection title="Usage Statistics" icon={Activity}>
            <KeyValueGrid
              className="sm:grid-cols-3 lg:grid-cols-3 xl:grid-cols-3"
              items={[
                { label: 'Item Mappings', value: item.itemMappingCount || 0 },
                { label: 'Invoice Usages', value: item.invoiceUsageCount || 0 },
                { label: 'Tax Transactions', value: item.taxTransactionCount || 0 },
              ]}
            />
          </DetailsSection>

          {/* Audit Info */}
          <DetailsSection title="Audit Information" icon={Calendar}>
            <KeyValueGrid
              className="lg:grid-cols-2 xl:grid-cols-2"
              items={[
                { label: 'Created At', value: item.createdAt ? new Date(item.createdAt).toLocaleString() : '-' },
                { label: 'Updated At', value: item.updatedAt ? new Date(item.updatedAt).toLocaleString() : '-' },
              ]}
            />
          </DetailsSection>
        </div>
      </PageContainer>
    </div>
  );
};

export default HsnSacDetails;
