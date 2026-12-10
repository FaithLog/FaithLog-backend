-- Rename only the public display metadata; retain IDs, ownership, growth and weights.
UPDATE companion_designs
SET name = '이로이', species_name = '이로이'
WHERE design_id = 'legendary-cat:unique';
