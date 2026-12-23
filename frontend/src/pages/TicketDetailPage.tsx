import { useState, type FormEvent } from "react";
import { Link, useParams } from "react-router";
import {
  useAssign,
  useChangePriority,
  useComment,
  useTicket,
  useTransition,
  useUsers,
} from "../api/hooks";
import {
  PRIORITIES,
  type Comment,
  type Priority,
  type TicketEvent,
  type TicketStatus,
} from "../api/types";
import { useAuth } from "../auth/useAuth";
import { Avatar } from "../components/Avatar";
import { PriorityBadge, StatusBadge } from "../components/Badges";
import { ErrorMessage } from "../components/ErrorMessage";
import { SlaTimerCard } from "../components/SlaTimerCard";
import { Spinner } from "../components/Spinner";
import {
  actionLabel,
  formatDateTime,
  formatRelative,
  priorityLabel,
  statusLabel,
} from "../lib/format";
import { NotFoundPage } from "./NotFoundPage";

function describeEvent(e: TicketEvent): string {
  switch (e.type) {
    case "CREATED":
      return `created the ticket (${e.to?.toLowerCase()} priority)`;
    case "STATUS_CHANGED":
      return `changed status ${statusLabel[e.from as TicketStatus] ?? e.from} → ${statusLabel[e.to as TicketStatus] ?? e.to}`;
    case "ASSIGNED":
      return e.to ? `assigned it to ${e.to}` : `unassigned ${e.from ?? "it"}`;
    case "PRIORITY_CHANGED":
      return `changed priority ${e.from?.toLowerCase()} → ${e.to?.toLowerCase()}`;
    case "REPLIED":
      return "replied";
    case "NOTE_ADDED":
      return "added an internal note";
  }
}

function Message({ c }: { c: Comment }) {
  const tone = c.internal
    ? "border-amber-200 bg-amber-50"
    : c.fromStaff
      ? "border-ink-100 bg-white"
      : "border-sky-100 bg-sky-50/60";
  return (
    <li className={`rounded-xl border p-4 ${tone}`}>
      <div className="mb-2 flex flex-wrap items-center gap-2 text-sm">
        <Avatar name={c.author.name} id={c.author.id} size="sm" />
        <span className="font-medium">{c.author.name}</span>
        {c.internal && (
          <span className="rounded bg-amber-200/70 px-1.5 text-xs font-medium text-amber-900">
            Internal note
          </span>
        )}
        <time
          className="text-xs text-ink-500"
          dateTime={c.createdAt}
          title={formatDateTime(c.createdAt)}
        >
          {formatRelative(c.createdAt)}
        </time>
      </div>
      <p className="whitespace-pre-wrap text-sm leading-relaxed text-ink-800">{c.body}</p>
    </li>
  );
}

export function Composer({
  isStaff,
  allowed,
  disabled,
  onSend,
}: {
  isStaff: boolean;
  allowed: TicketStatus[];
  disabled: boolean;
  onSend: (body: string, internal: boolean, status?: TicketStatus) => Promise<unknown>;
}) {
  const [body, setBody] = useState("");
  const [internal, setInternal] = useState(false);
  const [status, setStatus] = useState<TicketStatus | "">("");
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await onSend(body, internal, status || undefined);
      setBody("");
      setStatus("");
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  return (
    <form onSubmit={submit} className={`card p-4 ${internal ? "ring-2 ring-amber-200" : ""}`}>
      {isStaff && (
        <div role="radiogroup" aria-label="Message type" className="mb-3 flex gap-1 text-sm">
          {[
            { v: false, label: "Public reply" },
            { v: true, label: "Internal note" },
          ].map((o) => (
            <button
              key={o.label}
              type="button"
              role="radio"
              aria-checked={internal === o.v}
              onClick={() => setInternal(o.v)}
              className={`rounded-md px-2.5 py-1 font-medium ${internal === o.v ? "bg-ink-900 text-white" : "text-ink-600 hover:bg-ink-100"}`}
            >
              {o.label}
            </button>
          ))}
        </div>
      )}
      <label htmlFor="reply" className="sr-only">
        {internal ? "Internal note" : "Reply"}
      </label>
      <textarea
        id="reply"
        className="input min-h-28"
        placeholder={
          internal
            ? "Only your team can see this."
            : isStaff
              ? "Reply to the requester…"
              : "Add more detail or reply to the team…"
        }
        value={body}
        disabled={disabled}
        onChange={(e) => setBody(e.target.value)}
      />
      <ErrorMessage error={error} className="mt-2" />
      <div className="mt-3 flex flex-wrap items-center justify-end gap-2">
        {isStaff && allowed.length > 0 && (
          <>
            <label htmlFor="then-status" className="text-sm text-ink-500">
              and set status
            </label>
            <select
              id="then-status"
              className="input w-auto py-1.5"
              value={status}
              onChange={(e) => setStatus(e.target.value as TicketStatus | "")}
            >
              <option value="">(keep)</option>
              {allowed.map((s) => (
                <option key={s} value={s}>
                  {statusLabel[s]}
                </option>
              ))}
            </select>
          </>
        )}
        <button type="submit" className="btn-primary" disabled={disabled || busy || !body.trim()}>
          {busy ? "Sending…" : internal ? "Add note" : "Send reply"}
        </button>
      </div>
    </form>
  );
}

export function TicketDetailPage() {
  const id = Number(useParams().id);
  const { isStaff } = useAuth();
  const { data, isLoading, error } = useTicket(id);
  const staff = useUsers(true, isStaff);
  const comment = useComment(id);
  const transition = useTransition(id);
  const assign = useAssign(id);
  const changePriority = useChangePriority(id);

  if (!Number.isFinite(id)) return <NotFoundPage />;
  if (isLoading) return <Spinner label="Loading ticket" />;
  if (error && (error as { status?: number }).status === 404) return <NotFoundPage />;
  if (error || !data) return <ErrorMessage error={error} />;

  const t = data.ticket;
  const closed = t.status === "CLOSED";
  const actionError = transition.error ?? assign.error ?? changePriority.error;

  return (
    <div className="grid gap-6 lg:grid-cols-[1fr_20rem]">
      <div className="min-w-0">
        <Link to="/tickets" className="text-sm text-ink-500 hover:text-ink-900">
          ← Back to tickets
        </Link>
        <div className="mt-2 flex flex-wrap items-center gap-2">
          <span className="text-ink-400">#{t.id}</span>
          <StatusBadge status={t.status} />
          <PriorityBadge priority={t.priority} />
          {t.reopenedCount > 0 && (
            <span className="text-xs text-ink-500">Reopened {t.reopenedCount}×</span>
          )}
        </div>
        <h1 className="mt-2 text-2xl font-semibold tracking-tight">{t.subject}</h1>
        <p className="mt-1 text-sm text-ink-500">
          Raised by {t.requester.name} · {formatDateTime(t.createdAt)}
        </p>

        <ol className="mt-6 flex flex-col gap-3" aria-label="Conversation">
          <li className="rounded-xl border border-sky-100 bg-sky-50/60 p-4">
            <div className="mb-2 flex items-center gap-2 text-sm">
              <Avatar name={t.requester.name} id={t.requester.id} size="sm" />
              <span className="font-medium">{t.requester.name}</span>
              <span className="text-xs text-ink-500">{formatRelative(t.createdAt)}</span>
            </div>
            <p className="whitespace-pre-wrap text-sm leading-relaxed text-ink-800">
              {data.description}
            </p>
          </li>
          {data.comments.map((c) => (
            <Message key={c.id} c={c} />
          ))}
        </ol>

        <div className="mt-4">
          {closed ? (
            <p className="card p-4 text-sm text-ink-500">
              This ticket is closed. Open a new ticket if you need more help.
            </p>
          ) : (
            <Composer
              isStaff={isStaff}
              allowed={data.allowedTransitions}
              disabled={comment.isPending}
              onSend={(body, internal, status) => comment.mutateAsync({ body, internal, status })}
            />
          )}
        </div>
      </div>

      <aside className="flex flex-col gap-4" aria-label="Ticket details">
        <section className="card flex flex-col gap-3 p-4">
          <h2 className="font-semibold">Service level</h2>
          <SlaTimerCard
            title="First response"
            timer={t.firstResponse}
            targetMinutes={data.slaTargets.firstResponseMinutes}
            businessHours={data.slaTargets.businessHours}
          />
          <SlaTimerCard
            title="Resolution"
            timer={t.resolution}
            targetMinutes={data.slaTargets.resolutionMinutes}
            businessHours={data.slaTargets.businessHours}
          />
          {t.status === "PENDING" && (
            <p className="text-xs text-ink-500">
              The resolution clock is paused while we wait for the requester.
            </p>
          )}
        </section>

        {isStaff && (
          <section className="card flex flex-col gap-4 p-4">
            <h2 className="font-semibold">Manage</h2>
            <div>
              <label htmlFor="assignee" className="label">
                Assignee
              </label>
              <select
                id="assignee"
                className="input"
                disabled={closed || assign.isPending}
                value={t.assignee?.id ?? ""}
                onChange={(e) => assign.mutate(e.target.value ? Number(e.target.value) : null)}
              >
                <option value="">Unassigned</option>
                {staff.data
                  ?.filter((u) => u.active)
                  .map((u) => (
                    <option key={u.id} value={u.id}>
                      {u.name}
                    </option>
                  ))}
              </select>
            </div>
            <div>
              <label htmlFor="ticket-priority" className="label">
                Priority
              </label>
              <select
                id="ticket-priority"
                className="input"
                disabled={closed || changePriority.isPending}
                value={t.priority}
                onChange={(e) => changePriority.mutate(e.target.value as Priority)}
              >
                {PRIORITIES.map((p) => (
                  <option key={p} value={p}>
                    {priorityLabel[p]}
                  </option>
                ))}
              </select>
            </div>
            {data.allowedTransitions.length > 0 && (
              <div className="flex flex-wrap gap-2">
                {data.allowedTransitions.map((s) => (
                  <button
                    key={s}
                    type="button"
                    className={s === "RESOLVED" ? "btn-primary" : "btn-secondary"}
                    disabled={transition.isPending}
                    onClick={() => transition.mutate(s)}
                  >
                    {actionLabel(t.status, s)}
                  </button>
                ))}
              </div>
            )}
            <ErrorMessage error={actionError} />
          </section>
        )}

        {isStaff && data.events.length > 0 && (
          <section className="card p-4">
            <h2 className="mb-3 font-semibold">Activity</h2>
            <ol className="flex flex-col gap-2.5 border-l border-ink-100 pl-3 text-sm">
              {[...data.events].reverse().map((e) => (
                <li key={e.id}>
                  <span className="font-medium">{e.actor?.name ?? "Duedesk"}</span>{" "}
                  <span className="text-ink-600">{describeEvent(e)}</span>
                  <p className="text-xs text-ink-400" title={formatDateTime(e.createdAt)}>
                    {formatRelative(e.createdAt)}
                  </p>
                </li>
              ))}
            </ol>
          </section>
        )}
      </aside>
    </div>
  );
}
