import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { fullName, initials, levelLabel, modeLabel, place, timeAgo } from './format';

describe('labels', () => {
  it('turns API enum values into readable labels', () => {
    expect(levelLabel('INTERMEDIATE')).toBe('Intermediate');
    expect(modeLabel('IN_PERSON')).toBe('In person');
  });

  it('falls back to the raw value for anything unknown', () => {
    expect(levelLabel('GURU')).toBe('GURU');
  });
});

describe('names', () => {
  const ann = { firstName: 'ann', lastName: 'Perera' };

  it('joins first and last name, skipping missing parts', () => {
    expect(fullName(ann)).toBe('ann Perera');
    expect(fullName({ firstName: 'Ben' })).toBe('Ben');
    expect(fullName(null)).toBe('');
  });

  it('builds upper-case initials', () => {
    expect(initials(ann)).toBe('AP');
  });

  it('joins place names with commas, skipping blanks', () => {
    expect(place('Kandy', '', 'Sri Lanka')).toBe('Kandy, Sri Lanka');
  });
});

describe('timeAgo', () => {
  const NOW = new Date('2026-06-15T12:00:00Z');
  // The app formats with the browser's language, so build the expected text the same way
  const relative = new Intl.RelativeTimeFormat(undefined, { numeric: 'auto' });

  beforeEach(() => {
    vi.useFakeTimers(); // freeze the clock so "now" is the same on every run
    vi.setSystemTime(NOW);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  const ago = (ms) => new Date(NOW.getTime() - ms).toISOString();

  it('says "just now" for the last minute', () => {
    expect(timeAgo(ago(30_000))).toBe('just now');
  });

  it('uses minutes, hours and days for the last week', () => {
    expect(timeAgo(ago(5 * 60_000))).toBe(relative.format(-5, 'minute'));
    expect(timeAgo(ago(3 * 3_600_000))).toBe(relative.format(-3, 'hour'));
    expect(timeAgo(ago(2 * 86_400_000))).toBe(relative.format(-2, 'day'));
  });

  it('shows a date for anything older than a week', () => {
    const tenDaysAgo = ago(10 * 86_400_000);
    expect(timeAgo(tenDaysAgo)).not.toMatch(/ago/);
    expect(timeAgo(tenDaysAgo)).toContain('2026');
  });

  it('returns an empty string when there is no date', () => {
    expect(timeAgo(null)).toBe('');
  });
});
