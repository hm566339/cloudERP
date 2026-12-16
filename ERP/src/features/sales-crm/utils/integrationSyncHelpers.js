/**
 * Pure date preset & 24-hour window validation helpers for Marketplace Integration Sync
 * (e.g., TradeIndia my_inquiry.html enforces a strict <= 24-hour window).
 */

export const formatLocalDate = (dateObj = new Date()) => {
  const year = dateObj.getFullYear();
  const month = String(dateObj.getMonth() + 1).padStart(2, '0');
  const day = String(dateObj.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
};

export const getSyncPresetRange = (preset, now = new Date()) => {
  const today = formatLocalDate(now);
  if (preset === 'last24h') {
    const yesterdayDate = new Date(now);
    yesterdayDate.setDate(yesterdayDate.getDate() - 1);
    return {
      fromDate: formatLocalDate(yesterdayDate),
      toDate: today,
    };
  }
  return {
    fromDate: today,
    toDate: today,
  };
};

export const validateSyncDateRange = (fromDate, toDate) => {
  if (!fromDate || !toDate) {
    return {
      valid: false,
      error: 'Please select both From Date and To Date.',
    };
  }

  const fromMs = Date.parse(`${fromDate}T00:00:00Z`);
  const toMs = Date.parse(`${toDate}T00:00:00Z`);
  if (Number.isNaN(fromMs) || Number.isNaN(toMs)) {
    return {
      valid: false,
      error: 'Invalid date format. Expected YYYY-MM-DD.',
    };
  }

  const diffDays = Math.round((toMs - fromMs) / 86_400_000);
  if (diffDays < 0) {
    return {
      valid: false,
      error: 'From Date cannot be after To Date.',
    };
  }

  if (diffDays > 1) {
    return {
      valid: false,
      error:
        'Maximum 24-hour window allowed per sync (at most 1 day between From Date and To Date). To sync multiple days, run each 24-hour window separately.',
    };
  }

  return {
    valid: true,
    error: null,
    diffDays,
  };
};

export const buildIntegrationSyncQueryParams = ({ fromDate, toDate, date } = {}) => {
  const params = {};
  if (date) params.date = date;
  if (fromDate) params.fromDate = fromDate;
  if (toDate) params.toDate = toDate;
  return params;
};
