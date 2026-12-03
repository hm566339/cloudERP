import { TableRowSkeleton, TableSkeleton, ListSkeleton } from '../../../components/common/SkeletonLoader';
import React from 'react'
import { Factory, Cog, Activity, CheckCircle2, Clock, AlertTriangle, Layers, ArrowUpRight } from 'lucide-react'
import { Link, useParams } from 'react-router-dom'
import ModuleTabs, { manufacturingTabs } from '../../../components/module-tabs/ModuleTabs'
import { useGetProductionSchedulesQuery } from '../../../api/inventory'
import { useRBAC } from '../../../utils/rbac'

export default function ManufacturingDashboard() {
  const companyId = useParams().companyId || JSON.parse(localStorage.getItem("selected_company"))?.id || JSON.parse(localStorage.getItem("auth_user"))?.companyCode;
  const { canViewModule } = useRBAC()
  const { data: schedules = [], isLoading } = useGetProductionSchedulesQuery(companyId)

  // Real KPI calculations from live production order schedules
  const totalOrders = schedules.length
  const activeOrders = schedules.filter(s => {
    const st = (s.status || '').toUpperCase()
    return st === 'IN_PROGRESS' || st === 'IN PROGRESS' || st === 'RELEASED'
  }).length
  const completedOrders = schedules.filter(s => (s.status || '').toUpperCase() === 'COMPLETED').length
  const draftOrders = schedules.filter(s => (s.status || '').toUpperCase() === 'DRAFT').length

  const totalPlanned = schedules.reduce((acc, s) => acc + (Number(s.plannedQuantity) || 0), 0)
  const totalProduced = schedules.reduce((acc, s) => acc + (Number(s.producedQuantity) || 0), 0)
  const totalScrap = schedules.reduce((acc, s) => acc + (Number(s.scrapQuantity) || 0), 0)

  const yieldRate = totalPlanned > 0 
    ? Math.min(100, Math.round((totalProduced / totalPlanned) * 100))
    : (completedOrders > 0 ? 100 : 0)

  const completionRate = totalOrders > 0 
    ? Math.round((completedOrders / totalOrders) * 100)
    : 0

  return (
    <div className="animate-fade-in space-y-6 p-4 sm:p-6 max-w-[1600px] mx-auto">
      <ModuleTabs tabs={manufacturingTabs} />
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 mb-2">
        <div>
          <span className="text-xs font-bold uppercase tracking-wider text-primary dark:text-blue-400">
            Operations & Shop Floor
          </span>
          <h1 className="text-xl sm:text-2xl font-bold text-zinc-900 dark:text-white tracking-tight">
            Manufacturing Dashboard
          </h1>
          <p className="text-xs sm:text-sm text-zinc-500 dark:text-zinc-400 mt-0.5">
            Real-time shop floor performance, active line tracking, and production yields
          </p>
        </div>

        <div className="flex items-center gap-2.5 self-start sm:self-auto">
          <Link
            to={companyId ? `/company/${companyId}/manufacturing/production` : '/manufacturing/production'}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-primary hover:bg-primary-dark text-white text-xs font-semibold shadow-xs transition-colors"
          >
            <Factory size={14} />
            <span>Production Orders</span>
          </Link>
          <Link
            to={companyId ? `/company/${companyId}/manufacturing/boms` : '/manufacturing/boms'}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl border border-zinc-200 dark:border-zinc-700 bg-white dark:bg-zinc-800 text-xs font-semibold text-zinc-700 dark:text-zinc-300 hover:bg-zinc-50 dark:hover:bg-zinc-700/50 transition-colors"
          >
            <Layers size={14} />
            <span>Bill of Materials</span>
          </Link>
        </div>
      </div>

      {/* KPI Cards Row */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 sm:gap-6">
        {/* Active Orders */}
        <div className="bg-white dark:bg-zinc-900 rounded-2xl border border-zinc-200 dark:border-zinc-800 p-5 shadow-2xs flex items-center justify-between">
          <div>
            <span className="text-[10px] font-bold uppercase tracking-wider text-zinc-400">
              Active Orders
            </span>
            <p className="text-2xl font-bold text-zinc-900 dark:text-white mt-1">
              {activeOrders}
            </p>
            <span className="text-[11px] text-zinc-500 dark:text-zinc-400 font-medium">
              {totalOrders} total scheduled
            </span>
          </div>
          <div className="w-12 h-12 rounded-xl bg-blue-50 dark:bg-blue-950/40 text-blue-600 dark:text-blue-400 flex items-center justify-center shrink-0">
            <Factory size={22} />
          </div>
        </div>

        {/* Completed Orders */}
        <div className="bg-white dark:bg-zinc-900 rounded-2xl border border-zinc-200 dark:border-zinc-800 p-5 shadow-2xs flex items-center justify-between">
          <div>
            <span className="text-[10px] font-bold uppercase tracking-wider text-zinc-400">
              Completed Orders
            </span>
            <p className="text-2xl font-bold text-emerald-600 dark:text-emerald-400 mt-1">
              {completedOrders}
            </p>
            <span className="text-[11px] text-zinc-500 dark:text-zinc-400 font-medium">
              {completionRate}% order completion
            </span>
          </div>
          <div className="w-12 h-12 rounded-xl bg-emerald-50 dark:bg-emerald-950/40 text-emerald-600 dark:text-emerald-400 flex items-center justify-center shrink-0">
            <CheckCircle2 size={22} />
          </div>
        </div>

        {/* Real Production Yield Rate */}
        <div className="bg-white dark:bg-zinc-900 rounded-2xl border border-zinc-200 dark:border-zinc-800 p-5 shadow-2xs flex items-center justify-between">
          <div>
            <span className="text-[10px] font-bold uppercase tracking-wider text-zinc-400">
              Production Yield
            </span>
            <p className="text-2xl font-bold text-indigo-600 dark:text-indigo-400 mt-1">
              {yieldRate}%
            </p>
            <span className="text-[11px] text-zinc-500 dark:text-zinc-400 font-medium">
              {totalProduced} / {totalPlanned} units produced
            </span>
          </div>
          <div className="w-12 h-12 rounded-xl bg-indigo-50 dark:bg-indigo-950/40 text-indigo-600 dark:text-indigo-400 flex items-center justify-center shrink-0">
            <Activity size={22} />
          </div>
        </div>

        {/* Recorded Scrap / Quality Waste */}
        <div className="bg-white dark:bg-zinc-900 rounded-2xl border border-zinc-200 dark:border-zinc-800 p-5 shadow-2xs flex items-center justify-between">
          <div>
            <span className="text-[10px] font-bold uppercase tracking-wider text-zinc-400">
              Scrap & Discards
            </span>
            <p className="text-2xl font-bold text-amber-600 dark:text-amber-400 mt-1">
              {totalScrap}
            </p>
            <span className="text-[11px] text-zinc-500 dark:text-zinc-400 font-medium">
              {draftOrders} orders in draft
            </span>
          </div>
          <div className="w-12 h-12 rounded-xl bg-amber-50 dark:bg-amber-950/40 text-amber-600 dark:text-amber-400 flex items-center justify-center shrink-0">
            <Cog size={22} />
          </div>
        </div>
      </div>

      {/* Main Grid: Active Production Lines & Order Pipeline */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Active Lines */}
        <div className="bg-white dark:bg-zinc-900 rounded-2xl border border-zinc-200 dark:border-zinc-800 p-5 shadow-2xs lg:col-span-2">
          <div className="flex items-center justify-between mb-4">
            <h3 className="text-sm font-bold text-zinc-900 dark:text-white">
              Active Production Orders
            </h3>
            <span className="text-xs font-semibold text-zinc-500">
              {activeOrders} In Progress / Released
            </span>
          </div>

          <div className="space-y-3">
            {isLoading && (
              <div className="p-6 w-full"><TableSkeleton columns={4} rows={3} /></div>
            )}
            {!isLoading && schedules.filter(s => {
              const st = (s.status || '').toUpperCase()
              return st === 'IN_PROGRESS' || st === 'IN PROGRESS' || st === 'RELEASED'
            }).length === 0 && (
              <div className="py-12 text-center text-xs text-zinc-400 bg-zinc-50 dark:bg-zinc-800/40 rounded-xl border border-zinc-200/60 dark:border-zinc-800">
                No active production lines running currently. Release a production order to begin.
              </div>
            )}
            {schedules
              .filter(s => {
                const st = (s.status || '').toUpperCase()
                return st === 'IN_PROGRESS' || st === 'IN PROGRESS' || st === 'RELEASED'
              })
              .map((line) => {
                const prod = Number(line.producedQuantity) || 0
                const target = Number(line.plannedQuantity) || 1
                const progress = Math.min(100, Math.round((prod / target) * 100))
                const productName = line.bom?.name || line.product || line.productionOrderNo || 'Production Order'

                return (
                  <div
                    key={line.id}
                    className="p-4 rounded-xl border border-zinc-200/80 dark:border-zinc-800 bg-zinc-50/50 dark:bg-zinc-800/40 space-y-2.5"
                  >
                    <div className="flex items-center justify-between">
                      <div>
                        <span className="font-mono text-xs font-bold text-zinc-900 dark:text-white">
                          {line.productionOrderNo || line.id}
                        </span>
                        <p className="text-xs text-zinc-600 dark:text-zinc-400 font-medium">
                          {productName}
                        </p>
                      </div>
                      <span className="text-[10px] font-bold px-2.5 py-0.5 rounded-full bg-blue-50 dark:bg-blue-950/40 text-blue-700 dark:text-blue-400 border border-blue-200/60">
                        {line.status}
                      </span>
                    </div>

                    <div className="space-y-1">
                      <div className="flex justify-between text-xs text-zinc-500">
                        <span>Output Progress: {prod} / {target} units</span>
                        <span className="font-mono font-bold text-zinc-700 dark:text-zinc-300">{progress}%</span>
                      </div>
                      <div className="w-full bg-zinc-200 dark:bg-zinc-700 rounded-full h-2">
                        <div
                          className={`h-2 rounded-full transition-all duration-300 ${progress === 100 ? 'bg-emerald-500' : 'bg-primary'}`}
                          style={{ width: `${progress}%` }}
                        />
                      </div>
                    </div>
                  </div>
                )
              })}
          </div>
        </div>

        {/* Order Pipeline & Status Summary */}
        <div className="bg-white dark:bg-zinc-900 rounded-2xl border border-zinc-200 dark:border-zinc-800 p-5 shadow-2xs space-y-4">
          <h3 className="text-sm font-bold text-zinc-900 dark:text-white">
            Manufacturing Status Breakdown
          </h3>

          <div className="space-y-3 text-xs">
            <div className="flex items-center justify-between p-3 rounded-xl bg-zinc-50 dark:bg-zinc-800/50 border border-zinc-100 dark:border-zinc-800">
              <span className="font-semibold text-zinc-700 dark:text-zinc-300">Draft Orders</span>
              <span className="font-mono font-bold text-zinc-900 dark:text-white">{draftOrders}</span>
            </div>

            <div className="flex items-center justify-between p-3 rounded-xl bg-blue-50/60 dark:bg-blue-950/30 border border-blue-100 dark:border-blue-900/40 text-blue-700 dark:text-blue-400">
              <span className="font-semibold">In Progress / Released</span>
              <span className="font-mono font-bold">{activeOrders}</span>
            </div>

            <div className="flex items-center justify-between p-3 rounded-xl bg-emerald-50/60 dark:bg-emerald-950/30 border border-emerald-100 dark:border-emerald-900/40 text-emerald-700 dark:text-emerald-400">
              <span className="font-semibold">Completed Orders</span>
              <span className="font-mono font-bold">{completedOrders}</span>
            </div>

            <div className="flex items-center justify-between p-3 rounded-xl bg-purple-50/60 dark:bg-purple-950/30 border border-purple-100 dark:border-purple-900/40 text-purple-700 dark:text-purple-400">
              <span className="font-semibold">Total Planned Units</span>
              <span className="font-mono font-bold">{totalPlanned}</span>
            </div>
          </div>

          <div className="pt-2">
            <Link
              to={companyId ? `/company/${companyId}/manufacturing/production` : '/manufacturing/production'}
              className="w-full py-2 px-3 rounded-xl border border-zinc-200 dark:border-zinc-700 hover:bg-zinc-50 dark:hover:bg-zinc-800 text-xs font-semibold text-zinc-700 dark:text-zinc-300 flex items-center justify-center gap-1 transition-colors"
            >
              <span>View All Production Schedules</span>
              <ArrowUpRight size={13} />
            </Link>
          </div>
        </div>
      </div>
    </div>
  )
}
