import { baseApi } from '../../../api/common/baseApi.js';

export const themeApi = baseApi.enhanceEndpoints({
  addTagTypes: ['OrganizationAppearance'],
}).injectEndpoints({
  endpoints: (builder) => ({
    /**
     * GET /api/sso/organization/appearance
     * Retrieves the persistent appearance configuration for the active organization.
     */
    getOrganizationAppearance: builder.query({
      query: (arg) => {
        let params = undefined;
        let headers = undefined;
        const orgId = typeof arg === 'string' ? arg : arg?.organizationId;
        if (orgId) {
          params = { organizationId: orgId };
          headers = { 'X-Organization-Id': orgId };
        }
        return {
          url: '/api/sso/organization/appearance',
          method: 'GET',
          params,
          headers,
        };
      },
      providesTags: ['OrganizationAppearance'],
      transformResponse: (response) => response?.data || response,
    }),

    /**
     * PUT /api/sso/organization/appearance
     * Persists updated appearance settings for the active organization.
     * Enforces organization OWNER, ADMIN, or SYSTEM_ADMIN privileges on the server.
     */
    updateOrganizationAppearance: builder.mutation({
      query: (settings) => {
        const orgId = settings?.organizationId || settings?.orgId;
        return {
          url: '/api/sso/organization/appearance',
          method: 'PUT',
          data: settings,
          headers: orgId ? { 'X-Organization-Id': orgId } : undefined,
        };
      },
      invalidatesTags: ['OrganizationAppearance'],
      transformResponse: (response) => response?.data || response,
    }),

    /**
     * POST /api/sso/organization/appearance/reset
     * Resets organization appearance to the default Sage Nature palette.
     */
    resetOrganizationAppearance: builder.mutation({
      query: () => ({
        url: '/api/sso/organization/appearance/reset',
        method: 'POST',
      }),
      invalidatesTags: ['OrganizationAppearance'],
      transformResponse: (response) => response?.data || response,
    }),

    /**
     * POST /api/sso/organization/appearance/upload-asset
     * Uploads organization branding assets (light logo, dark logo, favicon).
     */
    uploadAppearanceAsset: builder.mutation({
      query: ({ file, assetType, organizationId }) => {
        const formData = new FormData();
        formData.append('file', file);
        if (assetType) formData.append('assetType', assetType);
        if (organizationId) formData.append('organizationId', organizationId);

        return {
          url: '/api/sso/organization/appearance/upload-asset',
          method: 'POST',
          data: formData,
        };
      },
      invalidatesTags: ['OrganizationAppearance'],
      transformResponse: (response) => response?.data || response,
    }),
  }),
  overrideExisting: false,
});

export const {
  useGetOrganizationAppearanceQuery,
  useUpdateOrganizationAppearanceMutation,
  useResetOrganizationAppearanceMutation,
  useUploadAppearanceAssetMutation,
} = themeApi;
