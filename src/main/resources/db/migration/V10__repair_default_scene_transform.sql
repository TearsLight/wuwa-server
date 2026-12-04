-- Instance 8's BornPosition/BornRotation from InstanceDungeon.json. Older
-- Java-created players had nullable or zero coordinates and spawned inside
-- world geometry.
UPDATE player_last_scene
SET position_x = -143200.0,
    position_y = 63380.0,
    position_z = 7610.0,
    rotation_x = COALESCE(rotation_x, 0.0),
    rotation_y = COALESCE(rotation_y, 45.0),
    rotation_z = COALESCE(rotation_z, 0.0),
    updated_at = CURRENT_TIMESTAMP
WHERE instance_id = 8
  AND (
      position_x IS NULL OR position_y IS NULL OR position_z IS NULL
      OR (position_x = 0.0 AND position_y = 0.0 AND position_z = 0.0)
  );
