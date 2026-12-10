-- Admin-side CRM log: what we said to a customer and when we last actually reached them.
--
-- One table, not a note table plus a users.last_contacted_at column: "when was this dealer
-- last contacted" is then MAX(contacted_on) over the log, a fact derived from the entries
-- themselves, so it can never silently disagree with the history that produced it.
--
-- contacted_on is a DATE, not a timestamp: an admin logs "I called them on the 20th", and
-- storing that as an instant would make a late-evening call in Sofia display as the previous
-- day once rendered in UTC. It is nullable - a note is allowed to be just a note.
CREATE TABLE user_crm_notes (
    id             BIGSERIAL    NOT NULL,
    user_id        VARCHAR(255) NOT NULL,
    author_user_id VARCHAR(255) NOT NULL,
    note           TEXT         NOT NULL,
    contacted_on   DATE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT user_crm_notes_pkey PRIMARY KEY (id),
    CONSTRAINT fk_crm_note_user   FOREIGN KEY (user_id)        REFERENCES users(id),
    CONSTRAINT fk_crm_note_author FOREIGN KEY (author_user_id) REFERENCES users(id)
);

CREATE INDEX idx_crm_notes_user ON user_crm_notes(user_id, created_at DESC);

COMMENT ON TABLE user_crm_notes IS 'Admin-written CRM notes about a customer, each optionally recording a contact date. Never exposed to the customer.';
COMMENT ON COLUMN user_crm_notes.user_id IS 'The customer the note is about.';
COMMENT ON COLUMN user_crm_notes.author_user_id IS 'The admin who wrote the note. Display name/email is resolved live from users, never denormalized here.';
COMMENT ON COLUMN user_crm_notes.contacted_on IS 'Date the customer was actually contacted, or NULL when the entry is only a note. MAX over a customer is their "last contacted" date.';
