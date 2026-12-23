export type Role = "ADMIN" | "AGENT" | "REQUESTER";
export type TicketStatus = "NEW" | "OPEN" | "PENDING" | "RESOLVED" | "CLOSED";
export type Priority = "URGENT" | "HIGH" | "NORMAL" | "LOW";
export type SlaState = "ON_TRACK" | "AT_RISK" | "OVERDUE" | "PAUSED" | "MET" | "MISSED";
export type EventType =
  "CREATED" | "STATUS_CHANGED" | "ASSIGNED" | "PRIORITY_CHANGED" | "REPLIED" | "NOTE_ADDED";

export const STATUSES: TicketStatus[] = ["NEW", "OPEN", "PENDING", "RESOLVED", "CLOSED"];
export const PRIORITIES: Priority[] = ["URGENT", "HIGH", "NORMAL", "LOW"];

export interface User {
  id: number;
  email: string;
  name: string;
  role: Role;
  active: boolean;
  createdAt: string;
}

export interface UserRef {
  id: number;
  name: string;
}

export interface AuthResponse {
  token: string;
  expiresAt: string;
  user: User;
}

export interface SlaTimer {
  dueAt: string;
  warnAt: string;
  achievedAt: string | null;
  state: SlaState;
  remainingMinutes: number | null;
}

export interface TicketSummary {
  id: number;
  subject: string;
  status: TicketStatus;
  priority: Priority;
  requester: UserRef;
  assignee: UserRef | null;
  createdAt: string;
  updatedAt: string;
  firstResponse: SlaTimer;
  resolution: SlaTimer;
  reopenedCount: number;
}

export interface Comment {
  id: number;
  author: UserRef;
  fromStaff: boolean;
  body: string;
  internal: boolean;
  createdAt: string;
}

export interface TicketEvent {
  id: number;
  type: EventType;
  actor: UserRef | null;
  from: string | null;
  to: string | null;
  createdAt: string;
}

export interface TicketDetail {
  ticket: TicketSummary;
  description: string;
  slaTargets: { firstResponseMinutes: number; resolutionMinutes: number; businessHours: boolean };
  resolvedAt: string | null;
  closedAt: string | null;
  allowedTransitions: TicketStatus[];
  comments: Comment[];
  events: TicketEvent[];
}

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  total: number;
  totalPages: number;
}

export interface Rate {
  met: number;
  total: number;
  percent: number | null;
}

export interface Dashboard {
  byStatus: Record<TicketStatus, number>;
  unassigned: number;
  mine: number;
  atRisk: number;
  overdue: number;
  compliance: { windowDays: number; firstResponse: Rate; resolution: Rate };
  nextBreaches: TicketSummary[];
  workload: { agent: UserRef; open: number; overdue: number }[];
}

export interface BusinessDay {
  weekday: number;
  open: boolean;
  openTime: string | null;
  closeTime: string | null;
}

export interface Holiday {
  id: number;
  day: string;
  name: string;
}

export interface SlaPolicy {
  priority: Priority;
  firstResponseMinutes: number;
  resolutionMinutes: number;
  businessHoursOnly: boolean;
}

export interface Workspace {
  name: string;
  timeZone: string;
  atRiskPercent: number;
  autoCloseDays: number;
}

export interface Settings {
  workspace: Workspace;
  businessHours: BusinessDay[];
  holidays: Holiday[];
  slaPolicies: SlaPolicy[];
}
