import { clsx, type ClassValue } from 'clsx';
import { twMerge } from 'tailwind-merge';

export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs));
}

const relativeFormat = new Intl.RelativeTimeFormat('ko', { numeric: 'always' });
const fallbackDateFormat = new Intl.DateTimeFormat('ko-KR', { month: 'long', day: 'numeric' });

/**
 * "5분 전 / 3시간 후" 식 상대 시각. 과거·미래 모두 다룬다.
 * 일주일을 넘으면 상대 표기가 오히려 흐려져 날짜로 돌아간다.
 */
export function formatRelativeTime(iso: string): string {
  const diffMinutes = Math.round((Date.parse(iso) - Date.now()) / 60_000);
  if (Math.abs(diffMinutes) < 1) return '방금 전';
  if (Math.abs(diffMinutes) < 60) return relativeFormat.format(diffMinutes, 'minute');
  const diffHours = Math.round(diffMinutes / 60);
  if (Math.abs(diffHours) < 24) return relativeFormat.format(diffHours, 'hour');
  const diffDays = Math.round(diffHours / 24);
  if (Math.abs(diffDays) <= 7) return relativeFormat.format(diffDays, 'day');
  return fallbackDateFormat.format(new Date(iso));
}
