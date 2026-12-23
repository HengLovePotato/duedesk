import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { Route, Routes } from "react-router";
import { LoginPage } from "../pages/LoginPage";
import { jsonResponse, renderWithProviders } from "../test/render";

afterEach(() => vi.unstubAllGlobals());

function app() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/" element={<p>Signed in home</p>} />
    </Routes>
  );
}

describe("LoginPage", () => {
  it("fills demo credentials and signs in", async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      jsonResponse({
        token: "t",
        expiresAt: "2026-12-21T18:00:00Z",
        user: {
          id: 2,
          email: "aisha@duedesk.test",
          name: "Aisha",
          role: "AGENT",
          active: true,
          createdAt: "",
        },
      }),
    );
    vi.stubGlobal("fetch", fetchMock);
    renderWithProviders(app(), { route: "/login" });
    await userEvent.click(screen.getByRole("button", { name: "Agent" }));
    expect(screen.getByLabelText("Email")).toHaveValue("aisha@duedesk.test");
    await userEvent.click(screen.getByRole("button", { name: "Sign in" }));
    expect(await screen.findByText("Signed in home")).toBeInTheDocument();
    expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({
      email: "aisha@duedesk.test",
      password: "duedesk-demo",
    });
    expect(localStorage.getItem("duedesk.token")).toBe("t");
  });

  it("shows the server's message when sign-in fails", async () => {
    vi.stubGlobal(
      "fetch",
      vi
        .fn()
        .mockResolvedValue(
          jsonResponse({ code: "unauthorized", detail: "Email or password is incorrect." }, 401),
        ),
    );
    renderWithProviders(app(), { route: "/login" });
    await userEvent.type(screen.getByLabelText("Email"), "x@example.com");
    await userEvent.type(screen.getByLabelText("Password"), "nope-nope");
    await userEvent.click(screen.getByRole("button", { name: "Sign in" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Email or password is incorrect.");
  });
});
