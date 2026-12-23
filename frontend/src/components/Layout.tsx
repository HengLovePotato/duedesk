import { useState } from "react";
import { NavLink, Outlet } from "react-router";
import { useAuth } from "../auth/useAuth";
import { Avatar } from "./Avatar";

function Logo() {
  return (
    <span className="flex items-center gap-2 text-lg font-semibold tracking-tight">
      <img src="/favicon.svg" alt="" className="h-7 w-7" />
      Duedesk
    </span>
  );
}

export function Layout() {
  const { user, isStaff, isAdmin, logout } = useAuth();
  const [open, setOpen] = useState(false);
  const links = [
    ...(isStaff ? [{ to: "/", label: "Dashboard", end: true }] : []),
    { to: "/tickets", label: isStaff ? "Tickets" : "My tickets", end: false },
    { to: "/tickets/new", label: "New ticket", end: true },
    ...(isStaff ? [{ to: "/settings", label: "SLA settings", end: false }] : []),
    ...(isAdmin ? [{ to: "/team", label: "Team", end: false }] : []),
  ];

  const nav = (
    <nav aria-label="Main" className="flex flex-col gap-1">
      {links.map((l) => (
        <NavLink
          key={l.to}
          to={l.to}
          end={l.end}
          onClick={() => setOpen(false)}
          className={({ isActive }) =>
            `rounded-lg px-3 py-2 text-sm font-medium transition-colors ${
              isActive ? "bg-white/10 text-white" : "text-ink-200 hover:bg-white/5 hover:text-white"
            }`
          }
        >
          {l.label}
        </NavLink>
      ))}
    </nav>
  );

  const account = user && (
    <div className="flex items-center gap-3 border-t border-white/10 pt-4">
      <Avatar name={user.name} id={user.id} />
      <div className="min-w-0 flex-1">
        <p className="truncate text-sm font-medium text-white">{user.name}</p>
        <p className="text-xs capitalize text-ink-400">{user.role.toLowerCase()}</p>
      </div>
      <button
        type="button"
        onClick={logout}
        className="rounded-md px-2 py-1 text-xs text-ink-200 hover:bg-white/10"
      >
        Sign out
      </button>
    </div>
  );

  return (
    <div className="min-h-screen lg:flex">
      <a
        href="#main"
        className="sr-only focus:not-sr-only focus:absolute focus:left-2 focus:top-2 focus:z-50 focus:rounded focus:bg-white focus:px-3 focus:py-2"
      >
        Skip to content
      </a>
      <aside className="hidden w-60 shrink-0 flex-col justify-between bg-ink-900 p-4 text-white lg:flex lg:sticky lg:top-0 lg:h-screen">
        <div className="flex flex-col gap-6">
          <Logo />
          {nav}
        </div>
        {account}
      </aside>

      <header className="flex items-center justify-between bg-ink-900 px-4 py-3 text-white lg:hidden">
        <Logo />
        <button
          type="button"
          className="rounded-md px-3 py-1.5 text-sm ring-1 ring-white/20"
          aria-expanded={open}
          aria-controls="mobile-nav"
          onClick={() => setOpen((o) => !o)}
        >
          {open ? "Close" : "Menu"}
        </button>
      </header>
      {open && (
        <div id="mobile-nav" className="flex flex-col gap-4 bg-ink-900 px-4 pb-4 lg:hidden">
          {nav}
          {account}
        </div>
      )}

      <main
        id="main"
        className="mx-auto w-full max-w-7xl flex-1 px-4 py-6 sm:px-6 lg:px-10 lg:py-8"
      >
        <Outlet />
      </main>
    </div>
  );
}
