import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { ApiError } from "../api/client";
import { Composer } from "../pages/TicketDetailPage";

describe("Composer", () => {
  it("lets staff send an internal note", async () => {
    const onSend = vi.fn().mockResolvedValue(undefined);
    render(<Composer isStaff allowed={["PENDING", "RESOLVED"]} disabled={false} onSend={onSend} />);
    await userEvent.click(screen.getByRole("radio", { name: "Internal note" }));
    await userEvent.type(screen.getByLabelText("Internal note"), "Check the NAS");
    await userEvent.click(screen.getByRole("button", { name: "Add note" }));
    expect(onSend).toHaveBeenCalledWith("Check the NAS", true, undefined);
    expect(screen.getByLabelText("Internal note")).toHaveValue("");
  });

  it("can reply and change status in one step", async () => {
    const onSend = vi.fn().mockResolvedValue(undefined);
    render(<Composer isStaff allowed={["PENDING", "RESOLVED"]} disabled={false} onSend={onSend} />);
    await userEvent.type(screen.getByLabelText("Reply"), "Could you send a photo?");
    await userEvent.selectOptions(screen.getByLabelText("and set status"), "PENDING");
    await userEvent.click(screen.getByRole("button", { name: "Send reply" }));
    expect(onSend).toHaveBeenCalledWith("Could you send a photo?", false, "PENDING");
  });

  it("gives requesters a plain reply box", async () => {
    const onSend = vi.fn().mockResolvedValue(undefined);
    render(<Composer isStaff={false} allowed={[]} disabled={false} onSend={onSend} />);
    expect(screen.queryByRole("radio")).toBeNull();
    expect(screen.queryByLabelText("and set status")).toBeNull();
    expect(screen.getByRole("button", { name: "Send reply" })).toBeDisabled();
  });

  it("keeps the draft and shows the error when sending fails", async () => {
    const onSend = vi
      .fn()
      .mockRejectedValue(new ApiError(409, "ticket_closed", "This ticket is closed."));
    render(<Composer isStaff={false} allowed={[]} disabled={false} onSend={onSend} />);
    await userEvent.type(screen.getByLabelText("Reply"), "Hello?");
    await userEvent.click(screen.getByRole("button", { name: "Send reply" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("This ticket is closed.");
    expect(screen.getByLabelText("Reply")).toHaveValue("Hello?");
  });
});
