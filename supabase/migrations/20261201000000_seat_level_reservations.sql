-- Add seat-level booking to the existing room/seat schema.
ALTER TABLE public.room_booking
    ADD COLUMN IF NOT EXISTS seat_id uuid
    REFERENCES public.seat (seat_id) ON DELETE RESTRICT;

CREATE UNIQUE INDEX IF NOT EXISTS room_booking_active_seat_slot_uidx
    ON public.room_booking (seat_id, booking_date, start_time)
    WHERE seat_id IS NOT NULL AND status IN ('booked', 'checked_in');

COMMENT ON COLUMN public.room_booking.seat_id IS
    'Individual seat selected for this room booking; NULL is reserved for legacy whole-room bookings.';

-- The current seat table is empty; create one seat per configured room capacity.
INSERT INTO public.seat (room_id, seat_no, status)
SELECT r.room_id, 'S' || lpad(n.seat_number::text, 2, '0'), 'available'
FROM public.room AS r
CROSS JOIN LATERAL generate_series(1, r.capacity) AS n(seat_number)
WHERE r.status = 'available'
ON CONFLICT (room_id, seat_no) DO NOTHING;

CREATE OR REPLACE FUNCTION public.available_room_seats(
    p_room_id uuid,
    p_booking_date date,
    p_start_time time without time zone
)
RETURNS TABLE (
    seat_id uuid,
    seat_no text,
    is_available boolean
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = pg_catalog, public, pg_temp
AS $$
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = '28000';
    END IF;

    RETURN QUERY
    SELECT
        s.seat_id,
        s.seat_no,
        (
            s.status = 'available'
            AND p_start_time >= s.daily_open_time
            AND (p_start_time + interval '1 hour')::time <= s.daily_close_time
            AND NOT EXISTS (
                SELECT 1
                FROM public.room_booking AS b
                WHERE b.room_id = s.room_id
                  AND b.booking_date = p_booking_date
                  AND b.status IN ('booked', 'checked_in')
                  AND b.start_time < (p_start_time + interval '1 hour')::time
                  AND b.end_time > p_start_time
                  AND (b.seat_id IS NULL OR b.seat_id = s.seat_id)
            )
        ) AS is_available
    FROM public.seat AS s
    JOIN public.room AS r ON r.room_id = s.room_id
    WHERE s.room_id = p_room_id
      AND r.status = 'available'
    ORDER BY s.seat_no;
END;
$$;

REVOKE ALL ON FUNCTION public.available_room_seats(uuid, date, time) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.available_room_seats(uuid, date, time) FROM anon;
GRANT EXECUTE ON FUNCTION public.available_room_seats(uuid, date, time) TO authenticated;

CREATE OR REPLACE FUNCTION public.enforce_room_booking_seat_availability()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public, pg_temp
AS $$
DECLARE
    selected_seat public.seat%ROWTYPE;
BEGIN
    IF NEW.status NOT IN ('booked', 'checked_in') THEN
        RETURN NEW;
    END IF;

    IF NEW.end_time <= NEW.start_time THEN
        RAISE EXCEPTION 'Booking end time must be after start time';
    END IF;

    -- Serialize slot claims for this room and student before checking overlaps.
    PERFORM pg_advisory_xact_lock(
        hashtextextended('room:' || NEW.room_id::text || ':' || NEW.booking_date::text, 0)
    );
    PERFORM pg_advisory_xact_lock(
        hashtextextended('student:' || NEW.student_no || ':' || NEW.booking_date::text, 0)
    );

    IF NEW.seat_id IS NOT NULL THEN
        SELECT *
        INTO selected_seat
        FROM public.seat AS s
        WHERE s.seat_id = NEW.seat_id
        FOR SHARE;

        IF NOT FOUND THEN
            RAISE EXCEPTION 'Selected seat does not exist';
        END IF;
        IF selected_seat.room_id <> NEW.room_id THEN
            RAISE EXCEPTION 'Selected seat does not belong to this room';
        END IF;
        IF selected_seat.status <> 'available' THEN
            RAISE EXCEPTION 'Selected seat is not available';
        END IF;
        IF NEW.start_time < selected_seat.daily_open_time
           OR NEW.end_time > selected_seat.daily_close_time THEN
            RAISE EXCEPTION 'Selected time is outside this seat''s opening hours';
        END IF;
    END IF;

    IF EXISTS (
        SELECT 1
        FROM public.room_booking AS b
        WHERE b.booking_id IS DISTINCT FROM NEW.booking_id
          AND b.room_id = NEW.room_id
          AND b.booking_date = NEW.booking_date
          AND b.status IN ('booked', 'checked_in')
          AND b.start_time < NEW.end_time
          AND b.end_time > NEW.start_time
          AND (NEW.seat_id IS NULL OR b.seat_id IS NULL OR b.seat_id = NEW.seat_id)
    ) THEN
        RAISE EXCEPTION 'This seat or room is already booked for that time'
            USING ERRCODE = '23505';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM public.room_booking AS b
        WHERE b.booking_id IS DISTINCT FROM NEW.booking_id
          AND b.student_no = NEW.student_no
          AND b.booking_date = NEW.booking_date
          AND b.status IN ('booked', 'checked_in')
          AND b.start_time < NEW.end_time
          AND b.end_time > NEW.start_time
    ) THEN
        RAISE EXCEPTION 'You already booked this time slot'
            USING ERRCODE = '23505';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS room_booking_seat_availability_check ON public.room_booking;
CREATE TRIGGER room_booking_seat_availability_check
    BEFORE INSERT OR UPDATE ON public.room_booking
    FOR EACH ROW
    EXECUTE FUNCTION public.enforce_room_booking_seat_availability();
