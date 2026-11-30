INSERT INTO companion_designs(design_id, species_code, species_name, style_code, name, rarity, asset_key, catalog_order)
VALUES ('legendary-cat:unique', 'legendary-cat', '전설 고양이', 'unique', '전설 고양이', 'UNIQUE', 'legendary-cat:unique', 131);

UPDATE companion_pool_versions SET active = false WHERE active = true;
INSERT INTO companion_pool_versions VALUES ('standard-v3', '전설 고양이 동물 뽑기', 100, true);

-- Original designs share 98.99% in their existing proportions.
-- The 130,000,000 tickets also include 1% cat and 0.01% miracle.
INSERT INTO companion_pool_entries(pool_version, design_id, weight)
SELECT 'standard-v3', design_id, weight * 9899
FROM companion_pool_entries WHERE pool_version = 'standard-v1';

INSERT INTO companion_pool_entries VALUES
    ('standard-v3', 'legendary-cat:unique', 1300000),
    ('standard-v3', 'jesus:miracle', 13000);
