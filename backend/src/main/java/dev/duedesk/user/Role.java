package dev.duedesk.user;

/** What a user may do. Admins and agents are "staff"; requesters raise tickets. */
public enum Role {
  ADMIN,
  AGENT,
  REQUESTER;

  public boolean isStaff() {
    return this != REQUESTER;
  }
}
