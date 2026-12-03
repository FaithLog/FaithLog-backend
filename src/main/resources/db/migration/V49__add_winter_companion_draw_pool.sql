ALTER TABLE companion_pool_versions
    ADD COLUMN starts_at TIMESTAMPTZ,
    ADD COLUMN ends_at TIMESTAMPTZ,
    ADD CONSTRAINT ck_companion_pool_window CHECK (
        (starts_at IS NULL AND ends_at IS NULL)
        OR (starts_at IS NOT NULL AND ends_at IS NOT NULL AND starts_at < ends_at)
    );

INSERT INTO companion_designs(design_id, species_code, species_name, style_code, name, rarity, asset_key, catalog_order)
VALUES
    ('winter-reindeer:unique', 'winter-reindeer', '성탄 종소리 순록', 'unique', '성탄 종소리 순록', 'UNIQUE', 'winter-reindeer:unique', 132),
    ('winter-owl:unique', 'winter-owl', '베들레헴 별 올빼미', 'unique', '베들레헴 별 올빼미', 'UNIQUE', 'winter-owl:unique', 133);

INSERT INTO companion_pool_versions(pool_version, name, unit_cost, active, starts_at, ends_at)
VALUES ('winter-2026', '겨울 한정 친구 뽑기', 100, true,
        TIMESTAMPTZ '2026-12-01 00:00:00+09', TIMESTAMPTZ '2027-03-01 00:00:00+09');

INSERT INTO companion_pool_entries(pool_version, design_id, weight)
SELECT 'winter-2026', design_id, weight * 9699
FROM companion_pool_entries WHERE pool_version = 'standard-v1';

INSERT INTO companion_pool_entries VALUES
    ('winter-2026', 'winter-reindeer:unique', 1300000),
    ('winter-2026', 'winter-owl:unique', 1300000),
    ('winter-2026', 'legendary-cat:unique', 1300000),
    ('winter-2026', 'jesus:miracle', 13000);
