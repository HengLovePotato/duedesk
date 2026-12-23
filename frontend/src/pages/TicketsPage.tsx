import { useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router";
import { useTickets } from "../api/hooks";
import { PRIORITIES, type TicketSummary } from "../api/types";
import { useAuth } from "../auth/useAuth";
import { Avatar } from "../components/Avatar";
import { PriorityBadge, SlaBadge, StatusBadge } from "../components/Badges";
import { EmptyState } from "../components/EmptyState";
import { ErrorMessage } from "../components/ErrorMessage";
import { PageHeader } from "../components/PageHeader";
import { Spinner } from "../components/Spinner";
import { formatRelative, priorityLabel } from "../lib/format";
import { buildQuery, defaultView, viewsFor } from "../lib/queueViews";

function SlaCell({ t }: { t: TicketSummary }) {
  return (
    <div className="flex flex-wrap gap-1.5">
      {!t.firstResponse.achievedAt && <SlaBadge label="Reply" timer={t.firstResponse} />}
      {t.status !== "CLOSED" && <SlaBadge label="Resolve" timer={t.resolution} />}
    </div>
  );
}

export function TicketsPage() {
  const { isStaff } = useAuth();
  const [params, setParams] = useSearchParams();
  const view = params.get("view") ?? defaultView(isStaff);
  const page = Number(params.get("page") ?? 0);
  const priority = params.get("priority") ?? "";
  const sort = params.get("sort") ?? "";
  const [search, setSearch] = useState(params.get("q") ?? "");

  // Debounce the search box into the URL.
  useEffect(() => {
    const id = setTimeout(() => {
      if ((params.get("q") ?? "") !== search) update({ q: search || null, page: null });
    }, 300);
    return () => clearTimeout(id);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [search]);

  function update(changes: Record<string, string | null>) {
    const next = new URLSearchParams(params);
    for (const [k, v] of Object.entries(changes)) {
      if (v === null || v === "") next.delete(k);
      else next.set(k, v);
    }
    setParams(next, { replace: true });
  }

  const query = buildQuery(view, isStaff, { q: params.get("q") ?? "", priority, sort, page });
  const { data, isLoading, isFetching, error } = useTickets(query);
  const views = viewsFor(isStaff);

  return (
    <>
      <PageHeader
        title={isStaff ? "Tickets" : "My tickets"}
        subtitle={
          isStaff
            ? "Sorted by what breaches first. Times count business hours where the SLA does."
            : "Everything you've asked the team for."
        }
        actions={
          <Link to="/tickets/new" className="btn-primary">
            New ticket
          </Link>
        }
      />

      <div
        role="tablist"
        aria-label="Queue views"
        className="-mx-1 mb-4 flex gap-1 overflow-x-auto pb-1"
      >
        {views.map((v) => (
          <button
            key={v.id}
            role="tab"
            type="button"
            aria-selected={v.id === view}
            onClick={() => update({ view: v.id, page: null })}
            className={`whitespace-nowrap rounded-full px-3 py-1.5 text-sm font-medium ${
              v.id === view
                ? "bg-ink-900 text-white"
                : "bg-white text-ink-600 ring-1 ring-ink-200 hover:bg-ink-50"
            }`}
          >
            {v.label}
          </button>
        ))}
      </div>

      <div className="mb-4 grid gap-2 sm:grid-cols-[1fr_auto_auto]">
        <label className="sr-only" htmlFor="search">
          Search tickets
        </label>
        <input
          id="search"
          type="search"
          className="input"
          placeholder="Search subject or #number"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />
        <label className="sr-only" htmlFor="priority">
          Priority
        </label>
        <select
          id="priority"
          className="input sm:w-40"
          value={priority}
          onChange={(e) => update({ priority: e.target.value, page: null })}
        >
          <option value="">Any priority</option>
          {PRIORITIES.map((p) => (
            <option key={p} value={p}>
              {priorityLabel[p]}
            </option>
          ))}
        </select>
        <label className="sr-only" htmlFor="sort">
          Sort
        </label>
        <select
          id="sort"
          className="input sm:w-44"
          value={sort || query.sort}
          onChange={(e) => update({ sort: e.target.value, page: null })}
        >
          <option value="due">Due soonest</option>
          <option value="newest">Newest first</option>
          <option value="updated">Recently updated</option>
        </select>
      </div>

      <div className="card overflow-hidden" aria-busy={isFetching}>
        {isLoading ? (
          <Spinner label="Loading tickets" />
        ) : error ? (
          <ErrorMessage error={error} className="m-4" />
        ) : !data || data.items.length === 0 ? (
          <EmptyState title="No tickets here">
            {params.get("q") ? (
              "Try a different search."
            ) : (
              <Link to="/tickets/new" className="underline">
                Raise a ticket
              </Link>
            )}
          </EmptyState>
        ) : (
          <>
            <table className="hidden w-full text-left text-sm md:table">
              <thead className="border-b border-ink-100 bg-ink-50 text-xs uppercase tracking-wide text-ink-500">
                <tr>
                  <th scope="col" className="px-4 py-2.5 font-medium">
                    Ticket
                  </th>
                  <th scope="col" className="px-3 py-2.5 font-medium">
                    Status
                  </th>
                  <th scope="col" className="px-3 py-2.5 font-medium">
                    Priority
                  </th>
                  {isStaff && (
                    <th scope="col" className="px-3 py-2.5 font-medium">
                      Assignee
                    </th>
                  )}
                  <th scope="col" className="px-3 py-2.5 font-medium">
                    SLA
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-ink-100">
                {data.items.map((t) => (
                  <tr key={t.id} className="hover:bg-ink-50">
                    <td className="max-w-md px-4 py-3">
                      <Link
                        to={`/tickets/${t.id}`}
                        className="font-medium text-ink-900 hover:underline"
                      >
                        <span className="mr-1.5 text-ink-400">#{t.id}</span>
                        {t.subject}
                      </Link>
                      <p className="mt-0.5 truncate text-xs text-ink-500">
                        {t.requester.name} · updated {formatRelative(t.updatedAt)}
                      </p>
                    </td>
                    <td className="px-3 py-3">
                      <StatusBadge status={t.status} />
                    </td>
                    <td className="px-3 py-3">
                      <PriorityBadge priority={t.priority} />
                    </td>
                    {isStaff && (
                      <td className="px-3 py-3">
                        {t.assignee ? (
                          <span className="flex items-center gap-2">
                            <Avatar name={t.assignee.name} id={t.assignee.id} size="sm" />
                            {t.assignee.name}
                          </span>
                        ) : (
                          <span className="text-ink-400">Unassigned</span>
                        )}
                      </td>
                    )}
                    <td className="px-3 py-3">
                      <SlaCell t={t} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>

            <ul className="divide-y divide-ink-100 md:hidden">
              {data.items.map((t) => (
                <li key={t.id}>
                  <Link to={`/tickets/${t.id}`} className="block px-4 py-3">
                    <p className="font-medium">
                      <span className="mr-1.5 text-ink-400">#{t.id}</span>
                      {t.subject}
                    </p>
                    <div className="mt-2 flex flex-wrap items-center gap-2">
                      <StatusBadge status={t.status} />
                      <PriorityBadge priority={t.priority} />
                    </div>
                    <div className="mt-2">
                      <SlaCell t={t} />
                    </div>
                  </Link>
                </li>
              ))}
            </ul>

            <div className="flex items-center justify-between border-t border-ink-100 px-4 py-2.5 text-sm text-ink-500">
              <span>
                {data.total} ticket{data.total === 1 ? "" : "s"}
              </span>
              {data.totalPages > 1 && (
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    className="btn-ghost px-2 py-1"
                    disabled={page <= 0}
                    onClick={() => update({ page: String(page - 1) })}
                  >
                    Previous
                  </button>
                  <span>
                    Page {page + 1} of {data.totalPages}
                  </span>
                  <button
                    type="button"
                    className="btn-ghost px-2 py-1"
                    disabled={page + 1 >= data.totalPages}
                    onClick={() => update({ page: String(page + 1) })}
                  >
                    Next
                  </button>
                </div>
              )}
            </div>
          </>
        )}
      </div>
    </>
  );
}
