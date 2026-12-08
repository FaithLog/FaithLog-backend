-- Sell the lowest-growth unplaced instances first. Preserve deterministic ordering,
-- the last copy (inventory service/constraint) and all deployed instances.
CREATE OR REPLACE FUNCTION sync_companion_instance_quantity()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
  difference BIGINT;
  removed BIGINT;
BEGIN
  IF TG_OP = 'INSERT' THEN
    difference := NEW.quantity;
  ELSE
    difference := NEW.quantity - OLD.quantity;
  END IF;

  IF difference > 0 THEN
    INSERT INTO companion_instances(user_id,design_id,acquired_at)
    SELECT NEW.user_id, NEW.design_id, now()
    FROM generate_series(1::BIGINT,difference);
  ELSIF difference < 0 THEN
    WITH eligible AS (
      SELECT ci.id
      FROM companion_instances ci
      WHERE ci.user_id=NEW.user_id
        AND ci.design_id=NEW.design_id
        AND NOT EXISTS (
          SELECT 1 FROM garden_placements gp
          WHERE gp.user_id=ci.user_id AND gp.instance_id=ci.id
        )
      ORDER BY ci.level ASC, ci.growth_xp ASC, ci.total_earned_xp ASC,
               ci.care_days ASC, ci.acquired_at DESC, ci.id DESC
      LIMIT -difference FOR UPDATE
    )
    DELETE FROM companion_instances ci USING eligible
    WHERE ci.id=eligible.id;

    GET DIAGNOSTICS removed=ROW_COUNT;
    IF removed <> -difference THEN
      RAISE EXCEPTION 'Not enough unequipped companion instances to sell safely';
    END IF;
  END IF;
  RETURN NEW;
END $$;
