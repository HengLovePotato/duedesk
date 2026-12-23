import type { ReactNode } from "react";
import { Navigate, useLocation } from "react-router";
import { Spinner } from "../components/Spinner";
import { useAuth } from "./useAuth";

export function RequireAuth({ children, role }: { children: ReactNode; role?: "staff" | "admin" }) {
  const { user, loading, isStaff, isAdmin } = useAuth();
  const location = useLocation();
  if (loading) return <Spinner label="Signing you in" />;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  if (role === "staff" && !isStaff) return <Navigate to="/tickets" replace />;
  if (role === "admin" && !isAdmin) return <Navigate to="/" replace />;
  return <>{children}</>;
}
