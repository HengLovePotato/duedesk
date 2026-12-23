import { afterEach, describe, expect, it, vi } from "vitest";
import { api, ApiError, setUnauthorizedListener, tokenStore, toQuery } from "../api/client";
import { jsonResponse } from "../test/render";

afterEach(() => {
  vi.unstubAllGlobals();
  setUnauthorizedListener(null);
});

describe("api", () => {
  it("sends JSON with the bearer token", async () => {
    tokenStore.set("abc");
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse({ ok: true }));
    vi.stubGlobal("fetch", fetchMock);
    await expect(
      api("/api/v1/tickets", { method: "POST", body: { subject: "x" } }),
    ).resolves.toEqual({ ok: true });
    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe("/api/v1/tickets");
    expect(init.method).toBe("POST");
    expect(init.headers.Authorization).toBe("Bearer abc");
    expect(init.headers["Content-Type"]).toBe("application/json");
    expect(init.body).toBe('{"subject":"x"}');
  });

  it("turns problem details into ApiError with field errors", async () => {
    vi.stubGlobal(
      "fetch",
      vi
        .fn()
        .mockResolvedValue(
          jsonResponse(
            {
              code: "validation_failed",
              detail: "Some fields need attention.",
              errors: { subject: "must not be blank" },
            },
            400,
          ),
        ),
    );
    const err = await api("/x").catch((e) => e);
    expect(err).toBeInstanceOf(ApiError);
    expect(err.status).toBe(400);
    expect(err.code).toBe("validation_failed");
    expect(err.message).toBe("Some fields need attention.");
    expect(err.fieldErrors).toEqual({ subject: "must not be blank" });
  });

  it("reports network failures clearly", async () => {
    vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new TypeError("Failed to fetch")));
    await expect(api("/x")).rejects.toMatchObject({ code: "network_error", status: 0 });
  });

  it("handles empty 204 responses", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response(null, { status: 204 })));
    await expect(api("/x", { method: "DELETE" })).resolves.toBeUndefined();
  });

  it("signals an expired session only when a token was sent", async () => {
    const listener = vi.fn();
    setUnauthorizedListener(listener);
    vi.stubGlobal(
      "fetch",
      vi.fn().mockImplementation(async () => jsonResponse({ code: "unauthorized" }, 401)),
    );
    await api("/x").catch(() => {});
    expect(listener).not.toHaveBeenCalled();
    tokenStore.set("expired");
    await api("/x").catch(() => {});
    expect(listener).toHaveBeenCalledOnce();
  });
});

describe("toQuery", () => {
  it("skips empty values and joins arrays", () => {
    expect(
      toQuery({ status: ["NEW", "OPEN"], q: "", assignee: undefined, page: 0, sla: null }),
    ).toBe("?status=NEW%2COPEN&page=0");
    expect(toQuery({ status: [] })).toBe("");
  });
});
