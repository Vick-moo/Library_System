-- Limit each student to one seat per date/time, not one active booking overall.
DROP INDEX IF EXISTS public.room_booking_one_active_per_student;

CREATE UNIQUE INDEX IF NOT EXISTS room_booking_one_active_per_student_slot_uidx
    ON public.room_booking (student_no, booking_date, start_time)
    WHERE status IN ('booked', 'checked_in');
