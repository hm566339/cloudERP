/**
 * Extracts consistent server-side pagination metadata from RTK Query / Axios responses,
 * including arrays unwrapped by `baseApi` (`res._pageInfo`) and `account-main`
 * `paginationResponse` envelopes.
 */
export function extractPaginationMeta(res, fallbackLength = 0, pageSize = 10) {
  const safePageSize = Math.max(1, Number(pageSize) || 10);
  const safeFallback = Math.max(0, Number(fallbackLength) || 0);

  const dataObj = res?.data && !Array.isArray(res.data) ? res.data : null;
  const nestedDataObj = dataObj?.data && !Array.isArray(dataObj.data) ? dataObj.data : null;

  const candidates = [
    res?._pageInfo,
    res?.pagination,
    res?.paginationResponse,
    res?.page,
    dataObj?.pagination,
    dataObj?.paginationResponse,
    dataObj?.page,
    nestedDataObj?.paginationResponse,
    nestedDataObj?.pagination,
    dataObj,
    res,
  ].filter((c) => c && typeof c === 'object');

  let rawTotal;
  for (const candidate of candidates) {
    const val = candidate.totalElements ?? candidate.totalCount ?? candidate.total;
    if (val !== undefined && val !== null && !Number.isNaN(Number(val))) {
      rawTotal = Number(val);
      break;
    }
  }

  const totalElements = rawTotal !== undefined ? Math.max(0, rawTotal) : safeFallback;

  let rawTotalPages;
  for (const candidate of candidates) {
    const val = candidate.totalPages;
    if (val !== undefined && val !== null && Number(val) > 0) {
      rawTotalPages = Number(val);
      break;
    }
  }

  const computedTotalPages = Math.max(1, Math.ceil(totalElements / safePageSize));
  const totalPages = rawTotalPages !== undefined ? rawTotalPages : computedTotalPages;

  return {
    totalElements,
    totalPages,
  };
}

export default extractPaginationMeta;
