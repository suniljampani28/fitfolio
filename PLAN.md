# Fitfolio: plan

Fitness-only Android app (Kotlin, Jetpack Compose). Data stays on the phone, no login. Output: APK.
The investments idea was dropped. Two bottom tabs: **Workout** and **Body**.

## Workout tab (built)
- Daily check-in: "Did you go to the gym today?". Yes: take a gym photo to unlock the session. No: the session moves to the next day and the plan shifts.
- 6 training days plus 1 rest day per week: lower strength, upper strength, endurance, lower power, upper muscle, conditioning, rest.
- 52 weeks in blocks of 5 (4 load weeks and 1 deload week), cycling muscle, strength, power and endurance. Block 1 adds lower-body volume (legs read "Under" on the 03.12.2025 InBody report).
- Log sets (kg, reps, minutes or tick) per exercise. Last lift shown per exercise.
- Streak: rest day after the 6th session counts, a missed workout resets it.
- Today's progress bar: sets logged over sets planned. Saved per day for later analytics.
- Target muscle chips for today.

## Body tab (built)
- Add a report by hand every 15 days: date, weight, body fat %, skeletal muscle mass (kg). Muscle % is calculated.
- Due card, latest values with change since the previous report, trend charts, history with delete.
- Photo upload and text reading were tried and removed (read values wrongly).

## Next
1. Garmin Vivoactive 5 data through Health Connect (workouts, heart rate, sleep, steps, calories). Confirmed Garmin Connect writes these.
2. Weekly sets per muscle against a target.
3. Reminders (daily check-in, 15-day body report).
4. Automatic weight progression suggestions.
5. Analytics from saved daily completion percentages.
6. Home-screen widget (streak and today's progress).
