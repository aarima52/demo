# Luxinn — Luxury Hotel Manager

An Android app for hotel front-desk operations, written in Kotlin + Jetpack Compose.

Core features:

- **AI document scanner** (Aadhaar, PAN, Driving Licence, Voter ID, Passport) with multi-orientation OCR, ML Kit Latin **and** Devanagari recognizers, and contextual error correction.
- **Guest registration** with auto-fill from scan, returning-guest detection, multi-side ID upload (camera / gallery / WhatsApp / Files / PDF / DOCX).
- **Rooms & advance bookings**, OTA inbox (MakeMyTrip / Booking.com / Goibibo), occupancy dashboard.
- **PDF tax invoice** with CGST + SGST breakdown, sharable through Android's system chooser.
- **Excel sync + database backup**.

Tech stack: Compose · Material 3 · Room · CameraX · ML Kit · Apache POI · Coil.
