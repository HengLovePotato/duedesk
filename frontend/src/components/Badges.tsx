import type { Priority, SlaState, SlaTimer, TicketStatus } from "../api/types";
import { priorityLabel, slaText, statusLabel } from "../lib/format";
import { slaStyle } from "../lib/sla";

const statusStyle: Record<TicketStatus, string> = {
  NEW: "bg-sky-50 text-sky-800 ring-sky-200",
  OPEN: "bg-indigo-50 text-indigo-800 ring-indigo-200",
  PENDING: "bg-slate-100 text-slate-700 ring-slate-200",
  RESOLVED: "bg-emerald-50 text-emerald-800 ring-emerald-200",
  CLOSED: "bg-ink-50 text-ink-500 ring-ink-200",
};

export function StatusBadge({ status }: { status: TicketStatus }) {
  return (
    <span
      className={`inline-flex items-center rounded-full px-2 py-0.5 text-xs font-medium ring-1 ring-inset ${statusStyle[status]}`}
    >
      {statusLabel[status]}
    </span>
  );
}

const priorityStyle: Record<Priority, string> = {
  URGENT: "text-rose-700",
  HIGH: "text-orange-700",
  NORMAL: "text-ink-600",
  LOW: "text-ink-400",
};

const priorityBars: Record<Priority, number> = { URGENT: 4, HIGH: 3, NORMAL: 2, LOW: 1 };

export function PriorityBadge({ priority }: { priority: Priority }) {
  const bars = priorityBars[priority];
  return (
    <span
      className={`inline-flex items-center gap-1.5 text-xs font-medium ${priorityStyle[priority]}`}
    >
      <span aria-hidden className="flex items-end gap-px">
        {[1, 2, 3, 4].map((i) => (
          <span
            key={i}
            className={`w-[3px] rounded-sm ${i <= bars ? "bg-current" : "bg-ink-200"}`}
            style={{ height: `${4 + i * 2}px` }}
          />
        ))}
      </span>
      {priorityLabel[priority]}
    </span>
  );
}

const slaIcon: Record<SlaState, string> = {
  ON_TRACK: "●",
  AT_RISK: "▲",
  OVERDUE: "!",
  PAUSED: "❚❚",
  MET: "✓",
  MISSED: "✕",
};

export function SlaBadge({ label, timer }: { label: string; timer: SlaTimer }) {
  const text = slaText(timer.state, timer.remainingMinutes);
  return (
    <span
      title={`${label}: ${text}`}
      aria-label={`${label}: ${text}`}
      className={`inline-flex items-center gap-1 whitespace-nowrap rounded-md px-1.5 py-0.5 text-xs font-medium ring-1 ring-inset ${slaStyle[timer.state]}`}
    >
      <span aria-hidden className="text-[9px] leading-none">
        {slaIcon[timer.state]}
      </span>
      <span className="sr-only">{label}: </span>
      <span aria-hidden className="font-semibold opacity-70">
        {label}
      </span>
      <span aria-hidden>{text}</span>
    </span>
  );
}
