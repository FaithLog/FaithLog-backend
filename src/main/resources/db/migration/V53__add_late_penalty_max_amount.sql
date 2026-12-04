ALTER TABLE penalty_rules ADD COLUMN max_amount integer NOT NULL DEFAULT 0;

ALTER TABLE penalty_rules
    ADD CONSTRAINT ck_penalty_rules_max_amount
        CHECK (max_amount >= 0 AND (max_amount = 0 OR calculation_type = 'LATE_MINUTE'));
