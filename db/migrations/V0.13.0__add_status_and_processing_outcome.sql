--
-- Copyright 2024-2026 Bundesdruckerei GmbH
-- For the license see the accompanying file LICENSE.MD.
--

-- Status for status_list_reference: operational state of the reference
CREATE TYPE status_list_ref_status AS ENUM ('ACTIVE', 'SUSPENDED');

ALTER TABLE status_list_reference
    ADD COLUMN status status_list_ref_status DEFAULT 'ACTIVE' NOT NULL;

-- Processing outcome for processed_wallet_status_list_token
CREATE TYPE processing_status AS ENUM ('SUCCESS', 'ERROR');

ALTER TABLE processed_wallet_status_list_token
    ADD COLUMN processing_status processing_status DEFAULT 'SUCCESS' NOT NULL,
    ADD COLUMN error_detail TEXT;
