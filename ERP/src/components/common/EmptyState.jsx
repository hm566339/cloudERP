import React from 'react'
import { SearchX, Building2, Plus } from 'lucide-react'

export default function EmptyState({
  title = 'No results found',
  description = 'There is no data to display here yet.',
  icon: Icon = SearchX,
  action = null,
}) {
  return (
    <div className="flex flex-col items-center justify-center py-6 px-4 text-center animate-fade-in w-full">
      <div className="w-11 h-11 bg-zinc-50 dark:bg-[#1D212C] border border-zinc-100 dark:border-[#2A2F3D] rounded-full flex items-center justify-center mb-2.5 shadow-sm ring-2 ring-zinc-50/50 dark:ring-[#1D212C]/50">
        <Icon size={20} className="text-zinc-400 dark:text-[#A0A6B5]" />
      </div>
      <h3 className="font-semibold text-zinc-800 dark:text-[#E6E8EE] text-sm mb-1 tracking-tight">{title}</h3>
      <p className="text-xs text-zinc-500 dark:text-[#A0A6B5] max-w-md">{description}</p>
      {action && <div className="mt-4">{action}</div>}
    </div>
  )
}
