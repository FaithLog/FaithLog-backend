ALTER TABLE calendar_daily_rewards DROP CONSTRAINT ck_calendar_reward_claim;

ALTER TABLE calendar_daily_rewards ADD CONSTRAINT ck_calendar_reward_claim CHECK (
    (claimed_at IS NULL AND points = 0)
    OR (claimed_at IS NOT NULL AND (
        points = 30
        OR (mission IN ('QUIET_TIME', 'PRAYER') AND points = 50)
        OR (mission = 'BIBLE' AND points = 100)
    ))
);
