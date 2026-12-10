import type { ApplicationStatus, ExperienceBucket, InterviewMode, InterviewStatus, Recommendation, Role, TemplatePurpose, VerificationStatus } from './types';

export const APPLICATION_STATUSES: { value: ApplicationStatus; label: string }[] = [
  { value: 'NEW', label: 'Applied' },
  { value: 'UNDER_REVIEW', label: 'Phone Review' },
  { value: 'SHORTLISTED', label: 'Shortlisted' },
  { value: 'INTERVIEW_SCHEDULED', label: 'Interview Scheduled' },
  { value: 'INTERVIEW_COMPLETED', label: 'Interview Completed' },
  { value: 'SELECTED', label: 'Selected' },
  { value: 'JOINED', label: 'Joined' },
  { value: 'NOT_JOINED', label: 'Not Joined' },
  { value: 'ON_HOLD', label: 'On Hold' },
  { value: 'REJECTED', label: 'Rejected' },
  { value: 'NOT_INTERESTED', label: 'Not Interested' },
  { value: 'EXITED', label: 'Exit' },
];

/** Statuses without a final decision (not selected, rejected or joined), as a list filter value. */
/** Where a candidate heard about the job. The Google Form script offers the same list. */
export const HIRING_SOURCES = ['Indeed', 'Man Power Agencies', 'Street Boards', 'Paper Advertisements', 'Social Media', 'Nithra Jobs', 'Others'];

export const PENDING_STATUSES = 'NEW,UNDER_REVIEW,SHORTLISTED,INTERVIEW_SCHEDULED,INTERVIEW_COMPLETED,ON_HOLD';

export const ROLES: { value: Role; label: string; hint: string }[] = [
  { value: 'ADMIN', label: 'HR Admin', hint: 'Everything, including users, settings, templates and the audit log' },
  { value: 'HR', label: 'HR Executive', hint: 'Candidates, statuses, ratings, interviews, communication and reports' },
  { value: 'INTERVIEWER', label: 'Interviewer', hint: 'Only their assigned interviews, a limited candidate summary and feedback' },
];

export const RECOMMENDATIONS: { value: Recommendation; label: string }[] = [
  { value: 'STRONGLY_RECOMMEND', label: 'Strongly recommend' },
  { value: 'RECOMMEND', label: 'Recommend' },
  { value: 'NEUTRAL', label: 'Neutral' },
  { value: 'NOT_RECOMMENDED', label: 'Not recommended' },
];

export const INTERVIEW_STATUSES: { value: InterviewStatus; label: string }[] = [
  { value: 'NOT_SCHEDULED', label: 'Not Scheduled' },
  { value: 'SCHEDULED', label: 'Scheduled' },
  { value: 'COMPLETED', label: 'Completed' },
  { value: 'RESCHEDULED', label: 'Rescheduled' },
  { value: 'CANCELLED', label: 'Cancelled' },
];

export const VERIFICATION_STATUSES: { value: VerificationStatus; label: string }[] = [
  { value: 'PENDING', label: 'Pending' },
  { value: 'VERIFIED', label: 'Verified' },
];

export const EXPERIENCE_BUCKETS: { value: ExperienceBucket; label: string }[] = [
  { value: 'FRESHER', label: 'Fresher' },
  { value: 'Y0_2', label: 'Up to 2 yrs' },
  { value: 'Y2_5', label: '2–5 yrs' },
  { value: 'Y5_10', label: '5–10 yrs' },
  { value: 'Y10_PLUS', label: '10+ yrs' },
  { value: 'UNKNOWN', label: 'Not provided' },
];

export const INTERVIEW_MODES: { value: InterviewMode; label: string }[] = [
  { value: 'IN_PERSON', label: 'In person' },
  { value: 'VIDEO', label: 'Video call' },
  { value: 'PHONE', label: 'Phone' },
];

export const labelOf = <T extends string>(list: { value: T; label: string }[], v: T | null | undefined) =>
  list.find((x) => x.value === v)?.label ?? (v ? String(v) : '—');

/** Status tones. Every pill also shows its text label, so colour is never the only signal. */
export type Tone = 'blue' | 'violet' | 'aqua' | 'green' | 'red' | 'orange' | 'grey';

/** What each recruitment stage means, shown under the stage heading on the Pipeline page. */
export const STATUS_HELP: Record<ApplicationStatus, string> = {
  NEW: 'The candidate has just applied (for example through the Google Form). Nobody has looked at the application yet.',
  UNDER_REVIEW: 'HR is checking the profile and resume and talking to the candidate on the phone.',
  SHORTLISTED: 'The profile looks good. Waiting for an interview to be scheduled.',
  INTERVIEW_SCHEDULED: 'An interview is fixed for a date and time and has not happened yet.',
  INTERVIEW_COMPLETED: 'The interview is done. Waiting for the decision.',
  SELECTED: 'Chosen for the job. Waiting for the joining date.',
  JOINED: 'The candidate has joined the company.',
  NOT_JOINED: 'Was selected but did not come to join.',
  ON_HOLD: 'The decision is paused for now. The candidate is neither selected nor rejected.',
  REJECTED: 'We decided not to take this candidate.',
  NOT_INTERESTED: 'The candidate told us they do not want the job. This is their decision; Rejected is ours.',
  EXITED: 'Joined earlier and has now left the company (resigned). Only a joined candidate can be moved here.',
};

export const applicationTone: Record<ApplicationStatus, Tone> = {
  NEW: 'blue',
  UNDER_REVIEW: 'violet',
  SHORTLISTED: 'aqua',
  INTERVIEW_SCHEDULED: 'blue',
  INTERVIEW_COMPLETED: 'violet',
  SELECTED: 'green',
  JOINED: 'green',
  NOT_JOINED: 'red',
  NOT_INTERESTED: 'grey',
  EXITED: 'grey',
  ON_HOLD: 'orange',
  REJECTED: 'red',
};

export const interviewTone: Record<InterviewStatus, Tone> = {
  NOT_SCHEDULED: 'grey',
  SCHEDULED: 'blue',
  COMPLETED: 'green',
  RESCHEDULED: 'orange',
  CANCELLED: 'red',
};

/** Hex values for charts (dark-mode steps; validated categorical + status palette). */
export const toneHex: Record<Tone, string> = {
  blue: '#3987e5',
  violet: '#9085e9',
  aqua: '#199e70',
  green: '#0ca30c',
  red: '#d03b3b',
  orange: '#e08a2e',
  grey: '#6b6b66',
};

/** Fixed categorical order (never cycled) for identity series such as departments. */
export const CATEGORICAL = ['#3987e5', '#d95926', '#199e70', '#c98500', '#d55181', '#008300', '#9085e9', '#e66767'];

const dateFmt = new Intl.DateTimeFormat('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
const dateTimeFmt = new Intl.DateTimeFormat('en-IN', {
  day: '2-digit',
  month: 'short',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});
const timeFmt = new Intl.DateTimeFormat('en-IN', { hour: '2-digit', minute: '2-digit' });

/** LocalDate strings ("2026-10-20") are parsed as calendar dates, not UTC instants. */
export function fmtDate(v: string | null | undefined) {
  if (!v) return '—';
  const [y, m, d] = v.split('T')[0].split('-').map(Number);
  return dateFmt.format(new Date(y, m - 1, d));
}
export const fmtDateTime = (v: string | null | undefined) => (v ? dateTimeFmt.format(new Date(v)) : '—');
export const fmtTime = (v: string | null | undefined) => (v ? timeFmt.format(new Date(v)) : '—');

/** "Open 12 days" for a vacancy created on the given date. */
export function fmtVacancyAge(createdAt: string | null | undefined): string | null {
  if (!createdAt) return null;
  const days = Math.max(0, Math.floor((Date.now() - new Date(createdAt).getTime()) / 86_400_000));
  return days === 0 ? 'Opened today' : `Open ${days} ${days === 1 ? 'day' : 'days'}`;
}

export function vacancyAgeDays(createdAt: string | null | undefined): number {
  return createdAt ? Math.max(0, Math.floor((Date.now() - new Date(createdAt).getTime()) / 86_400_000)) : 0;
}

export function fmtRelative(v: string | null | undefined) {
  if (!v) return 'never';
  const diff = Date.now() - new Date(v).getTime();
  const min = Math.round(diff / 60000);
  if (min < 1) return 'just now';
  if (min < 60) return `${min} min ago`;
  const h = Math.round(min / 60);
  if (h < 24) return `${h} h ago`;
  const d = Math.round(h / 24);
  return d < 30 ? `${d} d ago` : fmtDate(v);
}

export function fmtExperience(v: number | null | undefined) {
  if (v === null || v === undefined) return '—';
  if (Number(v) === 0) return 'Fresher';
  return `${Number(v)} yr${Number(v) === 1 ? '' : 's'}`;
}

export function initials(name: string | null | undefined) {
  if (!name) return '?';
  const parts = name.trim().split(/\s+/);
  return ((parts[0]?.[0] ?? '') + (parts.length > 1 ? parts[parts.length - 1][0] : '')).toUpperCase();
}

export const fmtNumber = (n: number) => new Intl.NumberFormat('en-IN').format(n);

/**
 * Adds thousand separators (Indian style: 40,000 and 1,50,000) to every whole number of four or more digits in
 * free text such as "40000", "Rs 35000 - 40000 per month" or "25000.50". Existing commas between digits are
 * redone, so it is safe to run on text that is already formatted.
 */
/** Age in completed years on `today` for a YYYY-MM-DD date of birth; null when missing, invalid or in the future. */
export function ageOf(dateOfBirth: string | null | undefined, today = new Date()): number | null {
  const m = dateOfBirth?.match(/^(\d{4})-(\d{2})-(\d{2})/);
  if (!m) return null;
  const [y, mo, d] = [Number(m[1]), Number(m[2]), Number(m[3])];
  let age = today.getFullYear() - y;
  if (today.getMonth() + 1 < mo || (today.getMonth() + 1 === mo && today.getDate() < d)) age--;
  return age >= 0 && age < 120 ? age : null;
}

/** "28 years" for a date of birth, or null. */
export function fmtAge(dateOfBirth: string | null | undefined): string | null {
  const age = ageOf(dateOfBirth);
  return age === null ? null : `${age} ${age === 1 ? 'year' : 'years'}`;
}

export function fmtAmounts(text: string): string {
  return text
    .replace(/(\d),(?=\d)/g, '$1')
    .replace(/(?<!\d\.?)\d{4,}(?!\d)/g, (digits) => fmtNumber(Number(digits)));
}

/** "8.4 km" (whole km from 10 km up); "—" when unknown. */
export function fmtKm(km: number | null | undefined) {
  if (km === null || km === undefined) return '—';
  return km < 10 ? `${km.toFixed(1)} km` : `${Math.round(km)} km`;
}

export function fmtBytes(n: number | null | undefined) {
  if (!n) return '';
  if (n < 1024) return `${n} B`;
  if (n < 1024 * 1024) return `${(n / 1024).toFixed(0)} KB`;
  return `${(n / 1024 / 1024).toFixed(1)} MB`;
}

/** "2026-10-20T15:30" (datetime-local value) for a Date, in the browser's time zone. */
export function toLocalInput(d: Date) {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

/** Profile Match Rating guideline bands (HR makes the final call). */
export const RATING_BANDS: { min: number; max: number; label: string; tone: Tone }[] = [
  { min: 1, max: 2, label: 'Not Suitable', tone: 'red' },
  { min: 3, max: 4, label: 'Low Match', tone: 'orange' },
  { min: 5, max: 6, label: 'Average Match', tone: 'violet' },
  { min: 7, max: 8, label: 'Good Match', tone: 'aqua' },
  { min: 9, max: 10, label: 'Excellent Match', tone: 'green' },
];

export const ratingBand = (rating: number) => RATING_BANDS.find((b) => rating >= b.min && rating <= b.max)!;

/** Message templates by purpose; interview messages need an upcoming interview. */
export const TEMPLATE_PURPOSES: { value: TemplatePurpose; label: string; needsInterview: boolean }[] = [
  { value: 'APPLICATION_ACK', label: 'Application acknowledgement', needsInterview: false },
  { value: 'INTERVIEW_INVITATION', label: 'Interview invitation', needsInterview: true },
  { value: 'INTERVIEW_REMINDER', label: 'Interview reminder', needsInterview: true },
  { value: 'SELECTION', label: 'Selection notification', needsInterview: false },
  { value: 'REJECTION', label: 'Rejection notification', needsInterview: false },
  { value: 'JOINING', label: 'Joining instructions', needsInterview: false },
];

/** Choices for "Mode of travel to office" (the Google Form offers the same list). */
export const TRAVEL_MODES = ['Own vehicle (bike / scooter)', 'Own vehicle (car)', 'Bus', 'Cycle', 'Walk', 'Other'];
