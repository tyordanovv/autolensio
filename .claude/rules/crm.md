---
paths:
  - "services/api/**/*Crm*"
  - "services/api/**/db/migration/V35__*"
---

# Admin CRM (`/api/admin/crm`)

`CrmNoteController` → `CrmNoteService` is the outbound-sales log over the customer base: notes on a dealer plus the date someone actually reached them. Admin-only in full, with no dealer-facing counterpart — a customer must never see what we wrote about them, which is why none of it hangs off `UserProfileResponse` (that DTO is shared with the dealer's own `/api/users/me`).

- `GET /contacts` is the roll-up the admin user list joins client-side: one row per customer that has notes, from a single `GROUP BY` (`summarizeGroupedByUserId`), so the list stays one extra query however many customers exist.
- `GET/POST /users/{userId}/notes`, `PATCH/DELETE /notes/{noteId}` are the log itself.
- The Telegram morning digest (`team-chat.md`) reads the same roll-up: a new account stays on its "to contact" list until one of its notes carries a contact date. Its "✅ Потърсен" button writes that note (today's date, in the name of the first admin account, saying who pressed it).

**There is no `users.last_contacted_at` column.** "Last contacted" is `MAX(contacted_on)` over the customer's notes (`user_crm_notes`, V35), so it cannot drift from the history that produced it — deleting the note that recorded a call also un-records the call, which is the honest outcome. `lastContactedOn` stays null while every note is note-only ("written about, never actually reached"), which is a different state from having no notes at all, and `lastNoteAt` is deliberately reported alongside it because writing a note is not contacting anyone.

`contacted_on` is a **`DATE`, not a timestamp**: an admin logs "I called them on the 20th", and storing that as an instant makes a late-evening call in Sofia render as the previous day in UTC. Future dates are rejected in the domain model as well as by `@PastOrPresent` — a typo'd year would otherwise win every "last contacted" comparison until real time caught up with it. Edits keep the original `author_user_id` (the note records who spoke to the customer; a typo fix must not rewrite that), and author name/email are resolved live from `users` at read time — batched through `UserQueryPort.findByIds`, never denormalized onto the row.
