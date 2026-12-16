export type Role = 'ADMIN' | 'HR' | 'INTERVIEWER';
export type ApplicationStatus =
  | 'NEW'
  | 'UNDER_REVIEW'
  | 'SHORTLISTED'
  | 'INTERVIEW_SCHEDULED'
  | 'INTERVIEW_COMPLETED'
  | 'SELECTED'
  | 'JOINED'
  | 'NOT_JOINED'
  | 'ON_HOLD'
  | 'REJECTED'
  | 'NOT_INTERESTED'
  | 'EXITED';
export type Recommendation = 'STRONGLY_RECOMMEND' | 'RECOMMEND' | 'NEUTRAL' | 'NOT_RECOMMENDED';
export type ArchiveScope = 'ACTIVE' | 'ARCHIVED' | 'ALL';
export type InterviewStatus = 'NOT_SCHEDULED' | 'SCHEDULED' | 'COMPLETED' | 'RESCHEDULED' | 'CANCELLED';
export type VerificationStatus = 'PENDING' | 'VERIFIED';
export type CandidateSource = 'GOOGLE_SHEETS' | 'MANUAL' | 'DEMO';
export type ExperienceBucket = 'FRESHER' | 'Y0_2' | 'Y2_5' | 'Y5_10' | 'Y10_PLUS' | 'UNKNOWN';
export type InterviewMode = 'IN_PERSON' | 'VIDEO' | 'PHONE';
/** JPM_RESUME: the company's own resume format, uploaded by HR only (not part of the Google Form). */
export type DocType = 'RESUME' | 'AADHAAR' | 'CERTIFICATE' | 'OTHER' | 'JPM_RESUME';

export interface User {
  id: number;
  username: string;
  fullName: string;
  email: string | null;
  mobile: string | null;
  role: Role;
  enabled: boolean;
  lastLoginAt: string | null;
  createdAt: string;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface Department {
  id: number;
  name: string;
  description: string | null;
  active: boolean;
  /** Sub-work (positions) offered in this department. */
  positions: string[];
}

export interface Requirement {
  id: number;
  departmentId: number;
  departmentName: string | null;
  position: string | null;
  needed: number;
  /** 1 = fill first; the list comes back in this order. */
  priority: number;
  /** Active selected / joined candidates in this department and sub-work. */
  hired: number;
  /** Kept pending: hiring is paused for now; it can be resumed any time. */
  pending: boolean;
  pendingReason: string | null;
  pendingBy: string | null;
  pendingSince: string | null;
  /** When the vacancy was created; null on very old records. */
  createdAt: string | null;
}

export interface CandidateListItem {
  id: number;
  candidateCode: string;
  fullName: string;
  mobile: string | null;
  email: string | null;
  departmentId: number | null;
  departmentName: string | null;
  position: string | null;
  hiringSource: string | null;
  qualification: string | null;
  experienceYears: number | null;
  applicationDate: string;
  joiningDate: string | null;
  applicationStatus: ApplicationStatus;
  interviewStatus: InterviewStatus;
  verificationStatus: VerificationStatus;
  source: CandidateSource;
  profileRating: number | null;
  ratingRemark: string | null;
  archived: boolean;
  aadhaarResult: AadhaarResult | null;
  /** Straight-line km from home to the company; null when the home or company pin is unknown. */
  homeDistanceKm: number | null;
  /** Road km by car from home to the company; null until it has been looked up. */
  homeRoadKm: number | null;
  /** Basic details all filled (not the same as verified); null outside the candidate list. */
  detailsComplete: boolean | null;
}

export type AadhaarResult = 'VERIFIED' | 'MISMATCH';
export type AadhaarMethod = 'ORIGINAL_SEEN' | 'COPY_CHECKED' | 'DIGILOCKER' | 'QR_SCANNED' | 'E_AADHAAR_SIGNED';

/** HR's manual Aadhaar check. */
export interface AadhaarCheck {
  result: AadhaarResult;
  method: AadhaarMethod;
  methodLabel: string;
  last4: string | null;
  note: string | null;
  verifiedBy: string;
  verifiedAt: string;
  otpSentTo: string | null;
  otpConfirmedAt: string | null;
}

export interface DocumentInfo {
  id: number;
  docType: DocType;
  storage: 'LOCAL' | 'DRIVE';
  fileName: string | null;
  contentType: string | null;
  sizeBytes: number | null;
  uploadedBy: string | null;
  encrypted: boolean;
  createdAt: string;
}

export interface Interview {
  id: number;
  candidateId: number;
  candidateCode: string;
  candidateName: string;
  departmentName: string | null;
  scheduledAt: string;
  durationMinutes: number;
  roundName: string;
  interviewer: string;
  mode: InterviewMode;
  location: string | null;
  status: InterviewStatus;
  remarks: string | null;
  createdBy: string | null;
  updatedAt: string;
  interviewerUsername: string | null;
  recommendation: Recommendation | null;
  feedback: string | null;
  feedbackBy: string | null;
  feedbackAt: string | null;
}

export type NoteType = 'GENERAL' | 'CALL' | 'INTERVIEW' | 'REFERENCE';

/** An HR note on a candidate (older servers send no type / reference / edit details). */
export interface InterviewReportEntry {
  question: string;
  questionTa: string | null;
  answer: string;
}

export interface InterviewReport {
  id: number;
  interviewId: number | null;
  interviewLabel: string | null;
  round: string | null;
  post: string | null;
  summary: string | null;
  entries: InterviewReportEntry[];
  answered: number;
  totalQuestions: number;
  author: string;
  createdAt: string;
}

export interface QuestionGuide {
  rounds: { key: string; title: string; focus: string; questions: string[]; questionsTa: string[] }[];
  posts: { post: string; questions: string[]; questionsTa: string[] }[];
}

export interface Remark {
  id: number;
  author: string;
  remark: string;
  type?: NoteType;
  referenceNo?: string | null;
  createdAt: string;
  editedAt?: string | null;
  editedBy?: string | null;
}

export interface Activity {
  at: string;
  actor: string;
  action: string;
  details: string | null;
}

export interface CandidateDetail {
  id: number;
  candidateCode: string;
  fullName: string;
  dateOfBirth: string | null;
  mobile: string | null;
  email: string | null;
  address: string | null;
  city: string | null;
  district: string | null;
  state: string | null;
  pincode: string | null;
  travelMode: string | null;
  currentLocation: string | null;
  /** Google Maps link (or coordinates) of the candidate's home. */
  homeMapLink: string | null;
  /** Whether a map position could be read from homeMapLink. */
  homeLocated: boolean;
  homeDistanceKm: number | null;
  /** Google Maps directions from home to the company (road distance and travel time). */
  homeDirectionsUrl: string | null;
  /** Road distance and driving time by car, and the map service that gave them (Google Maps or OpenStreetMap). */
  homeRoadKm: number | null;
  homeRoadMinutes: number | null;
  homeRoadSource: string | null;
  qualification: string | null;
  institution: string | null;
  passingYear: number | null;
  previousCompany: string | null;
  experienceYears: number | null;
  previousDesignation: string | null;
  skills: string | null;
  expectedSalary: string | null;
  departmentId: number | null;
  departmentName: string | null;
  departmentRaw: string | null;
  position: string | null;
  hiringSource: string | null;
  applicationDate: string;
  appliedAt: string;
  joiningDate: string | null;
  /** Set while the status is Exit: last working day and why the employee left. */
  exitDate: string | null;
  exitReason: string | null;
  applicationStatus: ApplicationStatus;
  interviewStatus: InterviewStatus;
  verificationStatus: VerificationStatus;
  referenceName: string | null;
  referenceRelation: string | null;
  referenceContact: string | null;
  familyRefName: string | null;
  familyRefRelation: string | null;
  familyRefContact: string | null;
  profileRating: number | null;
  ratingRemark: string | null;
  ratedBy: string | null;
  ratedAt: string | null;
  archived: boolean;
  archivedAt: string | null;
  archivedBy: string | null;
  archiveReason: string | null;
  source: CandidateSource;
  dataIssues: string | null;
  version: number;
  updatedAt: string;
  documents: DocumentInfo[];
  interviews: Interview[];
  remarks: Remark[];
  activity: Activity[];
  statusHistory: StatusChange[];
  ratingHistory: RatingChange[];
  aadhaar: AadhaarCheck | null;
  missingDetails: string[];
}

export interface StatusChange {
  fromStatus: ApplicationStatus;
  toStatus: ApplicationStatus;
  changedBy: string;
  changedAt: string;
  note: string | null;
}

export interface RatingChange {
  fromRating: number | null;
  toRating: number;
  remark: string | null;
  ratedBy: string;
  ratedAt: string;
}

/** Interviewer view: their assigned interview plus a limited candidate summary (no contact details or HR rating). */
export interface AssignedInterview {
  interview: Interview;
  candidate: {
    id: number;
    candidateCode: string;
    fullName: string;
    departmentName: string | null;
    qualification: string | null;
    institution: string | null;
    passingYear: number | null;
    experienceYears: number | null;
    previousCompany: string | null;
    previousDesignation: string | null;
    skills: string | null;
    hasResume: boolean;
  } | null;
}

export interface Count {
  key: string;
  label: string;
  count: number;
}

export interface DepartmentCount {
  departmentId: number | null;
  name: string;
  total: number;
  today: number;
  open: number;
}

export interface Spotlight {
  key: string;
  label: string;
  count: number;
  /** Most recently updated candidates in this stage (preview only; `count` is the total). */
  recent: CandidateListItem[];
}

export interface Dashboard {
  generatedAt: string;
  demoMode: boolean;
  demoCandidates: number;
  summary: {
    totalCandidates: number;
    todayApplications: number;
    newApplications: number;
    shortlisted: number;
    interviewsScheduled: number;
    selected: number;
    rejected: number;
    pending: number;
    pendingVerification: number;
  };
  departmentWise: Count[];
  monthly: Count[];
  applicationStatus: Count[];
  interviewStatus: Count[];
  experience: Count[];
  lastSevenDays: Count[];
  spotlights: Spotlight[];
  todaysInterviews: Interview[];
  upcomingInterviews: Interview[];
  interviewersToday: string[];
  departments: DepartmentCount[];
  recentCandidates: CandidateListItem[];
  /** Selected / joined candidates joining today, in the next 30 days, or whose date passed while still only Selected. */
  joinings: { today: CandidateListItem[]; upcoming: CandidateListItem[]; overdue: CandidateListItem[] };
}

export interface SyncStatus {
  configured: boolean;
  credentialsConfigured: boolean;
  spreadsheetConfigured: boolean;
  autoSyncEnabled: boolean;
  syncIntervalMinutes: number;
  running: boolean;
  formUrl: string | null;
  lastSyncAt: string | null;
  lastStatus: 'RUNNING' | 'SUCCESS' | 'PARTIAL' | 'FAILED' | null;
  lastSuccessAt: string | null;
  lastError: string | null;
}

export interface SyncRun {
  id: number;
  startedAt: string;
  finishedAt: string | null;
  triggeredBy: string;
  status: 'RUNNING' | 'SUCCESS' | 'PARTIAL' | 'FAILED';
  rowsRead: number;
  createdCount: number;
  duplicateCount: number;
  skippedCount: number;
  warningCount: number;
  messages: string[];
  errorMessage: string | null;
}

export interface IntegrationSettings {
  spreadsheetId: string | null;
  sheetRange: string | null;
  formUrl: string | null;
  autoSyncEnabled: boolean;
  syncIntervalMinutes: number;
  columnMapping: Record<string, string>;
  fields: { key: string; label: string; required: boolean }[];
  credentialsConfigured: boolean;
  serviceAccountEmail: string | null;
  formPushKey: string | null;
  lastFormSubmissionAt: string | null;
  lastFormSubmissionResult: string | null;
  lastRejectedKeyAt: string | null;
  updatedBy: string | null;
  updatedAt: string | null;
}

export interface SyncTestResult {
  ok: boolean;
  spreadsheetTitle: string | null;
  headers: string[];
  detectedMapping: Record<string, string>;
  unmappedHeaders: string[];
  problems: string[];
  dataRows: number;
}

export type ReportType =
  | 'DEPARTMENT'
  | 'MONTHLY'
  | 'APPLICATIONS_BY_DATE'
  | 'STATUS'
  | 'RATING_DISTRIBUTION'
  | 'SELECTED'
  | 'SELECTED_JOINED'
  | 'REJECTED'
  | 'PENDING_VERIFICATION'
  | 'INTERVIEW_STATUS'
  | 'ACTIVITY';

export interface Report {
  type: ReportType;
  title: string;
  from: string | null;
  to: string | null;
  generatedAt: string;
  columns: { key: string; label: string }[];
  rows: Record<string, string | number | null>[];
  chart: { label: string; value: number }[];
}

export interface AuditEntry {
  id: number;
  occurredAt: string;
  actor: string;
  action: string;
  entityType: string | null;
  entityId: number | null;
  details: string | null;
}

export interface NotificationItem {
  id: string;
  type: 'NEW_CANDIDATE' | 'UPCOMING_INTERVIEW' | 'SYNC_FAILED';
  title: string;
  message: string;
  at: string;
  link: string;
  unread: boolean;
}

// ---------------------------------------------------------------- communication

export type CommChannel = 'CALL' | 'WHATSAPP' | 'EMAIL';
export type CommStatus = 'CALL_INITIATED' | 'PREPARED' | 'MARKED_SENT' | 'ACCEPTED' | 'DELIVERED' | 'FAILED';
export type CallOutcome = 'CONNECTED' | 'NO_ANSWER' | 'BUSY' | 'SWITCHED_OFF' | 'WRONG_NUMBER' | 'CALL_BACK_LATER';

export interface CommunicationRecord {
  id: number;
  candidateId: number;
  interviewId: number | null;
  purpose: TemplatePurpose | null;
  channel: CommChannel;
  recipient: string;
  candidateName: string;
  templateVersion: number | null;
  subject: string | null;
  content: string | null;
  status: CommStatus;
  provider: string | null;
  providerMessageId: string | null;
  errorMessage: string | null;
  callOutcome: CallOutcome | null;
  notes: string | null;
  retryOfId: number | null;
  initiatedBy: string;
  createdAt: string;
  updatedAt: string;
}

export interface InterviewerDraft {
  interviewerName: string | null;
  /** The mobile on the interviewer's user account, if any. */
  accountMobile: string | null;
  /** The valid number the message will go to. */
  number: string | null;
  ready: boolean;
  message: string | null;
  url: string | null;
  problems: string[];
}

export interface Compose {
  candidateId: number;
  candidateCode: string;
  candidateName: string;
  department: string | null;
  contact: {
    mobile: string | null;
    mobileValid: boolean;
    whatsappNumber: string | null;
    mobileProblem: string | null;
    email: string | null;
    emailValid: boolean;
    emailProblem: string | null;
  };
  interview: {
    id: number;
    scheduledAt: string;
    date: string;
    time: string;
    roundName: string;
    interviewer: string;
    status: InterviewStatus;
    venue: string;
    location: string | null;
  } | null;
  whatsapp: { ready: boolean; message: string | null; url: string | null; templateVersion: number; problems: string[] };
  email: {
    ready: boolean;
    to: string | null;
    subject: string | null;
    body: string | null;
    templateVersion: number;
    problems: string[];
    serviceConfigured: boolean;
  };
}

export interface CommSettings {
  companyName: string;
  defaultVenue: string;
  /** Google Maps link sent in interview invitations; null when not set. */
  locationLink: string | null;
  hrSignature: string;
  defaultCountryCode: string;
  updatedBy: string | null;
  updatedAt: string | null;
  /** Company map pin read from locationLink; candidates' distances are measured from here. */
  companyLat: number | null;
  companyLng: number | null;
  /** Optional exact company pin (link or coordinates) used for distances instead of locationLink. */
  companyPinLink: string | null;
  /** Apps Script web-app link that returns Google's road distance (free); null = OpenStreetMap. */
  roadScriptUrl: string | null;
}

export interface MessageTemplateInfo {
  id: number;
  channel: 'WHATSAPP' | 'EMAIL';
  version: number;
  subject: string | null;
  body: string;
  active: boolean;
  createdBy: string;
  createdAt: string;
}

export type TemplatePurpose = 'APPLICATION_ACK' | 'INTERVIEW_INVITATION' | 'INTERVIEW_REMINDER' | 'SELECTION' | 'REJECTION' | 'JOINING';

export interface PurposeTemplates {
  purpose: TemplatePurpose;
  label: string;
  needsInterview: boolean;
  required: string[];
  whatsapp: MessageTemplateInfo;
  email: MessageTemplateInfo;
}

export interface TemplatesOverview {
  purposes: PurposeTemplates[];
  settings: CommSettings;
  placeholders: Record<string, string>;
  interviewPlaceholders: string[];
  emailService: { configured: boolean; provider: string | null; fromAddress: string | null; fromName: string | null };
}
