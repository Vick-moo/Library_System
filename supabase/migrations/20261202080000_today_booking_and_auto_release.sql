-- Use the database scheduler to expire no-show bookings without relying on a
-- student reopening the app.
CREATE EXTENSION IF NOT EXISTS pg_cron WITH SCHEMA pg_catalog;
GRANT USAGE ON SCHEMA cron TO postgres;
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA cron TO postgres;

CREATE OR REPLACE FUNCTION public.release_expired_seat_bookings()
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public, pg_temp
AS $$
DECLARE
    local_now timestamp without time zone;
    updated_count integer;
BEGIN
    local_now := timezone('Asia/Kuala_Lumpur', now());

    UPDATE public.room_booking
    SET status = 'no_show'
    WHERE status = 'booked'
      AND booking_date + start_time + interval '15 minutes' < local_now;

    GET DIAGNOSTICS updated_count = ROW_COUNT;
    RETURN updated_count;
END;
$$;

REVOKE ALL ON FUNCTION public.release_expired_seat_bookings() FROM PUBLIC, anon, authenticated;

-- Also sweep before returning seat availability, so a seat is released as
-- soon as another user checks the same date/time.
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
VOLATILE
SECURITY DEFINER
SET search_path = pg_catalog, public, pg_temp
AS $$
DECLARE
    local_now timestamp without time zone;
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = '28000';
    END IF;

    PERFORM public.release_expired_seat_bookings();
    local_now := timezone('Asia/Kuala_Lumpur', now());

    RETURN QUERY
    SELECT
        s.seat_id,
        s.seat_no,
        (
            s.status = 'available'
            AND p_start_time >= s.daily_open_time
            AND (p_start_time + interval '1 hour')::time <= s.daily_close_time
            AND p_booking_date + p_start_time > local_now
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
    local_now timestamp without time zone;
BEGIN
    IF NEW.status NOT IN ('booked', 'checked_in') THEN
        RETURN NEW;
    END IF;

    local_now := timezone('Asia/Kuala_Lumpur', now());
    IF NEW.booking_date + NEW.start_time <= local_now THEN
        RAISE EXCEPTION 'This time slot has already started';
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

-- Run every minute; the 15-minute no-show grace is handled by the function.
DO $$
DECLARE
    existing_job_id bigint;
BEGIN
    SELECT jobid
    INTO existing_job_id
    FROM cron.job
    WHERE jobname = 'release-expired-seat-bookings'
    LIMIT 1;

    IF existing_job_id IS NOT NULL THEN
        PERFORM cron.unschedule(existing_job_id);
    END IF;

    PERFORM cron.schedule(
        'release-expired-seat-bookings',
        '* * * * *',
        'select public.release_expired_seat_bookings();'
    );
END;
$$;
