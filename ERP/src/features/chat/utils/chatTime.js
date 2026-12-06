import { format } from 'date-fns';

/**
 * Parses backend chat timestamps safely.
 * communication-service stores/serializes UTC LocalDateTime without a 'Z' suffix;
 * appending 'Z' ensures browsers convert UTC to the user's local timezone (e.g. IST).
 */
export function parseChatTimestamp(dateStr) {
  if (!dateStr) return null;
  if (dateStr instanceof Date) return dateStr;
  const raw = String(dateStr).trim();
  if (!raw) return null;
  const hasZone = /([zZ]|[+-]\d{2}:?\d{2})$/.test(raw);
  const normalized = hasZone ? raw : `${raw}Z`;
  const parsed = new Date(normalized);
  return Number.isNaN(parsed.getTime()) ? new Date(raw) : parsed;
}

export function formatChatTime(dateStr, pattern = 'hh:mm a') {
  const d = parseChatTimestamp(dateStr);
  if (!d || Number.isNaN(d.getTime())) return '';
  try {
    return format(d, pattern);
  } catch {
    return '';
  }
}
