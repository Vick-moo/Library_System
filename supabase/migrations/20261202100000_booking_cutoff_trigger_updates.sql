-- Keep the 30-minute advance-booking cutoff from blocking a check-in update.
CREATE OR REPLACE FUNCTION public.enforce_room_booking_seat_availability()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public, pg_temp
AS $$
DECLARE
    selected_seat public.seat%ROWTYPE;
    local_now timestamp without time zone;
    booking_fields_changed boolean;
BEGIN
    IF NEW.status NOT IN ('booked', 'checked_in') THEN
        RETURN NEW;
    END IF;

    IF TG_OP = 'INSERT' THEN
        booking_fields_changed := true;
    ELSE
        booking_fields_changed :=
            NEW.status IS DISTINCT FROM OLD.status
            OR NEW.room_id IS DISTINCT FROM OLD.room_id
            OR NEW.seat_id IS DISTINCT FROM OLD.seat_id
            OR NEW.booking_date IS DISTINCT FROM OLD.booking_date
            OR NEW.start_time IS DISTINCT FROM OLD.start_time
            OR NEW.end_time IS DISTINCT FROM OLD.end_time;
    END IF;

    local_now := timezone('Asia/Kuala_Lumpur', now());

    IF booking_fields_changed AND NEW.status = 'booked'
       AND NEW.booking_date + NEW.start_time <= local_now + interval '30 minutes' THEN
        RAISE EXCEPTION 'Bookings close 30 minutes before this time slot';
    END IF;

    IF NEW.status = 'checked_in'
       AND NEW.booking_date + NEW.start_time + interval '15 minutes' < local_now THEN
        RAISE EXCEPTION 'The 15-minute check-in window has closed';
    END IF;

    IF NEW.end_time <= NEW.start_time THEN
        RAISE EXCEPTION 'Booking end time must be after start time';
    END IF;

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

REVOKE ALL
ON FUNCTION public.enforce_room_booking_seat_availability()
FROM PUBLIC, anon, authenticated;
