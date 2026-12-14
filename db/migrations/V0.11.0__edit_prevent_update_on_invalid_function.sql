--
-- Copyright 2024-2026 Bundesdruckerei GmbH
-- For the license see the accompanying file LICENSE.MD.
--

CREATE OR REPLACE FUNCTION prevent_update_on_invalid()
RETURNS TRIGGER AS $$
BEGIN
    IF OLD.status = 'INVALID' AND NEW.status <> OLD.status THEN
        RAISE EXCEPTION 'Cannot change status that is INVALID';
END IF;
RETURN NEW;
END;
$$ LANGUAGE plpgsql;
