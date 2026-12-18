import React from 'react';

const KPICard = ({ title, value, subtitle, icon: Icon, valueClass = "text-zinc-900 dark:text-[#E6E8EE]" }) => (
  <div className="bg-white dark:bg-[#161922] p-3 xl:p-4 rounded-xl border border-zinc-200 dark:border-[#2A2F3D] flex flex-col justify-between h-full">
    <div className="min-w-0 flex flex-col h-full">
      <div className="flex items-start gap-2 mb-2">
        {Icon && (
          <div className="p-1.5 bg-zinc-100 dark:bg-[#1D212C] rounded-lg text-zinc-600 dark:text-[#A0A6B5] shrink-0">
            <Icon size={14} className="xl:w-4 xl:h-4" />
          </div>
        )}
        <p className="text-[11px] font-semibold uppercase tracking-wider text-zinc-500 dark:text-[#A0A6B5] leading-tight break-words">{title}</p>
      </div>
      <div className="mt-auto pt-1">
        <h4 className={`text-base md:text-lg xl:text-xl font-bold tracking-tight whitespace-nowrap ${valueClass}`}>{value}</h4>
        {subtitle && (
          <p className="text-[11px] font-medium text-zinc-400 dark:text-[#6B7184] mt-0.5 whitespace-nowrap truncate">{subtitle}</p>
        )}
      </div>
    </div>
  </div>
);

export default KPICard;
