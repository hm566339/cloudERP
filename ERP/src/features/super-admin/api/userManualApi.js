import apiClient from '../../../api/common/client.js';

const ADMIN_BASE = '/api/sso/admin/user-manual';
const GUIDE_BASE = '/api/sso/user-manual/guide';

const unwrap = (res) => res?.data?.data ?? res?.data ?? res;

export const userManualApi = {
  // Platform / SystemAdmin endpoints
  getPlatformTree: async () => unwrap(await apiClient.get(`${ADMIN_BASE}/tree`)),
  createFolder: async (payload) => unwrap(await apiClient.post(`${ADMIN_BASE}/folders`, payload)),
  updateFolder: async (folderId, payload) => unwrap(await apiClient.put(`${ADMIN_BASE}/folders/${folderId}`, payload)),
  deleteFolder: async (folderId, force = false) =>
    unwrap(await apiClient.delete(`${ADMIN_BASE}/folders/${folderId}`, { params: { force } })),
  createFile: async (payload) => unwrap(await apiClient.post(`${ADMIN_BASE}/files`, payload)),
  updateFile: async (fileId, payload) => unwrap(await apiClient.put(`${ADMIN_BASE}/files/${fileId}`, payload)),
  deleteFile: async (fileId) => unwrap(await apiClient.delete(`${ADMIN_BASE}/files/${fileId}`)),
  syncAllCompanies: async (overwriteExisting = false) =>
    unwrap(await apiClient.post(`${ADMIN_BASE}/sync-all`, null, { params: { overwriteExisting } })),

  // Company / Organization Read-Only Guide endpoint
  getCompanyGuide: async (companyId) =>
    unwrap(
      await apiClient.get(GUIDE_BASE, {
        params: companyId ? { companyId } : undefined,
        headers: companyId ? { 'X-Company-Id': companyId } : undefined,
      })
    ),
};

export default userManualApi;
