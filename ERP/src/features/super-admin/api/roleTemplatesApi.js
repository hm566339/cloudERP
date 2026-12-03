import apiClient from '../../../api/common/client.js';

const BASE = '/api/sso/admin/role-templates';

const unwrap = (res) => res?.data?.data ?? res?.data ?? res;

export const roleTemplatesApi = {
  list: async () => unwrap(await apiClient.get(BASE)),
  listPermissions: async () => unwrap(await apiClient.get(`${BASE}/permissions`)),
  createPermission: async (payload) => unwrap(await apiClient.post(`${BASE}/permissions`, payload)),
  create: async (payload) => unwrap(await apiClient.post(BASE, payload)),
  update: async (id, payload) => unwrap(await apiClient.put(`${BASE}/${id}`, payload)),
  toggleActive: async (id) => unwrap(await apiClient.patch(`${BASE}/${id}/toggle-active`)),
  remove: async (id) => unwrap(await apiClient.delete(`${BASE}/${id}`)),
  syncAll: async () => unwrap(await apiClient.post(`${BASE}/sync-all`)),
};

export default roleTemplatesApi;
