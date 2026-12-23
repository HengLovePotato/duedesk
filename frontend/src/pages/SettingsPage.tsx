import { useState, type FormEvent } from "react";
import {
  useAddHoliday,
  useDeleteHoliday,
  useSettings,
  useUpdateBusinessHours,
  useUpdatePolicy,
  useUpdateWorkspace,
} from "../api/hooks";
import type { BusinessDay, SlaPolicy, Workspace } from "../api/types";
import { useAuth } from "../auth/useAuth";
import { ErrorMessage } from "../components/ErrorMessage";
import { PageHeader } from "../components/PageHeader";
import { Spinner } from "../components/Spinner";
import { formatTarget, priorityLabel, weekdayName } from "../lib/format";

const hhmm = (t: string | null) => (t ? t.slice(0, 5) : "");

function Saved({ show }: { show: boolean }) {
  return show ? (
    <span role="status" className="text-sm text-emerald-700">
      Saved
    </span>
  ) : null;
}

function PolicyRow({ policy, editable }: { policy: SlaPolicy; editable: boolean }) {
  const update = useUpdatePolicy();
  const [draft, setDraft] = useState(policy);
  const dirty = JSON.stringify(draft) !== JSON.stringify(policy);
  return (
    <tr className="align-top">
      <th scope="row" className="py-3 pr-3 text-left font-medium">
        {priorityLabel[policy.priority]}
      </th>
      {editable ? (
        <>
          <td className="py-2 pr-3">
            <label className="sr-only" htmlFor={`fr-${policy.priority}`}>
              First response minutes for {policy.priority}
            </label>
            <input
              id={`fr-${policy.priority}`}
              type="number"
              min={1}
              className="input w-28"
              value={draft.firstResponseMinutes}
              onChange={(e) => setDraft({ ...draft, firstResponseMinutes: Number(e.target.value) })}
            />
            <span className="ml-2 text-xs text-ink-500">
              = {formatTarget(draft.firstResponseMinutes || 0)}
            </span>
          </td>
          <td className="py-2 pr-3">
            <label className="sr-only" htmlFor={`res-${policy.priority}`}>
              Resolution minutes for {policy.priority}
            </label>
            <input
              id={`res-${policy.priority}`}
              type="number"
              min={1}
              className="input w-28"
              value={draft.resolutionMinutes}
              onChange={(e) => setDraft({ ...draft, resolutionMinutes: Number(e.target.value) })}
            />
            <span className="ml-2 text-xs text-ink-500">
              = {formatTarget(draft.resolutionMinutes || 0)}
            </span>
          </td>
          <td className="py-3 pr-3">
            <label className="inline-flex items-center gap-2 text-sm">
              <input
                type="checkbox"
                checked={draft.businessHoursOnly}
                onChange={(e) => setDraft({ ...draft, businessHoursOnly: e.target.checked })}
              />
              Business hours
            </label>
          </td>
          <td className="py-2">
            <button
              type="button"
              className="btn-secondary"
              disabled={!dirty || update.isPending}
              onClick={() => update.mutate(draft)}
            >
              Save
            </button>
            <ErrorMessage error={update.error} className="mt-2" />
          </td>
        </>
      ) : (
        <>
          <td className="py-3 pr-3">{formatTarget(policy.firstResponseMinutes)}</td>
          <td className="py-3 pr-3">{formatTarget(policy.resolutionMinutes)}</td>
          <td className="py-3 pr-3">{policy.businessHoursOnly ? "Business hours" : "24/7"}</td>
        </>
      )}
    </tr>
  );
}

function WorkspaceForm({ initial, editable }: { initial: Workspace; editable: boolean }) {
  const update = useUpdateWorkspace();
  const [draft, setDraft] = useState(initial);
  const submit = (e: FormEvent) => {
    e.preventDefault();
    update.mutate(draft);
  };
  return (
    <form onSubmit={submit} className="grid gap-4 sm:grid-cols-2">
      <div>
        <label htmlFor="ws-name" className="label">
          Helpdesk name
        </label>
        <input
          id="ws-name"
          className="input"
          disabled={!editable}
          value={draft.name}
          onChange={(e) => setDraft({ ...draft, name: e.target.value })}
        />
      </div>
      <div>
        <label htmlFor="ws-tz" className="label">
          Time zone
        </label>
        <input
          id="ws-tz"
          className="input"
          disabled={!editable}
          value={draft.timeZone}
          onChange={(e) => setDraft({ ...draft, timeZone: e.target.value })}
          placeholder="Asia/Kuala_Lumpur"
        />
      </div>
      <div>
        <label htmlFor="ws-risk" className="label">
          “At risk” when less than this % of time is left
        </label>
        <input
          id="ws-risk"
          type="number"
          min={5}
          max={90}
          className="input"
          disabled={!editable}
          value={draft.atRiskPercent}
          onChange={(e) => setDraft({ ...draft, atRiskPercent: Number(e.target.value) })}
        />
      </div>
      <div>
        <label htmlFor="ws-close" className="label">
          Auto-close resolved tickets after (days)
        </label>
        <input
          id="ws-close"
          type="number"
          min={1}
          max={90}
          className="input"
          disabled={!editable}
          value={draft.autoCloseDays}
          onChange={(e) => setDraft({ ...draft, autoCloseDays: Number(e.target.value) })}
        />
      </div>
      {editable && (
        <div className="flex items-center gap-3 sm:col-span-2">
          <button type="submit" className="btn-primary" disabled={update.isPending}>
            Save workspace
          </button>
          <Saved show={update.isSuccess} />
          <ErrorMessage error={update.error} />
        </div>
      )}
    </form>
  );
}

function HoursForm({ initial, editable }: { initial: BusinessDay[]; editable: boolean }) {
  const update = useUpdateBusinessHours();
  const [days, setDays] = useState(initial);
  const set = (i: number, patch: Partial<BusinessDay>) =>
    setDays(days.map((d, j) => (j === i ? { ...d, ...patch } : d)));
  return (
    <div>
      <ul className="divide-y divide-ink-100">
        {days.map((d, i) => (
          <li key={d.weekday} className="flex flex-wrap items-center gap-3 py-2">
            <span className="w-28 text-sm font-medium">{weekdayName[d.weekday]}</span>
            <label className="inline-flex items-center gap-2 text-sm">
              <input
                type="checkbox"
                disabled={!editable}
                checked={d.open}
                onChange={(e) =>
                  set(
                    i,
                    e.target.checked
                      ? {
                          open: true,
                          openTime: d.openTime ?? "09:00",
                          closeTime: d.closeTime ?? "18:00",
                        }
                      : { open: false, openTime: null, closeTime: null },
                  )
                }
              />
              Open
            </label>
            {d.open ? (
              <span className="flex items-center gap-2 text-sm">
                <label className="sr-only" htmlFor={`open-${d.weekday}`}>
                  {weekdayName[d.weekday]} opens
                </label>
                <input
                  id={`open-${d.weekday}`}
                  type="time"
                  className="input w-32"
                  disabled={!editable}
                  value={hhmm(d.openTime)}
                  onChange={(e) => set(i, { openTime: e.target.value })}
                />
                to
                <label className="sr-only" htmlFor={`close-${d.weekday}`}>
                  {weekdayName[d.weekday]} closes
                </label>
                <input
                  id={`close-${d.weekday}`}
                  type="time"
                  className="input w-32"
                  disabled={!editable}
                  value={hhmm(d.closeTime)}
                  onChange={(e) => set(i, { closeTime: e.target.value })}
                />
              </span>
            ) : (
              <span className="text-sm text-ink-400">Closed</span>
            )}
          </li>
        ))}
      </ul>
      {editable && (
        <div className="mt-3 flex items-center gap-3">
          <button
            type="button"
            className="btn-primary"
            disabled={update.isPending}
            onClick={() =>
              update.mutate(
                days.map((d) => ({
                  ...d,
                  openTime: d.open ? hhmm(d.openTime) : null,
                  closeTime: d.open ? hhmm(d.closeTime) : null,
                })),
              )
            }
          >
            Save hours
          </button>
          <Saved show={update.isSuccess} />
          <ErrorMessage error={update.error} />
        </div>
      )}
    </div>
  );
}

export function SettingsPage() {
  const { isAdmin } = useAuth();
  const { data, isLoading, error } = useSettings();
  const addHoliday = useAddHoliday();
  const deleteHoliday = useDeleteHoliday();
  const [holiday, setHoliday] = useState({ day: "", name: "" });

  if (isLoading) return <Spinner label="Loading settings" />;
  if (error || !data) return <ErrorMessage error={error} />;

  return (
    <>
      <PageHeader
        title="SLA settings"
        subtitle={
          isAdmin
            ? "Changes apply to new tickets and to tickets whose priority changes."
            : "Only admins can change these settings."
        }
      />
      <div className="flex flex-col gap-6">
        <section className="card p-5" aria-labelledby="policies-h">
          <h2 id="policies-h" className="mb-1 font-semibold">
            Targets by priority
          </h2>
          <p className="mb-3 text-sm text-ink-500">
            Minutes of working time to first reply and to resolution.
          </p>
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="text-left text-xs uppercase tracking-wide text-ink-500">
                <tr>
                  <th scope="col" className="pb-2 pr-3 font-medium">
                    Priority
                  </th>
                  <th scope="col" className="pb-2 pr-3 font-medium">
                    First response
                  </th>
                  <th scope="col" className="pb-2 pr-3 font-medium">
                    Resolution
                  </th>
                  <th scope="col" className="pb-2 pr-3 font-medium">
                    Clock
                  </th>
                  {isAdmin && (
                    <th scope="col" className="pb-2 font-medium">
                      <span className="sr-only">Actions</span>
                    </th>
                  )}
                </tr>
              </thead>
              <tbody className="divide-y divide-ink-100">
                {data.slaPolicies.map((p) => (
                  <PolicyRow key={p.priority} policy={p} editable={isAdmin} />
                ))}
              </tbody>
            </table>
          </div>
        </section>

        <div className="grid gap-6 lg:grid-cols-2">
          <section className="card p-5" aria-labelledby="hours-h">
            <h2 id="hours-h" className="mb-3 font-semibold">
              Business hours
            </h2>
            <HoursForm initial={data.businessHours} editable={isAdmin} />
          </section>

          <section className="card p-5" aria-labelledby="holidays-h">
            <h2 id="holidays-h" className="mb-3 font-semibold">
              Holidays
            </h2>
            <p className="mb-3 text-sm text-ink-500">
              Business-hours clocks don't run on these days.
            </p>
            <ul className="divide-y divide-ink-100">
              {data.holidays.length === 0 && (
                <li className="py-2 text-sm text-ink-500">No holidays yet.</li>
              )}
              {data.holidays.map((h) => (
                <li key={h.id} className="flex items-center justify-between py-2 text-sm">
                  <span>
                    <span className="font-medium tabular-nums">{h.day}</span> · {h.name}
                  </span>
                  {isAdmin && (
                    <button
                      type="button"
                      className="btn-ghost px-2 py-1 text-rose-700"
                      onClick={() => deleteHoliday.mutate(h.id)}
                      aria-label={`Remove ${h.name}`}
                    >
                      Remove
                    </button>
                  )}
                </li>
              ))}
            </ul>
            {isAdmin && (
              <form
                className="mt-3 flex flex-wrap items-end gap-2"
                onSubmit={(e) => {
                  e.preventDefault();
                  addHoliday.mutate(holiday, {
                    onSuccess: () => setHoliday({ day: "", name: "" }),
                  });
                }}
              >
                <div>
                  <label htmlFor="h-day" className="label">
                    Holiday date
                  </label>
                  <input
                    id="h-day"
                    type="date"
                    className="input"
                    required
                    value={holiday.day}
                    onChange={(e) => setHoliday({ ...holiday, day: e.target.value })}
                  />
                </div>
                <div className="flex-1">
                  <label htmlFor="h-name" className="label">
                    Holiday name
                  </label>
                  <input
                    id="h-name"
                    className="input"
                    required
                    value={holiday.name}
                    onChange={(e) => setHoliday({ ...holiday, name: e.target.value })}
                  />
                </div>
                <button
                  type="submit"
                  className="btn-secondary"
                  disabled={addHoliday.isPending || !holiday.day || !holiday.name}
                >
                  Add
                </button>
                <ErrorMessage error={addHoliday.error ?? deleteHoliday.error} className="w-full" />
              </form>
            )}
          </section>
        </div>

        <section className="card p-5" aria-labelledby="ws-h">
          <h2 id="ws-h" className="mb-3 font-semibold">
            Workspace
          </h2>
          <WorkspaceForm initial={data.workspace} editable={isAdmin} />
        </section>
      </div>
    </>
  );
}
