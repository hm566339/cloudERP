/**
 * @deprecated Legacy Axios re-export and helper wrappers.
 * Prefer `apiClient` from `../api/common/client` or RTK Query endpoints in `../api/common/baseApi`.
 */
import apiClient from '../api/common/client'
import { getActiveCompanyId, isOwnerOrSystemAdminUser } from '../api/common/roleCompanyContext'

export const API = apiClient
export default apiClient

export const getCompanies = async (page = 0, pageSize = 10, search = '') => {
 const params = { page, pageSize }
 if (search?.trim()) params.search = search.trim()
 const { data } = await API.get('/api/sso/company', { params })
 return data
}

/**
 * Fetch a single company by UUID
 */
export const getCompanyById = async (id) => {
 const { data } = await API.get(`/api/sso/company/${id}`)
 return data
}

/**
 * Fetch finance dashboard for a company
 */
export const getFinanceDashboard = async (companyId) => {
  const isPrivileged = isOwnerOrSystemAdminUser();
  const effectiveCompanyId = companyId || getActiveCompanyId();
  const params = {};
  if (isPrivileged && effectiveCompanyId) {
    params.companyId = effectiveCompanyId;
  }
  const { data } = await API.get('/api/dashboard/finance', {
    params,
  });
  return data;
};
