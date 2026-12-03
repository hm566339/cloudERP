import React from 'react';
import { useSearchParams } from 'react-router-dom';
import GstRegistrations from './GstRegistrations';
import GstStateMaster from './GstStateMaster';
import ModuleTabs, { gstMasterTabs } from '../../../components/module-tabs';

export default function GstMaster() {
  const [searchParams, setSearchParams] = useSearchParams();
  const activeTab = searchParams.get('tab') === 'states' ? 'states' : 'registrations';

  const handleTabChange = (tab) => {
    setSearchParams(tab === 'registrations' ? {} : { tab });
  };

  const tabsNode = (
    <ModuleTabs
      tabs={gstMasterTabs}
      module="GST_MASTER"
      activeKey={activeTab}
      onTabChange={handleTabChange}
    />
  );

  return (
    <div className="flex flex-col h-full animate-fade-in">
      {activeTab === 'registrations' ? (
        <GstRegistrations tabsNode={tabsNode} />
      ) : (
        <GstStateMaster tabsNode={tabsNode} />
      )}
    </div>
  );
}
