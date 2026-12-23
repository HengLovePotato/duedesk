import type { TicketQuery } from "../api/hooks";
import type { TicketStatus } from "../api/types";

const ACTIVE: TicketStatus[] = ["NEW", "OPEN", "PENDING"];

export interface QueueView {
  id: string;
  label: string;
  staffOnly: boolean;
  query: TicketQuery;
}

/** Saved queue views; the first is the default for staff, "mine-requester" for requesters. */
export const QUEUE_VIEWS: QueueView[] = [
  { id: "mine", label: "My queue", staffOnly: true, query: { status: ACTIVE, assignee: "me" } },
  {
    id: "unassigned",
    label: "Unassigned",
    staffOnly: true,
    query: { status: ACTIVE, assignee: "unassigned" },
  },
  { id: "at-risk", label: "At risk", staffOnly: true, query: { status: ACTIVE, sla: "at_risk" } },
  { id: "overdue", label: "Overdue", staffOnly: true, query: { status: ACTIVE, sla: "overdue" } },
  { id: "active", label: "All open", staffOnly: false, query: { status: ACTIVE } },
  {
    id: "resolved",
    label: "Resolved",
    staffOnly: false,
    query: { status: ["RESOLVED", "CLOSED"], sort: "updated" },
  },
  { id: "all", label: "Everything", staffOnly: false, query: { sort: "newest" } },
];

export function viewsFor(isStaff: boolean): QueueView[] {
  return QUEUE_VIEWS.filter((v) => isStaff || !v.staffOnly);
}

export function defaultView(isStaff: boolean): string {
  return isStaff ? "mine" : "active";
}

/** Combines a saved view with the free filters on the page. User choices win over the view. */
export function buildQuery(
  viewId: string,
  isStaff: boolean,
  extra: { q?: string; priority?: string; sort?: string; page?: number },
): TicketQuery {
  const view = viewsFor(isStaff).find((v) => v.id === viewId) ?? viewsFor(isStaff)[0];
  return {
    ...view.query,
    q: extra.q?.trim() || undefined,
    priority: extra.priority ? [extra.priority as never] : undefined,
    sort: extra.sort || view.query.sort || "due",
    page: extra.page ?? 0,
    size: 20,
  };
}
