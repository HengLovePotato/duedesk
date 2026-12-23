import type { Priority, SlaState, TicketStatus } from "../api/types";

/**
 * "45m", "2h 15m", "26h" style durations from minutes (sign ignored). SLA time is often counted
 * in business hours, where a "day" would be ambiguous, so this never switches to days; past 10
 * hours the minutes are dropped to keep badges short.
 */
export function formatMinutes(minutes: number): string {
  const m = Math.abs(Math.round(minutes));
  if (m < 60) return `${m}m`;
  const hours = Math.floor(m / 60);
  const rest = m % 60;
  if (hours >= 10 || rest === 0) return `${hours}h`;
  return `${hours}h ${rest}m`;
}

/** Human label for an SLA target length, e.g. 1620 -> "27h". Targets read best in hours. */
export function formatTarget(minutes: number): string {
  if (minutes < 60) return `${minutes}m`;
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  return m ? `${h}h ${m}m` : `${h}h`;
}

/** Short text for an SLA timer badge. */
export function slaText(state: SlaState, remainingMinutes: number | null): string {
  switch (state) {
    case "MET":
      return "Met";
    case "MISSED":
      return "Missed";
    case "PAUSED":
      return remainingMinutes === null
        ? "Paused"
        : `Paused · ${formatMinutes(remainingMinutes)} left`;
    case "OVERDUE":
      return remainingMinutes === null ? "Overdue" : `${formatMinutes(remainingMinutes)} over`;
    default:
      return remainingMinutes === null ? "On track" : `${formatMinutes(remainingMinutes)} left`;
  }
}

const dateTime = new Intl.DateTimeFormat(undefined, {
  weekday: "short",
  day: "numeric",
  month: "short",
  hour: "numeric",
  minute: "2-digit",
});

export function formatDateTime(iso: string): string {
  return dateTime.format(new Date(iso));
}

const rtf = new Intl.RelativeTimeFormat(undefined, { numeric: "auto" });

/** "5 minutes ago", "in 2 hours", "yesterday". */
export function formatRelative(iso: string, now: Date = new Date()): string {
  const diffSeconds = (new Date(iso).getTime() - now.getTime()) / 1000;
  const abs = Math.abs(diffSeconds);
  if (abs < 45) return "just now";
  if (abs < 3600) return rtf.format(Math.round(diffSeconds / 60), "minute");
  if (abs < 86_400) return rtf.format(Math.round(diffSeconds / 3600), "hour");
  return rtf.format(Math.round(diffSeconds / 86_400), "day");
}

export const statusLabel: Record<TicketStatus, string> = {
  NEW: "New",
  OPEN: "Open",
  PENDING: "Waiting on customer",
  RESOLVED: "Resolved",
  CLOSED: "Closed",
};

/** Button text for moving a ticket from {@code from} to {@code to}. */
export function actionLabel(from: TicketStatus, to: TicketStatus): string {
  switch (to) {
    case "OPEN":
      return from === "RESOLVED" ? "Reopen" : "Mark open";
    case "PENDING":
      return "Wait on customer";
    case "RESOLVED":
      return "Resolve";
    case "CLOSED":
      return "Close";
    default:
      return "Mark new";
  }
}

export const priorityLabel: Record<Priority, string> = {
  URGENT: "Urgent",
  HIGH: "High",
  NORMAL: "Normal",
  LOW: "Low",
};

export function initials(name: string): string {
  const parts = name
    .replace(/\(.*\)/, "")
    .trim()
    .split(/\s+/)
    .filter(Boolean);
  return (parts[0]?.[0] ?? "?")
    .concat(parts.length > 1 ? parts[parts.length - 1][0] : "")
    .toUpperCase();
}

export const weekdayName = [
  "",
  "Monday",
  "Tuesday",
  "Wednesday",
  "Thursday",
  "Friday",
  "Saturday",
  "Sunday",
];
