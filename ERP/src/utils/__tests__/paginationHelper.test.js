import test from 'node:test';
import assert from 'node:assert/strict';
import { extractPaginationMeta } from '../paginationHelper.js';
import { unwrapResponseByContract } from '../../api/common/baseApi.js';

test('extractPaginationMeta preserves totalElements=52 and totalPages=6 when pageSize changes from 100 to 10 on baseApi-unwrapped array', () => {
  // Simulate backend ApiResponse.paginated(...) with 52 total leads, page=0, size=10
  const tenRows = Array.from({ length: 10 }, (_, idx) => ({ id: `lead-${idx + 1}` }));
  const rawBackendResponse = {
    success: true,
    message: 'Leads fetched',
    data: tenRows,
    pagination: {
      page: 0,
      size: 10,
      totalElements: 52,
      totalPages: 6,
      hasNext: true,
      hasPrevious: false,
    },
  };

  const unwrapped = unwrapResponseByContract('/api/crm/leads', rawBackendResponse);
  assert.equal(Array.isArray(unwrapped), true);
  assert.equal(unwrapped.length, 10);
  assert.equal(unwrapped._pageInfo.totalElements, 52);

  const meta = extractPaginationMeta(unwrapped, unwrapped.length, 10);
  assert.deepEqual(meta, {
    totalElements: 52,
    totalPages: 6,
  });

  // Page 1 (0-based 0) with pageSize=10 and totalPages=6 -> Next button enabled (1 < 6)
  const displayPage = 1;
  assert.equal(displayPage < meta.totalPages, true);
});

test('extractPaginationMeta handles raw Spring Page, data.pagination, and fallbackLength', () => {
  const springPage = {
    content: Array.from({ length: 10 }, (_, i) => ({ id: i })),
    totalElements: 52,
    totalPages: 6,
  };
  assert.deepEqual(extractPaginationMeta(springPage, 10, 10), {
    totalElements: 52,
    totalPages: 6,
  });

  const wrappedPagination = {
    data: Array.from({ length: 10 }, (_, i) => ({ id: i })),
    pagination: { totalElements: 52 },
  };
  assert.deepEqual(extractPaginationMeta(wrappedPagination, 10, 10), {
    totalElements: 52,
    totalPages: 6,
  });

  const plainArray = [{ id: 1 }, { id: 2 }, { id: 3 }];
  assert.deepEqual(extractPaginationMeta(plainArray, plainArray.length, 10), {
    totalElements: 3,
    totalPages: 1,
  });
});

test('extractPaginationMeta preserves 0 totalElements without falling back to non-zero fallback', () => {
  const emptyPage = [];
  emptyPage._pageInfo = { totalElements: 0, totalPages: 1 };
  assert.deepEqual(extractPaginationMeta(emptyPage, 5, 10), {
    totalElements: 0,
    totalPages: 1,
  });
});

test('extractPaginationMeta handles account-main paginationResponse envelopes', () => {
  const topLevel = {
    data: [{ id: '1' }],
    paginationResponse: { totalElements: 52, totalPages: 6 },
  };
  assert.deepEqual(extractPaginationMeta(topLevel, 1, 10), {
    totalElements: 52,
    totalPages: 6,
  });

  const nested = {
    data: {
      data: [{ id: '1' }],
      paginationResponse: { totalElements: 35, totalPages: 4 },
    },
  };
  assert.deepEqual(extractPaginationMeta(nested, 1, 10), {
    totalElements: 35,
    totalPages: 4,
  });
});

test('extractPaginationMeta computes totalPages for OrgCompaniesView and HrResourceTab _pageInfo shapes', () => {
  const companiesData = Array.from({ length: 10 }, (_, i) => ({ id: `c-${i}` }));
  companiesData._pageInfo = { totalElements: 52 };
  assert.deepEqual(extractPaginationMeta(companiesData, companiesData.length, 10), {
    totalElements: 52,
    totalPages: 6,
  });

  const hrListRes = Array.from({ length: 10 }, (_, i) => ({ id: `e-${i}` }));
  hrListRes._pageInfo = { totalElements: 52, totalPages: 6, page: 1, size: 10 };
  assert.deepEqual(extractPaginationMeta(hrListRes, hrListRes.length, 10), {
    totalElements: 52,
    totalPages: 6,
  });
});
