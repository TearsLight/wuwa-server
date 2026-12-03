-- The Java server no longer imports zigrika's sandbox state. Rename the
-- branding that the old template left in the players table.
UPDATE players
SET display_name = '漂泊者',
    updated_at = CURRENT_TIMESTAMP
WHERE display_name IN ('ReversedRooms', 'Reversed Rooms');
