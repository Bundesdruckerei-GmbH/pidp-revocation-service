--
-- Copyright 2024-2026 Bundesdruckerei GmbH
-- For the license see the accompanying file LICENSE.MD.
--

ALTER TABLE pid_master_token_status
    ADD COLUMN created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT '2026-10-01 00:00:00+02:00';

CREATE INDEX IF NOT EXISTS pid_master_token_status_pseudonym_status_idx ON pid_master_token_status (pseudonym, status);
