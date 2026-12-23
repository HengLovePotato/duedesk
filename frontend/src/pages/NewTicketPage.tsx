import { useState, type FormEvent } from "react";
import { useNavigate } from "react-router";
import { ApiError } from "../api/client";
import { useCreateTicket, useSettings, useUsers } from "../api/hooks";
import { PRIORITIES, type Priority } from "../api/types";
import { useAuth } from "../auth/useAuth";
import { ErrorMessage } from "../components/ErrorMessage";
import { PageHeader } from "../components/PageHeader";
import { formatTarget, priorityLabel } from "../lib/format";

export function NewTicketPage() {
  const { isStaff, user } = useAuth();
  const navigate = useNavigate();
  const create = useCreateTicket();
  const settings = useSettings(isStaff);
  const people = useUsers(false, user?.role === "ADMIN");
  const [subject, setSubject] = useState("");
  const [description, setDescription] = useState("");
  const [priority, setPriority] = useState<Priority>("NORMAL");
  const [requesterId, setRequesterId] = useState("");

  const fieldErrors = create.error instanceof ApiError ? create.error.fieldErrors : {};
  const policy = settings.data?.slaPolicies.find((p) => p.priority === priority);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    const detail = await create.mutateAsync({
      subject,
      description,
      ...(isStaff ? { priority } : {}),
      ...(isStaff && requesterId ? { requesterId: Number(requesterId) } : {}),
    });
    navigate(`/tickets/${detail.ticket.id}`);
  }

  return (
    <>
      <PageHeader
        title="New ticket"
        subtitle={
          isStaff
            ? "Log a request on someone's behalf or for yourself."
            : "Tell the team what's going on. We'll reply here."
        }
      />
      <form
        onSubmit={(e) => void onSubmit(e).catch(() => {})}
        className="card flex max-w-2xl flex-col gap-5 p-5 sm:p-6"
        noValidate
      >
        <div>
          <label htmlFor="subject" className="label">
            Subject
          </label>
          <input
            id="subject"
            className="input"
            maxLength={200}
            required
            value={subject}
            onChange={(e) => setSubject(e.target.value)}
            placeholder="e.g. Card terminal keeps rebooting"
            aria-invalid={Boolean(fieldErrors.subject)}
          />
          {fieldErrors.subject && (
            <p className="mt-1 text-xs text-rose-700">Subject {fieldErrors.subject}</p>
          )}
        </div>
        <div>
          <label htmlFor="description" className="label">
            What's happening?
          </label>
          <textarea
            id="description"
            className="input min-h-36"
            required
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            placeholder="What you expected, what happened, and anything you've tried."
            aria-invalid={Boolean(fieldErrors.description)}
          />
          {fieldErrors.description && (
            <p className="mt-1 text-xs text-rose-700">Description {fieldErrors.description}</p>
          )}
        </div>
        {isStaff && (
          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label htmlFor="priority" className="label">
                Priority
              </label>
              <select
                id="priority"
                className="input"
                value={priority}
                onChange={(e) => setPriority(e.target.value as Priority)}
              >
                {PRIORITIES.map((p) => (
                  <option key={p} value={p}>
                    {priorityLabel[p]}
                  </option>
                ))}
              </select>
              {policy && (
                <p className="mt-1 text-xs text-ink-500">
                  Reply within {formatTarget(policy.firstResponseMinutes)}, resolve within{" "}
                  {formatTarget(policy.resolutionMinutes)}{" "}
                  {policy.businessHoursOnly ? "business hours" : "(24/7)"}.
                </p>
              )}
            </div>
            {user?.role === "ADMIN" && (
              <div>
                <label htmlFor="requester" className="label">
                  Requester
                </label>
                <select
                  id="requester"
                  className="input"
                  value={requesterId}
                  onChange={(e) => setRequesterId(e.target.value)}
                >
                  <option value="">Me ({user.name})</option>
                  {people.data
                    ?.filter((u) => u.role === "REQUESTER" && u.active)
                    .map((u) => (
                      <option key={u.id} value={u.id}>
                        {u.name}
                      </option>
                    ))}
                </select>
              </div>
            )}
          </div>
        )}
        <ErrorMessage error={Object.keys(fieldErrors).length ? null : create.error} />
        <div className="flex gap-2">
          <button
            type="submit"
            className="btn-primary"
            disabled={create.isPending || !subject.trim() || !description.trim()}
          >
            {create.isPending ? "Submitting…" : "Submit ticket"}
          </button>
          <button type="button" className="btn-ghost" onClick={() => navigate(-1)}>
            Cancel
          </button>
        </div>
      </form>
    </>
  );
}
