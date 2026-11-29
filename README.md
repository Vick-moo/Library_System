# Library System — Smart School Library Management System

AMCS2194 Mini Project · TAR UMT · Group 2

Native Android application (Kotlin + Jetpack Compose) backed by Supabase.

| | |
|---|---|
| Language / UI | Kotlin, Jetpack Compose, Material 3 |
| Backend | Supabase (Postgres + Auth + Storage) |
| minSdk / targetSdk | 26 / 37 |
| Build | Gradle 9.6.0, JDK 25 toolchain |

## Getting started

1. Clone the repository.
2. Open the **project root** in Android Studio (the folder containing `settings.gradle.kts`, not `app/`).
3. Let Gradle sync, then Run.

`local.properties` is gitignored, so Android Studio creates it with only `sdk.dir`.
You do **not** need to add Supabase credentials — they are read from the committed
`supabase.properties`.

If you do want to point at a different project, copy `local.properties.example` to
`local.properties` and set `SUPABASE_URL` / `SUPABASE_ANON_KEY` there; those values
take priority over `supabase.properties`.

### If the build stops with "Missing Supabase credentials"

Neither `local.properties` nor `supabase.properties` supplied a URL and key.
Check that `supabase.properties` exists at the project root. Do not leave the
values blank — blank credentials compile into the APK, every request fails, and
the app reports *"Connection lost"*, which is misleading.

## Project layout

```
app/src/main/java/com/example/librarysystem/
  data/          repositories + Supabase client + models
  ui/auth/       login, register, OTP verify
  ui/books/      catalogue, book detail, reviews
  ui/borrow/     borrow desk (staff) and my loans (student)
  ui/manage/     staff book and copy management
  ui/seats/      space booking
  ui/calendar/   booking calendar
  ui/fines/      fine desk
  ui/damage/     damage reports
  ui/trends/     popular books analytics
  ui/profile/    profile
```

## Security note

`SUPABASE_ANON_KEY` in `supabase.properties` is a public client key — it is
compiled into every APK, and Row Level Security is what protects the data. RLS is
enabled on all tables. Never commit the `service_role` key.

Reading lists are private by policy: `reading_list` and `reading_list_item` only
allow access where `student_no = current_student_no()`, with no staff policy, so
staff cannot read them even through the API.
