-- Create a server-only signing key once. It is never shipped in the Android app.
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM vault.decrypted_secrets
        WHERE name = 'seat_kiosk_hmac_secret'
    ) THEN
        PERFORM vault.create_secret(
            encode(extensions.gen_random_bytes(32), 'hex'),
            'seat_kiosk_hmac_secret',
            'Server-side key for rotating seat kiosk codes',
            NULL
        );
    END IF;
END;
$$;

-- Internal HMAC code for a room and a three-minute bucket.
CREATE OR REPLACE FUNCTION public._seat_kiosk_code(p_room_id uuid, p_bucket bigint)
RETURNS text
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = pg_catalog, public, extensions, vault, pg_temp
AS $$
DECLARE
    signing_secret text;
    digest_value bytea;
    code_number bigint;
BEGIN
    SELECT decrypted_secret
    INTO signing_secret
    FROM vault.decrypted_secrets
    WHERE name = 'seat_kiosk_hmac_secret'
    LIMIT 1;

    IF signing_secret IS NULL THEN
        RAISE EXCEPTION 'Kiosk signing key is not configured';
    END IF;

    digest_value := extensions.hmac(
        p_room_id::text || ':' || p_bucket::text,
        signing_secret,
        'sha256'
    );
    code_number := (
        get_byte(digest_value, 0)::bigint * 16777216 +
        get_byte(digest_value, 1)::bigint * 65536 +
        get_byte(digest_value, 2)::bigint * 256 +
        get_byte(digest_value, 3)::bigint
    ) % 900000 + 100000;

    RETURN lpad(code_number::text, 6, '0');
END;
$$;

REVOKE ALL ON FUNCTION public._seat_kiosk_code(uuid, bigint) FROM PUBLIC, anon, authenticated;

-- Only staff may display the rotating code on a dedicated kiosk screen.
CREATE OR REPLACE FUNCTION public.staff_room_kiosk_code(p_room_id uuid)
RETURNS TABLE (code text, seconds_left integer)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public, extensions, vault, pg_temp
AS $$
DECLARE
    epoch_seconds bigint;
BEGIN
    IF auth.uid() IS NULL
       OR NOT public.has_staff_role(ARRAY['admin', 'librarian', 'assistant']::text[]) THEN
        RAISE EXCEPTION 'Staff access required' USING ERRCODE = '42501';
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM public.room
        WHERE room_id = p_room_id AND status = 'available'
    ) THEN
        RAISE EXCEPTION 'Room is not available';
    END IF;

    epoch_seconds := floor(extract(epoch FROM clock_timestamp()))::bigint;
    code := public._seat_kiosk_code(p_room_id, epoch_seconds / 180);
    seconds_left := (180 - (epoch_seconds % 180))::integer;
    RETURN NEXT;
END;
$$;

REVOKE ALL ON FUNCTION public.staff_room_kiosk_code(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.staff_room_kiosk_code(uuid) TO authenticated;

-- Students can only check in their own active booking with the room's current
-- or immediately previous code, allowing a small clock/refresh grace window.
CREATE OR REPLACE FUNCTION public.student_check_in(p_booking_id uuid, p_code text)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public, extensions, vault, pg_temp
AS $$
DECLARE
    booking public.room_booking%ROWTYPE;
    student_number text;
    local_now timestamp without time zone;
    epoch_seconds bigint;
    current_bucket bigint;
    current_code text;
    previous_code text;
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = '28000';
    END IF;

    student_number := public.current_student_no();
    IF student_number IS NULL THEN
        RAISE EXCEPTION 'A student account is required' USING ERRCODE = '42501';
    END IF;

    SELECT b.*
    INTO booking
    FROM public.room_booking AS b
    WHERE b.booking_id = p_booking_id
      AND b.student_no = student_number
      AND b.status = 'booked'
    FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Booking is not active or does not belong to this student';
    END IF;

    local_now := timezone('Asia/Kuala_Lumpur', now());
    IF booking.booking_date + booking.start_time + interval '15 minutes' < local_now THEN
        RAISE EXCEPTION 'The 15-minute check-in window has closed';
    END IF;

    epoch_seconds := floor(extract(epoch FROM clock_timestamp()))::bigint;
    current_bucket := epoch_seconds / 180;
    current_code := public._seat_kiosk_code(booking.room_id, current_bucket);
    previous_code := public._seat_kiosk_code(booking.room_id, current_bucket - 1);

    IF p_code IS NULL
       OR btrim(p_code) NOT IN (current_code, previous_code) THEN
        RAISE EXCEPTION 'Invalid or expired kiosk code' USING ERRCODE = '22023';
    END IF;

    UPDATE public.room_booking
    SET status = 'checked_in',
        checked_in_at = clock_timestamp()
    WHERE booking_id = booking.booking_id;

    RETURN true;
END;
$$;

REVOKE ALL ON FUNCTION public.student_check_in(uuid, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.student_check_in(uuid, text) TO authenticated;
