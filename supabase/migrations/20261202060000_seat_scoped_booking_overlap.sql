-- Allow different seats in the same room to be booked for the same time.
-- The trigger still rejects conflicts with whole-room bookings and with the
-- same seat; this exclusion constraint now covers same-seat time overlaps.
ALTER TABLE public.room_booking
    DROP CONSTRAINT IF EXISTS room_booking_no_overlap;

ALTER TABLE public.room_booking
    ADD CONSTRAINT room_booking_no_overlap
    EXCLUDE USING gist (
        seat_id WITH =,
        tsrange((booking_date + start_time), (booking_date + end_time), '[)') WITH &&
    )
    WHERE (status IN ('booked', 'checked_in') AND seat_id IS NOT NULL);
