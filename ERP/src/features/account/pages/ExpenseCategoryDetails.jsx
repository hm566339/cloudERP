import React, { useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { 
  Building2, 
  Edit2, 
  AlertCircle, 
  CheckCircle,
  FileText
} from 'lucide-react';
import { useApiQuery, useApiMutation } from '../../../hooks/useApi';
import { expenseCategoriesApi } from '../../../api/account';
import { useAppDispatch } from '../../../app/hooks';
import { addAlert } from '../../notifications/notificationSlice';
import { useRoutePath } from '../../../hooks/useRoutePath';
import { confirmDialog } from '../../../utils/confirmDialog';
import RequirePermission from '../../../components/common/RequirePermission';
import { PageLoader } from '../../../components/common/SkeletonLoader';
import EmptyState from '../../../components/common/EmptyState';
import DetailsPageHeader from '../../../components/common/DetailsPageHeader';
import DetailsSection from '../../../components/common/DetailsSection';
import KeyValueGrid from '../../../components/common/KeyValueGrid';
import QuickActionsCard from '../../../components/common/QuickActionsCard';
import PageContainer from '../../../components/layout/PageContainer';
import ExpenseCategoryFormModal from '../components/ExpenseCategoryFormModal';

export default function ExpenseCategoryDetails() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { buildPath } = useRoutePath();
  const dispatch = useAppDispatch();
  const [isFormOpen, setIsFormOpen] = useState(false);

  // API Queries & Mutations
  const { data: responseData, isLoading, refetch } = useApiQuery(
    () => expenseCategoriesApi.getById(id),
    null,
    { enabled: !!id }
  );

  const category = responseData?.data || responseData;

  const activateMutation = useApiMutation(expenseCategoriesApi.activate);
  const deactivateMutation = useApiMutation(expenseCategoriesApi.deactivate);
  const updateMutation = useApiMutation(expenseCategoriesApi.update);

  if (isLoading) return <PageLoader />;
  if (!category) return <EmptyState onBack={() => navigate(buildPath('/accounts/masters/expense-categories'))} />;

  const isActivating = !category.isActive;

  // Handlers
  const handleToggleStatus = () => {
    confirmDialog(
      `${isActivating ? 'Activate' : 'Deactivate'} Expense Category`,
      `Are you sure you want to ${isActivating ? 'activate' : 'deactivate'} ${category.categoryName}?`,
      async () => {
        try {
          if (isActivating) {
            await activateMutation.mutateAsync(category.id);
          } else {
            await deactivateMutation.mutateAsync(category.id);
          }
          dispatch(addAlert({ type: 'success', message: `Category ${isActivating ? 'activated' : 'deactivated'} successfully` }));
          refetch();
        } catch (error) {
          dispatch(addAlert({ type: 'error', message: error?.response?.data?.message || 'Status update failed' }));
        }
      }
    );
  };

  const handleFormSubmit = async (payload) => {
    try {
      await updateMutation.mutateAsync(payload);
      dispatch(addAlert({ type: 'success', message: 'Category updated successfully' }));
      setIsFormOpen(false);
      refetch();
    } catch (error) {
      dispatch(addAlert({ type: 'error', message: error?.response?.data?.message || 'Failed to save category' }));
    }
  };

  // Quick Actions Configuration
  const quickActions = [
    {
      label: 'Edit Category',
      icon: Edit2,
      onClick: () => setIsFormOpen(true),
      permission: { module: 'EXPENSE_CATEGORIES', action: 'UPDATE' } // Assuming this exists or falls back to something else
    },
    {
      label: isActivating ? 'Activate Category' : 'Deactivate Category',
      icon: isActivating ? CheckCircle : AlertCircle,
      onClick: handleToggleStatus,
      danger: !isActivating,
      permission: { module: 'EXPENSE_CATEGORIES', action: 'UPDATE' }
    }
  ];

  return (
    <div className="flex flex-col min-h-full bg-[var(--color-bg)]">
      <DetailsPageHeader
        title={category.categoryName || 'Unknown Category'}
        badge={{ isActive: category.isActive }}
        metadata={[{ icon: Building2, label: category.categoryCode || 'No Code' }]}
        onBack={() => navigate(buildPath('/accounts/masters/expense-categories'))}
        actions={[
          {
            label: 'Edit',
            icon: Edit2,
            variant: 'primary',
            onClick: () => setIsFormOpen(true),
            permission: { module: 'EXPENSE_CATEGORIES', action: 'UPDATE' },
          },
        ]}
      />

      <PageContainer maxWidth="w-full">
        <div className="grid grid-cols-1 xl:grid-cols-12 gap-3">
          {/* Left Column - Details */}
          <div className="xl:col-span-4 space-y-3">
            <DetailsSection title="Category Information" icon={FileText}>
              <KeyValueGrid
                className="xl:grid-cols-1 lg:grid-cols-1 sm:grid-cols-2"
                items={[
                  { label: 'Category Code', value: category.categoryCode, mono: true },
                  { label: 'Category Name', value: category.categoryName },
                  { label: 'Description', value: category.description },
                ]}
              />
            </DetailsSection>

            <QuickActionsCard actions={quickActions} />
          </div>

          {/* Right Column - Main Content */}
          <div className="xl:col-span-8">
            <DetailsSection title="Recorded Expenses" icon={FileText}>
              <EmptyState
                icon={FileText}
                title="No Transactions Yet"
                description="Expenses recorded against this category will appear here."
              />
            </DetailsSection>
          </div>
        </div>
      </PageContainer>

      <ExpenseCategoryFormModal
        isOpen={isFormOpen}
        onClose={() => setIsFormOpen(false)}
        initialData={category}
        onSubmit={handleFormSubmit}
      />
    </div>
  );
}
