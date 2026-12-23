import { Link } from "react-router";
import { useDashboard } from "../api/hooks";
import type { Rate } from "../api/types";
import { Avatar } from "../components/Avatar";
import { PriorityBadge, SlaBadge, StatusBadge } from "../components/Badges";
import { EmptyState } from "../components/EmptyState";
import { ErrorMessage } from "../components/ErrorMessage";
import { PageHeader } from "../components/PageHeader";
import { Spinner } from "../components/Spinner";

function Stat({
  label,
  value,
  to,
  tone = "default",
}: {
  label: string;
  value: number;
  to: string;
  tone?: "default" | "warn" | "bad";
}) {
  const toneClass =
    tone === "bad" && value > 0
      ? "text-rose-700"
      : tone === "warn" && value > 0
        ? "text-amber-700"
        : "text-ink-900";
  return (
    <Link to={to} className="card block p-4 transition-shadow hover:shadow-md">
      <p className="text-sm text-ink-500">{label}</p>
      <p className={`mt-1 text-3xl font-semibold tabular-nums ${toneClass}`}>{value}</p>
    </Link>
  );
}

function Compliance({ label, rate }: { label: string; rate: Rate }) {
  const pct = rate.percent;
  return (
    <div>
      <div className="flex items-baseline justify-between">
        <p className="text-sm text-ink-600">{label}</p>
        <p className="text-xl font-semibold tabular-nums">{pct === null ? "–" : `${pct}%`}</p>
      </div>
      <div className="mt-2 h-2 overflow-hidden rounded-full bg-ink-100" aria-hidden>
        <div
          className={`h-full rounded-full ${pct !== null && pct < 80 ? "bg-amber-500" : "bg-emerald-500"}`}
          style={{ width: `${pct ?? 0}%` }}
        />
      </div>
      <p className="mt-1 text-xs text-ink-500">
        {rate.total === 0 ? "No tickets resolved yet" : `${rate.met} of ${rate.total} on time`}
      </p>
    </div>
  );
}

export function DashboardPage() {
  const { data, isLoading, error } = useDashboard();
  if (isLoading) return <Spinner label="Loading dashboard" />;
  if (error || !data) return <ErrorMessage error={error} />;
  const active = data.byStatus.NEW + data.byStatus.OPEN + data.byStatus.PENDING;

  return (
    <>
      <PageHeader
        title="Dashboard"
        subtitle={`${active} open tickets · refreshes every minute`}
        actions={
          <Link to="/tickets/new" className="btn-primary">
            New ticket
          </Link>
        }
      />
      <div className="grid grid-cols-2 gap-3 md:grid-cols-4">
        <Stat label="Assigned to me" value={data.mine} to="/tickets?view=mine" />
        <Stat
          label="Unassigned"
          value={data.unassigned}
          to="/tickets?view=unassigned"
          tone="warn"
        />
        <Stat label="At risk" value={data.atRisk} to="/tickets?view=at-risk" tone="warn" />
        <Stat label="Overdue" value={data.overdue} to="/tickets?view=overdue" tone="bad" />
      </div>

      <div className="mt-6 grid gap-6 lg:grid-cols-3">
        <section className="card lg:col-span-2" aria-labelledby="next-breaches">
          <div className="flex items-center justify-between border-b border-ink-100 px-4 py-3">
            <h2 id="next-breaches" className="font-semibold">
              Breaching next
            </h2>
            <Link to="/tickets?view=active" className="text-sm text-ink-500 hover:text-ink-900">
              View queue →
            </Link>
          </div>
          {data.nextBreaches.length === 0 ? (
            <EmptyState title="Nothing on the clock">No new or open tickets right now.</EmptyState>
          ) : (
            <ul className="divide-y divide-ink-100">
              {data.nextBreaches.map((t) => (
                <li key={t.id}>
                  <Link
                    to={`/tickets/${t.id}`}
                    className="flex flex-col gap-2 px-4 py-3 hover:bg-ink-50 sm:flex-row sm:items-center sm:justify-between"
                  >
                    <div className="min-w-0">
                      <p className="truncate font-medium">
                        <span className="mr-2 text-ink-400">#{t.id}</span>
                        {t.subject}
                      </p>
                      <div className="mt-1 flex flex-wrap items-center gap-3 text-xs text-ink-500">
                        <StatusBadge status={t.status} />
                        <PriorityBadge priority={t.priority} />
                        <span>{t.assignee ? t.assignee.name : "Unassigned"}</span>
                      </div>
                    </div>
                    <div className="flex shrink-0 flex-wrap gap-1.5">
                      {!t.firstResponse.achievedAt && (
                        <SlaBadge label="Reply" timer={t.firstResponse} />
                      )}
                      <SlaBadge label="Resolve" timer={t.resolution} />
                    </div>
                  </Link>
                </li>
              ))}
            </ul>
          )}
        </section>

        <div className="flex flex-col gap-6">
          <section className="card p-4" aria-labelledby="compliance">
            <h2 id="compliance" className="mb-4 font-semibold">
              SLA compliance · last {data.compliance.windowDays} days
            </h2>
            <div className="flex flex-col gap-5">
              <Compliance label="First response" rate={data.compliance.firstResponse} />
              <Compliance label="Resolution" rate={data.compliance.resolution} />
            </div>
          </section>
          <section className="card p-4" aria-labelledby="workload">
            <h2 id="workload" className="mb-3 font-semibold">
              Team workload
            </h2>
            {data.workload.length === 0 ? (
              <p className="text-sm text-ink-500">No assigned tickets.</p>
            ) : (
              <ul className="flex flex-col gap-3">
                {data.workload.map((w) => (
                  <li key={w.agent.id} className="flex items-center gap-3">
                    <Avatar name={w.agent.name} id={w.agent.id} />
                    <span className="flex-1 text-sm">{w.agent.name}</span>
                    <span className="text-sm tabular-nums text-ink-600">{w.open} open</span>
                    {w.overdue > 0 && (
                      <span className="rounded bg-rose-50 px-1.5 text-xs font-medium text-rose-700">
                        {w.overdue} overdue
                      </span>
                    )}
                  </li>
                ))}
              </ul>
            )}
          </section>
        </div>
      </div>
    </>
  );
}
