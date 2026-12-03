INSERT INTO companion_pool_versions(pool_version,name,unit_cost,active,starts_at,ends_at)
SELECT CASE pool_version WHEN 'standard-v3' THEN 'standard-v4' ELSE 'winter-2026-v2' END,
       name,unit_cost,true,starts_at,ends_at
FROM companion_pool_versions WHERE pool_version IN ('standard-v3','winter-2026');

WITH targets(rarity, tickets) AS (
    VALUES ('COMMON',191061000::bigint), ('UNCOMMON',97500000), ('RARE',50700000),
           ('EPIC',31200000), ('UNIQUE',15600000)
), ranked AS (
    SELECT e.design_id, e.weight, t.tickets,
           sum(e.weight) OVER (PARTITION BY d.rarity ORDER BY e.design_id COLLATE "C") AS cumulative,
           sum(e.weight) OVER (PARTITION BY d.rarity) AS total
    FROM companion_pool_entries e
    JOIN companion_designs d ON d.design_id = e.design_id
    JOIN targets t ON t.rarity = d.rarity
    WHERE e.pool_version = 'standard-v1'
)
INSERT INTO companion_pool_entries(pool_version,design_id,weight)
SELECT pools.version, ranked.design_id,
       (tickets * cumulative / total - tickets * (cumulative - weight) / total)::integer
FROM ranked CROSS JOIN (VALUES ('standard-v4'), ('winter-2026-v2')) AS pools(version);

INSERT INTO companion_pool_entries VALUES
    ('standard-v4', 'legendary-cat:unique', 3900000),
    ('standard-v4', 'jesus:miracle', 39000),
    ('winter-2026-v2', 'legendary-cat:unique', 1300000),
    ('winter-2026-v2', 'winter-reindeer:unique', 1300000),
    ('winter-2026-v2', 'winter-owl:unique', 1300000),
    ('winter-2026-v2', 'jesus:miracle', 39000);

UPDATE companion_pool_versions SET active = false WHERE pool_version IN ('standard-v3','winter-2026');
