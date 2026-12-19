---
paths:
  - "services/api/**/domain/model/auth/User.java"
  - "services/api/**/UserEntity*"
  - "services/api/**/UserPersistenceAdapter*"
  - "services/api/**/db/migration/**"
---

# `users` table ↔ `User` domain model

**Every `users` column must be carried by the `User` domain model, both ways through `UserEntityMapper`.** `UserPersistenceAdapter.save` maps the domain object into a *brand-new* `UserEntity` and merges it, so any column the model doesn't hold is written back as NULL. `storefront_url` was missing and therefore cleared on every ordinary save — including `AuthenticateUserService`'s `save(user.withLastLogin())`, i.e. on every single login, which silently disconnected the scraper's nightly auto-mapping. Fixed, and pinned by `UserEntityMapperTest`; add new columns to the model and both mapper directions together, or the same class of data loss returns.

`google_subject` (V43) is one of those columns: dropping it from the mapper would unlink Google on every login. `password_hash` is nullable since V43 (Google-created accounts), so never call `getPasswordHash().value()` without `hasPassword()`; use `User.isPasswordValid`, which is false for a password-less account.

**Unverified accounts are deleted** 30 days after registration by `DataRetentionJob`, with their tokens, usage, settings, garage cars and email log, unless a CRM note, campaign, imported listing or transport trip, load or reveal refers to them (`DataRetentionPersistenceAdapter.deleteUnverifiedAccounts`, one statement). A new table that holds a user id belongs in that statement.
