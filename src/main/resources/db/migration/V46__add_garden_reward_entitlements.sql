ALTER TABLE companion_instances ADD COLUMN affection_peak INTEGER NOT NULL DEFAULT 0 CHECK (affection_peak BETWEEN 0 AND 100);
ALTER TABLE companion_instances ADD COLUMN nickname VARCHAR(32);
-- The live affection meter starts full. Unlock progress comes only from
-- completed care actions, including the existing deduplicated operation history.
UPDATE companion_instances ci SET affection_peak = history.earned
FROM (
    SELECT instance_id, LEAST(100, SUM(CASE split_part(request_fingerprint, ':', 2)
        WHEN 'FEED' THEN 4 WHEN 'PET' THEN 22 WHEN 'PLAY' THEN 7 ELSE 0 END))::INTEGER AS earned
    FROM companion_instance_operations WHERE kind = 'CARE' GROUP BY instance_id
) history
WHERE ci.id = history.instance_id;

CREATE TABLE garden_reward_items (
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    item_id VARCHAR(80) NOT NULL,
    item_kind VARCHAR(20) NOT NULL CHECK (item_kind IN ('DECORATION','BACKGROUND')),
    PRIMARY KEY (user_id, item_id)
);
CREATE TABLE garden_reward_settings (
    user_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    background_id VARCHAR(80),
    FOREIGN KEY (user_id, background_id) REFERENCES garden_reward_items(user_id, item_id)
);
CREATE TABLE garden_weekly_reward_claims (
    campus_id BIGINT NOT NULL REFERENCES campuses(id) ON DELETE CASCADE,
    week_start DATE NOT NULL,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    PRIMARY KEY (campus_id, week_start, user_id)
);
ALTER TABLE garden_reward_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE garden_reward_settings ENABLE ROW LEVEL SECURITY;
ALTER TABLE garden_weekly_reward_claims ENABLE ROW LEVEL SECURITY;

CREATE FUNCTION preserve_companion_affection_peak() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.affection_peak >= 90 AND NEW.design_id <> 'jesus:miracle' THEN
        INSERT INTO garden_reward_items (user_id, item_id, item_kind)
        VALUES (NEW.user_id, 'bond-' || split_part(NEW.design_id, ':', 1), 'DECORATION')
        ON CONFLICT DO NOTHING;
    END IF;
    RETURN NEW;
END $$;

INSERT INTO garden_reward_items (user_id, item_id, item_kind)
SELECT DISTINCT user_id, 'bond-' || split_part(design_id, ':', 1), 'DECORATION'
FROM companion_instances WHERE affection_peak >= 90 AND design_id <> 'jesus:miracle'
ON CONFLICT DO NOTHING;
CREATE TRIGGER preserve_companion_affection_peak
AFTER UPDATE OF affection_peak ON companion_instances FOR EACH ROW
EXECUTE FUNCTION preserve_companion_affection_peak();

INSERT INTO garden_reward_items (user_id, item_id, item_kind)
SELECT DISTINCT user_id, 'season-' || season || suffix, kind
FROM (
    SELECT user_id, CASE EXTRACT(MONTH FROM season_start)
        WHEN 3 THEN 'spring' WHEN 6 THEN 'summer' WHEN 9 THEN 'autumn' ELSE 'winter' END AS season
    FROM garden_season_progress WHERE claimed
) completed
CROSS JOIN (VALUES ('-decoration','DECORATION'),('-background','BACKGROUND')) AS rewards(suffix,kind)
ON CONFLICT DO NOTHING;
