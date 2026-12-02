-- Keep the seat until 30 minutes after the booking starts, then auto-release it.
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
      AND booking_date + start_time + interval '30 minutes' < local_now;

    GET DIAGNOSTICS updated_count = ROW_COUNT;
    RETURN updated_count;
END;
$$;
