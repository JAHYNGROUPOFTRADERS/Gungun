# Stealth — Design Spec

> Android music app design specification (planning draft).

## 1. Brand & Visual Direction
- **App Name:** Stealth
- **Platform:** Android
- **Theme:** Light / Dark / System (TBD)
- **Mood / Style:** (e.g., minimal, expressive, warm, glassmorphic, Material 3)

## 2. Color Palette
| Token | Role | Light | Dark | Notes |
| --- | --- | --- | --- | --- |
| `primary` | Main accent, active controls | `#TBD` | `#TBD` | |
| `secondary` | Supporting accent | `#TBD` | `#TBD` | |
| `background` | App screen background | `#TBD` | `#TBD` | |
| `surface` | Cards, mini-player, sheets | `#TBD` | `#TBD` | |
| `onSurface` | Primary text / icons | `#TBD` | `#TBD` | |
| `onSurfaceVariant` | Secondary text / timestamps | `#TBD` | `#TBD` | |
| `outline` | Dividers, borders | `#TBD` | `#TBD` | |
| `error` | Error states | `#TBD` | `#TBD` | |

## 3. Typography
- **Display / Headings:** (Font family, TBD)
- **Body / UI:** (Font family, TBD)
- **Type Scale:**
  - Screen Title: `24sp` / Bold
  - Section Heading: `18sp` / SemiBold
  - Track Title: `16sp` / Medium
  - Artist / Subtitle: `14sp` / Regular
  - Caption / Duration: `12sp` / Regular

## 4. Layout & Spacing
- **Base grid:** `4dp` / `8dp`
- **Screen horizontal padding:** `16dp`
- **Card corner radius:** `12dp`–`16dp`
- **Bottom navigation height:** TBD
- **Mini-player height:** TBD

## 5. Screens Checklist
Place mockups/screenshots in `screens/` and link them here:

- [ ] Splash / Onboarding
- [ ] Home / Discover
- [ ] Search
- [ ] Now Playing (Full Player)
- [ ] Mini Player (Persistent bar)
- [ ] Queue / Up Next
- [ ] Library (Playlists, Liked Songs, Albums, Artists)
- [ ] Playlist Detail
- [ ] Lyrics View
- [ ] Settings

## 6. Components
- Song List Item (artwork, title, artist, duration, overflow menu)
- Mini Player (artwork, title/artist, play/pause, next, progress bar)
- Full Player Controls (shuffle, previous, play/pause, next, repeat, seek bar)
- Playlist / Album Card
- Bottom Navigation Bar
- Search Bar & Filter Chips

## 7. Icons & Assets
- **Icons (`icons/`):** Vector format preferred (SVG / Android Vector Drawable XML), consistent stroke weight & size (`24dp`).
- **Assets (`assets/`):** App logo, splash artwork, default album placeholder, empty-state illustrations.

## 8. Motion & Transitions
- Mini-player expand/collapse to Now Playing
- Play/pause & like button micro-interactions
- Screen navigation transitions
- Dynamic color / album-art background transition (if planned)
