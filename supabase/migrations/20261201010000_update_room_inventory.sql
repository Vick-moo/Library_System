-- Align the available rooms with the requested inventory while preserving
-- existing room IDs and bookings.
UPDATE public.room
SET name = 'Computer Room 1', capacity = 10
WHERE name = 'Games Room A' AND room_type = 'computer_room';

UPDATE public.room
SET name = 'Computer Room 2', capacity = 10
WHERE name = 'Games Room B' AND room_type = 'computer_room';

UPDATE public.room
SET capacity = 20
WHERE name = 'Study Room A' AND room_type = 'study_room';

UPDATE public.room
SET capacity = 20
WHERE name = 'Study Room B' AND room_type = 'study_room';

-- These two rooms have no bookings, so reuse them for discussion rooms.
UPDATE public.room
SET name = 'Discussion Room 1', room_type = 'discussion_room', capacity = 1
WHERE name = 'Study Room C' AND room_type = 'study_room';

UPDATE public.room
SET name = 'Discussion Room 2', room_type = 'discussion_room', capacity = 1
WHERE name = 'Study Room D' AND room_type = 'study_room';

INSERT INTO public.room (name, room_type, capacity, status)
SELECT 'Discussion Room 3', 'discussion_room', 1, 'available'
WHERE NOT EXISTS (
    SELECT 1
    FROM public.room
    WHERE name = 'Discussion Room 3'
      AND room_type = 'discussion_room'
);

-- Keep any seat that is already referenced by a booking, but take it out of
-- circulation if the room capacity has been reduced below its position.
WITH ranked_seats AS (
    SELECT
        s.seat_id,
        s.room_id,
        r.capacity,
        row_number() OVER (PARTITION BY s.room_id ORDER BY s.seat_no) AS seat_rank
    FROM public.seat AS s
    JOIN public.room AS r ON r.room_id = s.room_id
)
UPDATE public.seat AS s
SET status = 'maintenance'
FROM ranked_seats AS ranked
WHERE s.seat_id = ranked.seat_id
  AND ranked.seat_rank > ranked.capacity
  AND EXISTS (
      SELECT 1
      FROM public.room_booking AS b
      WHERE b.seat_id = s.seat_id
  );

WITH ranked_seats AS (
    SELECT
        s.seat_id,
        s.room_id,
        r.capacity,
        row_number() OVER (PARTITION BY s.room_id ORDER BY s.seat_no) AS seat_rank
    FROM public.seat AS s
    JOIN public.room AS r ON r.room_id = s.room_id
)
DELETE FROM public.seat AS s
USING ranked_seats AS ranked
WHERE s.seat_id = ranked.seat_id
  AND ranked.seat_rank > ranked.capacity
  AND NOT EXISTS (
      SELECT 1
      FROM public.room_booking AS b
      WHERE b.seat_id = s.seat_id
  );

-- Create any seats newly required by the updated capacities.
INSERT INTO public.seat (room_id, seat_no, status)
SELECT
    r.room_id,
    'S' || lpad(n.seat_number::text, 2, '0'),
    'available'
FROM public.room AS r
CROSS JOIN LATERAL generate_series(1, r.capacity) AS n(seat_number)
WHERE r.status = 'available'
ON CONFLICT (room_id, seat_no) DO NOTHING;
