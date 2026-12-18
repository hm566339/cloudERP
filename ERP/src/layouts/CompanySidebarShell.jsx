import React from "react";
import { X } from "lucide-react";

export default function CompanySidebarShell({
  desktopSidebarOpen,
  mobileSidebarOpen,
  closeMobile,
  sidebarContent,
}) {
  return (
    <>
      {/* ── Desktop Sidebar ── */}
      <aside
        className={`hidden lg:flex flex-col bg-[var(--color-sidebar-bg)] border-r border-[var(--color-border)] fixed top-0 bottom-0 left-0 z-20 transition-transform duration-large ease-move overscroll-contain ${desktopSidebarOpen ? 'translate-x-0' : '-translate-x-full'}`}
        style={{ width: 'var(--sidebar-width)' }}
      >
        {sidebarContent}
      </aside>

      {/* ── Mobile Sidebar Overlay ── */}
      {mobileSidebarOpen && (
        <>
          <div aria-hidden="true"
            className="fixed inset-0 bg-zinc-900/40 backdrop-blur-xs z-30 lg:hidden"
            onClick={() => closeMobile()}
          />
          <aside
            className="fixed top-0 bottom-0 left-0 z-40 flex flex-col bg-[var(--color-sidebar-bg)] border-r border-[var(--color-border)] animate-slide-in-right lg:hidden shadow-xl overscroll-contain max-w-[85vw]"
            style={{ width: 'var(--sidebar-width)' }}
          >
            <div className="absolute top-3 right-3">
              <button
                onClick={() => closeMobile()}
                className="p-1.5 rounded-lg hover:bg-zinc-100 text-zinc-500 transition-colors duration-micro ease-enter"
                aria-label="Close sidebar"
              >
                <X size={18} />
              </button>
            </div>
            {sidebarContent}
          </aside>
        </>
      )}

    </>
  );
}
