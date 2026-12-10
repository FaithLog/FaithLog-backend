-- V24 also added an implicit 0/30-only column CHECK. V47 widened only
-- ck_calendar_reward_claim, which already enforces the exact mission amount
-- and claimed/unclaimed state (including historical 30P).
ALTER TABLE calendar_daily_rewards DROP CONSTRAINT calendar_daily_rewards_points_check;
