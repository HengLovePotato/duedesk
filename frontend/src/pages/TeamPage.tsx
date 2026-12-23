import { useState, type FormEvent } from "react";
import { ApiError } from "../api/client";
import { useCreateUser, useUpdateUser, useUsers } from "../api/hooks";
import type { Role } from "../api/types";
import { useAuth } from "../auth/useAuth";
import { Avatar } from "../components/Avatar";
import { ErrorMessage } from "../components/ErrorMessage";
import { PageHeader } from "../components/PageHeader";
import { Spinner } from "../components/Spinner";

const ROLES: Role[] = ["ADMIN", "AGENT", "REQUESTER"];

export function TeamPage() {
  const { user: me } = useAuth();
  const { data, isLoading, error } = useUsers(false);
  const create = useCreateUser();
  const update = useUpdateUser();
  const [form, setForm] = useState({ name: "", email: "", password: "", role: "AGENT" as Role });
  const fieldErrors = create.error instanceof ApiError ? create.error.fieldErrors : {};

  function submit(e: FormEvent) {
    e.preventDefault();
    create.mutate(form, {
      onSuccess: () => setForm({ name: "", email: "", password: "", role: "AGENT" }),
    });
  }

  return (
    <>
      <PageHeader
        title="Team"
        subtitle="Admins manage settings and people. Agents work tickets. Requesters raise them."
      />
      <div className="grid gap-6 lg:grid-cols-[1fr_22rem]">
        <section className="card overflow-hidden" aria-label="People">
          {isLoading ? (
            <Spinner label="Loading people" />
          ) : error ? (
            <ErrorMessage error={error} className="m-4" />
          ) : (
            <ul className="divide-y divide-ink-100">
              {data?.map((u) => (
                <li
                  key={u.id}
                  className={`flex flex-wrap items-center gap-3 px-4 py-3 ${u.active ? "" : "opacity-60"}`}
                >
                  <Avatar name={u.name} id={u.id} />
                  <div className="min-w-0 flex-1">
                    <p className="truncate font-medium">
                      {u.name}
                      {u.id === me?.id && <span className="ml-1 text-xs text-ink-500">(you)</span>}
                    </p>
                    <p className="truncate text-xs text-ink-500">{u.email}</p>
                  </div>
                  <label className="sr-only" htmlFor={`role-${u.id}`}>
                    Role for {u.name}
                  </label>
                  <select
                    id={`role-${u.id}`}
                    className="input w-36 py-1.5"
                    value={u.role}
                    disabled={u.id === me?.id || update.isPending}
                    onChange={(e) => update.mutate({ id: u.id, role: e.target.value as Role })}
                  >
                    {ROLES.map((r) => (
                      <option key={r} value={r}>
                        {r.charAt(0) + r.slice(1).toLowerCase()}
                      </option>
                    ))}
                  </select>
                  <button
                    type="button"
                    className={
                      u.active ? "btn-danger px-2.5 py-1.5" : "btn-secondary px-2.5 py-1.5"
                    }
                    disabled={u.id === me?.id || update.isPending}
                    onClick={() => update.mutate({ id: u.id, active: !u.active })}
                  >
                    {u.active ? "Deactivate" : "Reactivate"}
                  </button>
                </li>
              ))}
            </ul>
          )}
          <ErrorMessage error={update.error} className="m-4" />
        </section>

        <section className="card p-5" aria-labelledby="add-h">
          <h2 id="add-h" className="mb-4 font-semibold">
            Add someone
          </h2>
          <form onSubmit={submit} className="flex flex-col gap-3" noValidate>
            {(["name", "email", "password"] as const).map((k) => (
              <div key={k}>
                <label htmlFor={`new-${k}`} className="label capitalize">
                  {k}
                </label>
                <input
                  id={`new-${k}`}
                  type={k === "password" ? "password" : k === "email" ? "email" : "text"}
                  autoComplete="off"
                  className="input"
                  value={form[k]}
                  onChange={(e) => setForm({ ...form, [k]: e.target.value })}
                />
                {fieldErrors[k] && <p className="mt-1 text-xs text-rose-700">{fieldErrors[k]}</p>}
              </div>
            ))}
            <div>
              <label htmlFor="new-role" className="label">
                Role
              </label>
              <select
                id="new-role"
                className="input"
                value={form.role}
                onChange={(e) => setForm({ ...form, role: e.target.value as Role })}
              >
                {ROLES.map((r) => (
                  <option key={r} value={r}>
                    {r.charAt(0) + r.slice(1).toLowerCase()}
                  </option>
                ))}
              </select>
            </div>
            <ErrorMessage error={Object.keys(fieldErrors).length ? null : create.error} />
            <button type="submit" className="btn-primary" disabled={create.isPending}>
              Add person
            </button>
          </form>
        </section>
      </div>
    </>
  );
}
