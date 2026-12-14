--
-- Copyright 2024-2026 Bundesdruckerei GmbH
-- For the license see the accompanying file LICENSE.MD.
--

ALTER TABLE wallet_instance_status_reference
    ALTER COLUMN expires_at DROP DEFAULT;
