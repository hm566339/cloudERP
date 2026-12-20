import React, { useEffect, useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  BookOpen,
  ChevronDown,
  ChevronRight,
  FileText,
  Folder,
  FolderOpen,
  Lock,
  Search,
  AlertCircle,
} from 'lucide-react';
import { useAppSelector } from '../../../app/hooks';
import { selectCurrentCompany } from '../../auth/authSlice';
import { SettingsLayout, SettingsPageHeader } from '../../../components/settings/shared';
import SettingsNavbar from '../../../components/settings/SettingsNavbar';
import MarkdownRenderer from '../../../components/common/MarkdownRenderer';
import userManualApi from '../../super-admin/api/userManualApi';

function findFirstFile(folders) {
  for (const folder of folders || []) {
    if (folder.files && folder.files.length > 0) {
      return { file: folder.files[0], folder };
    }
    const nested = findFirstFile(folder.children || []);
    if (nested) return nested;
  }
  return null;
}

function filterTree(folders, query) {
  if (!query.trim()) return folders || [];
  const q = query.trim().toLowerCase();
  const result = [];
  for (const folder of folders || []) {
    const folderMatch = folder.name?.toLowerCase().includes(q);
    const matchingFiles = (folder.files || []).filter(
      (f) =>
        f.title?.toLowerCase().includes(q) ||
        f.summary?.toLowerCase().includes(q) ||
        f.contentMarkdown?.toLowerCase().includes(q)
    );
    const matchingChildren = filterTree(folder.children || [], query);
    if (folderMatch || matchingFiles.length > 0 || matchingChildren.length > 0) {
      result.push({
        ...folder,
        files: folderMatch ? folder.files : matchingFiles,
        children: matchingChildren,
      });
    }
  }
  return result;
}

export default function UserManualGuidePage() {
  const { companyId: paramCompanyId } = useParams();
  const currentCompany = useAppSelector(selectCurrentCompany);
  const companyId = paramCompanyId || currentCompany?.id || currentCompany?.companyId;

  const [tree, setTree] = useState({ folders: [], totalFolders: 0, totalFiles: 0 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [searchQuery, setSearchQuery] = useState('');
  const [expandedFolders, setExpandedFolders] = useState({});
  const [selectedFile, setSelectedFile] = useState(null);
  const [selectedFolder, setSelectedFolder] = useState(null);

  useEffect(() => {
    let active = true;
    async function load() {
      setLoading(true);
      setError(null);
      try {
        const data = await userManualApi.getCompanyGuide(companyId);
        if (!active) return;
        const folders = Array.isArray(data?.folders) ? data.folders : [];
        setTree({
          folders,
          totalFolders: data?.totalFolders ?? folders.length,
          totalFiles: data?.totalFiles ?? 0,
        });
        const initExpanded = {};
        folders.forEach((f) => {
          initExpanded[f.id] = true;
        });
        setExpandedFolders(initExpanded);
        const first = findFirstFile(folders);
        if (first) {
          setSelectedFile(first.file);
          setSelectedFolder(first.folder);
        }
      } catch (err) {
        if (!active) return;
        setError(err?.response?.data?.message || err?.message || 'Could not load User Manual Guide');
      } finally {
        if (active) setLoading(false);
      }
    }
    load();
    return () => {
      active = false;
    };
  }, [companyId]);

  const filteredFolders = useMemo(() => filterTree(tree.folders, searchQuery), [tree.folders, searchQuery]);

  const toggleFolder = (folderId) => {
    setExpandedFolders((prev) => ({ ...prev, [folderId]: !prev[folderId] }));
  };

  const renderFolderNode = (folder, depth = 0) => {
    const isExpanded = Boolean(expandedFolders[folder.id]) || Boolean(searchQuery.trim());
    return (
      <div key={folder.id} className="select-none">
        <button
          type="button"
          onClick={() => toggleFolder(folder.id)}
          className="w-full flex items-center gap-1.5 py-1.5 pr-2 rounded-md text-left text-xs font-medium text-[var(--color-text-primary)] hover:bg-[var(--color-surface-2)] transition-colors"
          style={{ paddingLeft: `${depth * 14 + 8}px` }}
        >
          {isExpanded ? <ChevronDown size={13} className="shrink-0" /> : <ChevronRight size={13} className="shrink-0" />}
          {isExpanded ? <FolderOpen size={14} className="shrink-0 text-[var(--color-primary)]" /> : <Folder size={14} className="shrink-0 text-[var(--color-text-muted)]" />}
          <span className="truncate">{folder.name}</span>
        </button>
        {isExpanded && (
          <div className="mt-0.5 space-y-0.5">
            {(folder.children || []).map((child) => renderFolderNode(child, depth + 1))}
            {(folder.files || []).map((file) => {
              const isSelected = selectedFile?.id === file.id;
              return (
                <button
                  key={file.id}
                  type="button"
                  onClick={() => {
                    setSelectedFile(file);
                    setSelectedFolder(folder);
                  }}
                  className={`w-full flex items-center gap-1.5 py-1.5 pr-2 rounded-lg text-left text-xs transition-colors ${
                    isSelected
                      ? 'bg-[var(--color-primary)] text-white font-semibold shadow-2xs'
                      : 'text-[var(--color-text-secondary)] hover:bg-[var(--color-surface-2)] hover:text-[var(--color-text-primary)]'
                  }`}
                  style={{ paddingLeft: `${(depth + 1) * 14 + 14}px` }}
                >
                  <FileText size={13} className="shrink-0" />
                  <span className="truncate">{file.title}</span>
                </button>
              );
            })}
          </div>
        )}
      </div>
    );
  };

  return (
    <SettingsLayout activeTab="guide" showNavbar={false}>
      <div className="md:hidden">
        <div className="max-w-lg mx-auto rounded-none border border-[var(--color-border)] bg-[var(--color-surface)] p-3">
          <div className="w-10 h-10 mb-3 rounded-xl bg-[var(--color-surface-2)] text-[var(--color-primary)] flex items-center justify-center">
            <BookOpen size={20} />
          </div>
          <h1 className="text-base font-bold text-[var(--color-text-primary)]">User Guide &amp; Flowcharts</h1>
          <p className="mt-2 text-sm text-[var(--color-text-secondary)]">
            The ERP &amp; CRM User Guide and flowcharts are designed for desktop screens. Open this page on a larger screen to view the full documentation.
          </p>
          <div className="mt-4 flex flex-wrap gap-2">
            <Link
              to={companyId ? `/company/${companyId}/settings` : '/settings/general'}
              className="inline-flex items-center justify-center rounded-lg bg-[var(--color-primary)] px-3 py-2 text-xs font-semibold text-white hover:opacity-90"
            >
              Company Settings
            </Link>
            <Link
              to={companyId ? `/company/${companyId}/dashboard` : '/dashboard'}
              className="inline-flex items-center justify-center rounded-lg border border-[var(--color-border)] px-3 py-2 text-xs font-semibold text-[var(--color-text-primary)] hover:bg-[var(--color-surface-2)]"
            >
              Dashboard
            </Link>
          </div>
        </div>
      </div>

      <SettingsNavbar activeTab="guide" className="hidden md:block" />
      <div className="hidden md:block">
        <SettingsPageHeader
          title="ERP & CRM User Guide"
          description="Read-only module-by-module System Default User Manual synced for your company workspace."
          actions={
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-[var(--color-surface-2)] text-[var(--color-text-secondary)] border border-[var(--color-border)]">
              <Lock size={12} />
              Read-Only Guide
            </span>
          }
        />
      </div>

      {error && (
        <div className="hidden md:flex px-3 py-2 border-b border-red-500/30 bg-red-500/10 text-red-600 dark:text-red-400 text-xs items-center gap-2">
          <AlertCircle size={15} />
          <span>{error}</span>
        </div>
      )}

      <div className="hidden md:grid grid-cols-1 lg:grid-cols-12 gap-0 divide-y lg:divide-y-0 lg:divide-x divide-[var(--color-border)] border-b border-[var(--color-border)] min-h-[520px] lg:h-[calc(100vh-14.5rem)] min-w-0">
        {/* Read-Only Folder Tree */}
        <aside className="lg:col-span-4 xl:col-span-3 bg-[var(--color-surface)] rounded-none p-3 flex flex-col min-h-0 min-w-0 max-h-[340px] lg:max-h-none lg:h-full overflow-hidden">
          <div className="relative mb-2.5 shrink-0">
            <Search size={14} className="absolute left-3 top-1/2 -translate-y-1/2 text-[var(--color-text-muted)]" />
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Search guide topics..."
              className="w-full pl-8 pr-3 py-1.5 text-xs rounded-md border border-[var(--color-border)] bg-[var(--color-surface-2)] text-[var(--color-text-primary)] focus:outline-none focus:border-[var(--color-primary)]"
            />
          </div>

          <div className="flex-1 min-h-0 overflow-y-auto space-y-1 pr-1">
            {loading ? (
              <div className="p-3 text-xs text-[var(--color-text-muted)]">Loading guide...</div>
            ) : filteredFolders.length === 0 ? (
              <div className="p-3 text-xs text-[var(--color-text-muted)]">No matching guide topics found.</div>
            ) : (
              filteredFolders.map((folder) => renderFolderNode(folder, 0))
            )}
          </div>
        </aside>

        {/* Read-Only Document Viewer */}
        <article className="lg:col-span-8 xl:col-span-9 bg-[var(--color-surface)] rounded-none p-4 min-h-0 min-w-0 max-w-full lg:h-full overflow-y-auto overflow-x-hidden">
          {!selectedFile ? (
            <div className="h-full flex flex-col items-center justify-center text-center p-6 text-[var(--color-text-muted)]">
              <BookOpen size={32} className="mb-2.5 opacity-40" />
              <p className="text-sm font-semibold text-[var(--color-text-primary)]">Select a Manual Topic</p>
              <p className="text-xs mt-1 max-w-md">
                Browse any module folder on the left to read step-by-step workflows, system defaults, and troubleshooting tips.
              </p>
            </div>
          ) : (
            <div className="space-y-3 min-w-0 max-w-full">
              <div className="pb-3 border-b border-[var(--color-border)]">
                <div className="flex flex-wrap items-center gap-2 text-[11px] text-[var(--color-text-muted)] mb-1.5">
                  <span className="font-semibold text-[var(--color-primary)]">
                    {selectedFile.modulePath || selectedFolder?.name || 'User Manual'}
                  </span>
                  <span>•</span>
                  <span>v{selectedFile.version || 1}</span>
                </div>
                <h2 className="text-lg font-bold text-[var(--color-text-primary)]">{selectedFile.title}</h2>
                {selectedFile.summary && (
                  <p className="text-xs text-[var(--color-text-secondary)] mt-1">{selectedFile.summary}</p>
                )}
              </div>

              <div className="min-w-0 max-w-full">
                <MarkdownRenderer content={selectedFile.contentMarkdown || ''} />
              </div>
            </div>
          )}
        </article>
      </div>
    </SettingsLayout>
  );
}
