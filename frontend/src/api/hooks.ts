import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api, toQuery } from "./client";
import type {
  BusinessDay,
  Dashboard,
  Holiday,
  Page,
  Priority,
  Role,
  Settings,
  SlaPolicy,
  TicketDetail,
  TicketStatus,
  TicketSummary,
  User,
  Workspace,
} from "./types";

export interface TicketQuery {
  status?: TicketStatus[];
  priority?: Priority[];
  assignee?: string;
  sla?: string;
  q?: string;
  sort?: string;
  page?: number;
  size?: number;
}

export const keys = {
  tickets: ["tickets"] as const,
  ticketList: (q: TicketQuery) => ["tickets", "list", q] as const,
  ticket: (id: number) => ["tickets", "detail", id] as const,
  dashboard: ["dashboard"] as const,
  settings: ["settings"] as const,
  users: (staffOnly: boolean) => ["users", staffOnly] as const,
};

/** SLA timers move with the clock, so live views refresh every minute. */
const LIVE = 60_000;

export function useTickets(query: TicketQuery) {
  return useQuery({
    queryKey: keys.ticketList(query),
    queryFn: ({ signal }) =>
      api<Page<TicketSummary>>(`/api/v1/tickets${toQuery({ ...query })}`, { signal }),
    placeholderData: keepPreviousData,
    refetchInterval: LIVE,
  });
}

export function useTicket(id: number) {
  return useQuery({
    queryKey: keys.ticket(id),
    queryFn: ({ signal }) => api<TicketDetail>(`/api/v1/tickets/${id}`, { signal }),
    refetchInterval: LIVE,
  });
}

export function useDashboard(enabled = true) {
  return useQuery({
    queryKey: keys.dashboard,
    queryFn: ({ signal }) => api<Dashboard>("/api/v1/dashboard", { signal }),
    refetchInterval: LIVE,
    enabled,
  });
}

export function useSettings(enabled = true) {
  return useQuery({
    queryKey: keys.settings,
    queryFn: ({ signal }) => api<Settings>("/api/v1/settings", { signal }),
    enabled,
  });
}

export function useUsers(staffOnly = true, enabled = true) {
  return useQuery({
    queryKey: keys.users(staffOnly),
    queryFn: ({ signal }) => api<User[]>(`/api/v1/users?staffOnly=${staffOnly}`, { signal }),
    enabled,
  });
}

/** Every ticket mutation returns the fresh detail; store it and refresh lists. */
function useTicketMutation<V>(fn: (vars: V) => Promise<TicketDetail>) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: fn,
    onSuccess: (detail) => {
      qc.setQueryData(keys.ticket(detail.ticket.id), detail);
      void qc.invalidateQueries({ queryKey: ["tickets", "list"] });
      void qc.invalidateQueries({ queryKey: keys.dashboard });
    },
  });
}

export interface NewTicket {
  subject: string;
  description: string;
  priority?: Priority;
  requesterId?: number;
}

export const useCreateTicket = () =>
  useTicketMutation((body: NewTicket) =>
    api<TicketDetail>("/api/v1/tickets", { method: "POST", body }),
  );

export const useAssign = (id: number) =>
  useTicketMutation((assigneeId: number | null) =>
    api<TicketDetail>(`/api/v1/tickets/${id}/assignee`, { method: "PUT", body: { assigneeId } }),
  );

export const useChangePriority = (id: number) =>
  useTicketMutation((priority: Priority) =>
    api<TicketDetail>(`/api/v1/tickets/${id}/priority`, { method: "PUT", body: { priority } }),
  );

export const useTransition = (id: number) =>
  useTicketMutation((status: TicketStatus) =>
    api<TicketDetail>(`/api/v1/tickets/${id}/transitions`, { method: "POST", body: { status } }),
  );

export interface NewComment {
  body: string;
  internal?: boolean;
  status?: TicketStatus;
}

export const useComment = (id: number) =>
  useTicketMutation((body: NewComment) =>
    api<TicketDetail>(`/api/v1/tickets/${id}/comments`, { method: "POST", body }),
  );

function useSettingsMutation<V, R>(fn: (vars: V) => Promise<R>) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: fn,
    onSuccess: () => void qc.invalidateQueries({ queryKey: keys.settings }),
  });
}

export const useUpdateWorkspace = () =>
  useSettingsMutation((body: Workspace) =>
    api<Workspace>("/api/v1/settings/workspace", { method: "PUT", body }),
  );

export const useUpdateBusinessHours = () =>
  useSettingsMutation((days: BusinessDay[]) =>
    api<BusinessDay[]>("/api/v1/settings/business-hours", { method: "PUT", body: { days } }),
  );

export const useAddHoliday = () =>
  useSettingsMutation((body: { day: string; name: string }) =>
    api<Holiday>("/api/v1/settings/holidays", { method: "POST", body }),
  );

export const useDeleteHoliday = () =>
  useSettingsMutation((id: number) =>
    api<void>(`/api/v1/settings/holidays/${id}`, { method: "DELETE" }),
  );

export const useUpdatePolicy = () =>
  useSettingsMutation((p: SlaPolicy) =>
    api<SlaPolicy>(`/api/v1/settings/sla-policies/${p.priority}`, {
      method: "PUT",
      body: {
        firstResponseMinutes: p.firstResponseMinutes,
        resolutionMinutes: p.resolutionMinutes,
        businessHoursOnly: p.businessHoursOnly,
      },
    }),
  );

export function useCreateUser() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: { email: string; name: string; password: string; role: Role }) =>
      api<User>("/api/v1/users", { method: "POST", body }),
    onSuccess: () => void qc.invalidateQueries({ queryKey: ["users"] }),
  });
}

export function useUpdateUser() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, ...body }: { id: number; name?: string; role?: Role; active?: boolean }) =>
      api<User>(`/api/v1/users/${id}`, { method: "PATCH", body }),
    onSuccess: () => void qc.invalidateQueries({ queryKey: ["users"] }),
  });
}
