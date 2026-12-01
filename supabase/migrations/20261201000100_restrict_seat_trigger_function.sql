-- Trigger functions are executed by their table triggers; clients must not call them directly.
REVOKE ALL
ON FUNCTION public.enforce_room_booking_seat_availability()
FROM PUBLIC, anon, authenticated;
