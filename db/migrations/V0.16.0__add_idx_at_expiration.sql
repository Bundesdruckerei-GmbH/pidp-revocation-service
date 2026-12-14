--
-- Copyright 2024-2026 Bundesdruckerei GmbH
-- For the license see the accompanying file LICENSE.MD.
--

CREATE INDEX IF NOT EXISTS pid_master_token_status_expiration_idx ON pid_master_token_status (expiration);
CREATE INDEX IF NOT EXISTS pid_credential_lifecycle_expiration_time_idx ON pid_credential_lifecycle (expiration_time);
