--
-- Copyright 2024-2026 Bundesdruckerei GmbH
-- For the license see the accompanying file LICENSE.MD.
--

ALTER TABLE pid_master_token_status
    ADD COLUMN
        client_id VARCHAR;
