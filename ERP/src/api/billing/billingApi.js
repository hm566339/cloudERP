import apiClient from '../common/client';

/** GET /api/sso/billing/v1/plans (public) */
export const getPublicBillingPlans = async () => {
  const response = await apiClient.get('/api/sso/billing/v1/plans');
  return response.data;
};

/** POST /api/sso/billing/v1/trial/start (public) */
export const startFreeTrial = async (data) => {
  const response = await apiClient.post('/api/sso/billing/v1/trial/start', data);
  return response.data;
};

/** POST /api/sso/billing/v1/checkout/create-order (public / authenticated) */
export const createBillingCheckoutOrder = async (data) => {
  const response = await apiClient.post('/api/sso/billing/v1/checkout/create-order', data);
  return response.data;
};

/** POST /api/sso/billing/v1/checkout/verify (public / authenticated) */
export const verifyBillingCheckout = async (data) => {
  const response = await apiClient.post('/api/sso/billing/v1/checkout/verify', data);
  return response.data;
};

/** POST /api/sso/billing/v1/enterprise/inquiry (public) */
export const submitEnterpriseInquiry = async (data) => {
  const response = await apiClient.post('/api/sso/billing/v1/enterprise/inquiry', data);
  return response.data;
};
