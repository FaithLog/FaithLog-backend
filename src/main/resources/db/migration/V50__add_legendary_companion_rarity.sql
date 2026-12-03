ALTER TABLE companion_designs DROP CONSTRAINT companion_designs_rarity_check;
ALTER TABLE companion_designs ADD CONSTRAINT companion_designs_rarity_check
    CHECK (rarity IN ('COMMON','UNCOMMON','RARE','EPIC','UNIQUE','LEGENDARY','MIRACLE'));

ALTER TABLE companion_sale_prices DROP CONSTRAINT companion_sale_prices_rarity_check;
ALTER TABLE companion_sale_prices ADD CONSTRAINT companion_sale_prices_rarity_check
    CHECK (rarity IN ('COMMON','UNCOMMON','RARE','EPIC','UNIQUE','LEGENDARY','MIRACLE'));

INSERT INTO companion_sale_prices (rarity, unit_price, policy_version)
SELECT 'LEGENDARY', unit_price, policy_version FROM companion_sale_prices WHERE rarity = 'UNIQUE';

UPDATE companion_designs SET rarity = 'LEGENDARY'
WHERE design_id IN ('legendary-cat:unique','winter-reindeer:unique','winter-owl:unique');
