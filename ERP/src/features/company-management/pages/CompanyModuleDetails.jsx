import React, { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { useDispatch } from 'react-redux';
import { ArrowLeft, Building2, Globe, Calendar, Settings } from 'lucide-react';
import { addAlert } from '../../notifications/notificationSlice';
import { getCompanyModuleById } from '../../../api/sso/companyModules';
import SkeletonLoader from '../../../components/common/SkeletonLoader';
import DetailsPageHeader from '../../../components/common/DetailsPageHeader';
import DetailsSection from '../../../components/common/DetailsSection';
import KeyValueGrid from '../../../components/common/KeyValueGrid';
import PageContainer from '../../../components/layout/PageContainer';
import StatusBadge from '../components/StatusBadge';
import { useRoutePath } from "../../../hooks/useRoutePath";

export default function CompanyModuleDetails() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { buildPath } = useRoutePath();
  const dispatch = useDispatch();
  
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const fetchDetails = async () => {
      try {
        const response = await getCompanyModuleById(id);
        setData(response);
      } catch (err) {
        dispatch(addAlert({ type: 'error', message: 'Failed to load details' }));
        navigate(buildPath('/super-admin/company-modules'));
      } finally {
        setLoading(false);
      }
    };
    if (id) fetchDetails();
  }, [id, navigate, dispatch]);

  if (loading) {
    return (
      <div className="p-3 max-w-4xl mx-auto space-y-0">
        <SkeletonLoader count={1} height={60} />
        <SkeletonLoader count={3} height={200} />
      </div>
    );
  }

  if (!data) return null;

  return (
    <div className="min-h-full bg-[var(--color-bg)]">
      <DetailsPageHeader
        title="Assignment Details"
        badge={{ isActive: data.active }}
        metadata={[
          { icon: Building2, label: data.company?.companyName || 'Company' },
          { icon: Globe, label: data.module?.name || 'Module' },
        ]}
        onBack={() => navigate(buildPath('/super-admin/company-modules'))}
      />

      <PageContainer maxWidth="w-full">
        <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
          {/* Company Card */}
          <DetailsSection title="Company Information" icon={Building2}>
            <div className="flex items-center gap-3 mb-3 pb-3 border-b border-[var(--color-border)]">
              {data.company?.logoUrl ? (
                <img src={data.company.logoUrl} alt="Logo" className="w-11 h-11 rounded-lg object-cover border border-[var(--color-border)]" />
              ) : (
                <div className="w-11 h-11 rounded-lg bg-[var(--color-primary)]/10 flex items-center justify-center text-[var(--color-primary)] shrink-0">
                  <Building2 size={20} />
                </div>
              )}
              <div className="min-w-0">
                <h3 className="text-sm font-semibold text-[var(--color-text-primary)] truncate">{data.company?.companyName || '-'}</h3>
                <p className="text-xs text-[var(--color-text-muted)] font-mono">Code: {data.company?.companyCode || '-'}</p>
              </div>
            </div>

            <KeyValueGrid
              className="lg:grid-cols-2 xl:grid-cols-2"
              items={[
                { label: 'Legal Name', value: data.company?.legalName },
                { label: 'Company Type', value: data.company?.companyType },
                { label: 'GSTIN', value: data.company?.gstin, mono: true },
                { label: 'PAN', value: data.company?.pan, mono: true },
                { label: 'Email', value: data.company?.email },
                { label: 'Phone', value: data.company?.phone },
                {
                  label: 'Address',
                  className: 'sm:col-span-2',
                  value: [
                    data.company?.addressLine1,
                    data.company?.addressLine2,
                    data.company?.city,
                    data.company?.state,
                    data.company?.postalCode,
                    data.company?.country,
                  ]
                    .filter(Boolean)
                    .join(', '),
                },
              ]}
            />
          </DetailsSection>

          <div className="space-y-3">
            {/* Module Card */}
            <DetailsSection title="Module Information" icon={Globe}>
              <KeyValueGrid
                className="lg:grid-cols-2 xl:grid-cols-2"
                items={[
                  { label: 'Module Name', value: data.module?.name, className: 'sm:col-span-2' },
                  { label: 'Host', value: data.module?.host },
                  {
                    label: 'Module Status',
                    value: <StatusBadge active={data.module?.moduleStatus} activeText="Enabled" inactiveText="Disabled" />,
                  },
                  { label: 'Client ID', value: data.module?.clientId, mono: true, className: 'sm:col-span-2' },
                ]}
              />
            </DetailsSection>

            {/* Assignment Status Card */}
            <DetailsSection title="Assignment Details" icon={Settings}>
              <KeyValueGrid
                className="lg:grid-cols-2 xl:grid-cols-2"
                items={[
                  { label: 'Assignment Status', value: <StatusBadge active={data.active} />, className: 'sm:col-span-2' },
                  { label: 'Created At', value: data.createdAt ? new Date(data.createdAt).toLocaleString() : '-' },
                  { label: 'Updated At', value: data.updatedAt ? new Date(data.updatedAt).toLocaleString() : '-' },
                ]}
              />
            </DetailsSection>
          </div>
        </div>
      </PageContainer>
    </div>
  );
}
