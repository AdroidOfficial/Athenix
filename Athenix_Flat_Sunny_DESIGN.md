---
name: Athenix Flat Sunny
colors:
  surface: '#fff8e7'
  surface-dim: '#f1dfb9'
  surface-bright: '#fff8e7'
  surface-container-lowest: '#ffffff'
  surface-container-low: '#fff4da'
  surface-container: '#fcedcf'
  surface-container-high: '#f7e6c3'
  surface-container-highest: '#f1dfb9'
  on-surface: '#231f20'
  on-surface-variant: '#4a4340'
  inverse-surface: '#231f20'
  inverse-on-surface: '#fff8e7'
  outline: '#7a6f68'
  outline-variant: '#e2d5be'
  surface-tint: '#ffc93c'
  primary: '#ffc93c'
  on-primary: '#231f20'
  primary-container: '#ffe9a8'
  on-primary-container: '#231f20'
  inverse-primary: '#ffc93c'
  secondary: '#19b5a5'
  on-secondary: '#231f20'
  secondary-container: '#bdf0ea'
  on-secondary-container: '#231f20'
  tertiary: '#ff6b57'
  on-tertiary: '#231f20'
  tertiary-container: '#ffd8d1'
  on-tertiary-container: '#231f20'
  error: '#ff6b57'
  on-error: '#231f20'
  error-container: '#ffd8d1'
  on-error-container: '#231f20'
  primary-fixed: '#ffe9a8'
  primary-fixed-dim: '#ffc93c'
  on-primary-fixed: '#231f20'
  on-primary-fixed-variant: '#231f20'
  secondary-fixed: '#bdf0ea'
  secondary-fixed-dim: '#19b5a5'
  on-secondary-fixed: '#231f20'
  on-secondary-fixed-variant: '#231f20'
  tertiary-fixed: '#ffd8d1'
  tertiary-fixed-dim: '#ff6b57'
  on-tertiary-fixed: '#231f20'
  on-tertiary-fixed-variant: '#231f20'
  background: '#fff8e7'
  on-background: '#231f20'
  surface-variant: '#f7e6c3'
typography:
  headline-lg:
    fontFamily: Nunito
    fontSize: 28px
    fontWeight: '800'
    lineHeight: 36px
  headline-md:
    fontFamily: Nunito
    fontSize: 22px
    fontWeight: '700'
    lineHeight: 28px
  title-md:
    fontFamily: Nunito
    fontSize: 16px
    fontWeight: '600'
    lineHeight: 24px
  body-lg:
    fontFamily: Nunito
    fontSize: 16px
    fontWeight: '400'
    lineHeight: 24px
  body-md:
    fontFamily: Nunito
    fontSize: 14px
    fontWeight: '400'
    lineHeight: 20px
  label-lg:
    fontFamily: Nunito
    fontSize: 14px
    fontWeight: '600'
    lineHeight: 18px
rounded:
  sm: 0.375rem
  DEFAULT: 0.5rem
  md: 0.75rem
  lg: 1.25rem
  xl: 1.5rem
  full: 9999px
spacing:
  gutter: 1rem
  margin: 1.25rem
  space-xs: 0.25rem
  space-sm: 0.5rem
  space-md: 1rem
  space-lg: 1.5rem
  space-xl: 2rem
---

# Athenix Flat Sunny: Design System Document

> Light theme. This is the primary and only theme shipped in the Android app. A dark companion exists only for Stitch dark-variant screens (see Athenix Flat Night). Replaces the former "IBM Plex Corporate System".

## Brand & Style

Athenix is a document scanner for students: pick a photo of a page, get a clean scanned look, export a PDF. The style is **flat, clean, and modern**, with a bright and friendly palette.

Design Read: student utility app, flat solid color, generous whitespace, calm structure. ENERGY 3 of 5, RHYTHM 2 of 5, MOTION 1 of 5.

The look comes from solid color blocks, clear type, thin outlines, and plenty of space. It never comes from effects.

Absolute bans for every screen, state, and mockup:
- **No gradients.** Every fill is one solid color. No gradient backgrounds, buttons, cards, overlays, or text.
- **No emoji.** Not in UI text, labels, empty states, success messages, buttons, file names, or illustrations. Do not use emoji-style or sticker-style icons either.
- **No shadows.** Elevation is zero everywhere. Separation comes from color contrast and thin outlines.
- **No glow, no blur, no glassmorphism, no 3D, no glossy highlights, no inner shadows, no textures, no noise.**

The app name "Athenix" is plain text only. No logo is designed here. If a logo spot is needed, leave a labeled placeholder box `[LOGO]`.

## Colors

Use only these colors. Do not add a fourth hue. Every fill is solid.

| Role | Name | Hex | Use |
| --- | --- | --- | --- |
| Primary | Sunny Yellow | `#FFC93C` | Main buttons, the hero card on Beranda |
| Secondary | Fresh Teal | `#19B5A5` | App bars, selected chips and segments, step indicator, PDF label |
| Accent | Coral | `#FF6B57` | Scan line, success marker, error marker. One or two spots per screen at most |
| Background | Cream | `#FFF8E7` | Every screen background |
| Ink | Ink | `#231F20` | All text and icons |
| Card | White | `#FFFFFF` | Card surfaces only |

Rules:
- Text and icons on yellow, teal, and coral are always **Ink**, never white. Approximate contrast: Ink on yellow about 10.6:1, on teal about 6.3:1, on coral about 5.8:1, on cream above 14:1. Verify in a contrast checker.
- Never set yellow or coral text on cream. Use them only as fills with Ink text.
- No blue, no purple, no neon.
- Selected states never rely on color alone: add a check icon or a thicker border.
- Light mode only.

## Typography

- **Font family:** Nunito for headings and body. Fallback: sans-serif.
- Big bold headlines, small calm body text. That contrast is the typographic personality.
- Sentence case everywhere. No ALL CAPS, no letter-spacing tricks, no text effects.

## Layout & Spacing

- 8px rhythm. Screen margin 20px, gutter 16px.
- One focal point per screen. Do not give every section the same weight.
- Whitespace is the main design tool. Prefer fewer elements with more room over dense layouts.
- Vary composition between screens: Beranda is a hero card plus list, Pilih Gambar is a photo grid, Pratinjau is a large image with controls beneath, Memproses is one centered object, Hasil is a centered paper preview, Riwayat is a uniform list.
- Primary actions sit at the bottom of the screen, in thumb reach.
- Minimum touch target 48px. No overflow from 320px to 600px width.

## Elevation & Depth (flat)

- Elevation is zero. No shadows anywhere, including cards, buttons, the paper preview, bottom bar, and top bar.
- Depth is shown only by:
  1. Solid fill contrast (white card on cream, yellow card on cream).
  2. A 1px warm outline (`outline-variant`, `#E2D5BE`) on white cards and the paper preview.
  3. A 2px teal outline on selected items and the secondary button.
- Bars (top and bottom) are separated from content by a 1px outline line, not a shadow.

## Shapes

Mixed radii by role:
- 20px (`lg`): main cards.
- 12px (`md`): buttons, inputs, segmented switch.
- 8px (`DEFAULT`): chips.
- 6px (`sm`): thumbnails and small labels.
- Fully round only for circular markers (selection check, success circle, slider thumb, crop handles).
- Do not make every element a pill.

## Iconography

- Filled, chunky, rounded-end icons in Ink, one consistent set (Material Symbols Rounded, Filled).
- Meaning must match the action: gallery (Image), crop (Crop), rotate (RotateRight), share (Share), history (History), PDF (PictureAsPdf), back (ArrowBack), search (Search), delete (Delete), home (Home).
- Banned: emoji, sparkle, magic wand, star, robot, rocket, lightbulb used as decoration, multicolor icons, icons with gradients or shadows.
- Decorative icons get no accessibility label. Functional icons always do.

## Signature Motif: The Scan Line

A flat 3px coral bar with rounded ends, running horizontally across a document drawing or thumbnail. Solid color, no glow.
- Appears on: Beranda hero card (static), Memproses (animated up and down, about 1.8 seconds per sweep), Hasil PDF success marker (static), empty-state drawings (static).
- Appears nowhere else. Not a divider, not a decoration.
- With system animations disabled, show it static.

## Illustration

- Flat vector drawings only: a white document rectangle with a folded top-right corner and a few gray text lines, drawn with solid shapes and no gradients.
- No stock illustrations, no 3D blobs, no mascots, no people, no emoji.
- Photos in mockups must look like real document photos (notebook page, printed paper, ID card on a desk).

## UX Flow

### Core job and fast path
One job: turn a photo of a document into a clean PDF. The shortest path must take four taps and no typing:
1. Beranda: tap "Pilih Gambar dari Galeri".
2. Pilih Gambar: tap a photo, then "Lanjutkan".
3. Pratinjau dan Edit: tap "Buat PDF" (defaults are already good: filter Hitam Putih, corners pre-placed, brightness and contrast at 100%).
4. Hasil PDF: tap "Buka PDF".

Everything else (crop adjustment, filter change, sliders, rename, share) is optional and never blocks the fast path.

### Flow map

| Screen | User goal | Primary action (yellow, bottom) | Other actions | Back behavior |
| --- | --- | --- | --- | --- |
| Beranda | Start a scan or revisit one | Pilih Gambar dari Galeri | Open a recent item, Lihat Semua, history icon, bottom nav | Exits app |
| Pilih Gambar | Choose one photo | Lanjutkan (disabled until a photo is selected) | Buka galeri sistem, back | Returns to Beranda |
| Pratinjau dan Edit | Check the result, adjust if needed | Buat PDF | Asli / Hasil Scan switch, Putar, Potong, filter chips, sliders, Atur ulang | Returns to Pilih Gambar, keeps the chosen photo selected |
| Memproses | Wait | none | none while loading. On error: Coba Lagi, Kembali ke Pratinjau | Blocked while loading, with a short message |
| Hasil PDF | Open, share, or finish | Buka PDF | Bagikan, edit file name, Scan Gambar Lain | Goes to Beranda, never back into Memproses |
| Riwayat | Find an earlier scan | Open a history card | Search, delete with undo, bottom nav | Returns to Beranda |

### Step indicator
- Pilih Gambar, Pratinjau dan Edit, Memproses, and Hasil PDF show a flat three-segment bar below the top bar with the text "Langkah 1 dari 3" (Pilih), "Langkah 2 dari 3" (Edit), "Langkah 3 dari 3" (Hasil). Memproses and Hasil PDF both count as step 3.
- Segments are 4px high, rounded ends. Done and current segments are teal, upcoming segments are `outline-variant`.
- Beranda and Riwayat do not show it.

### Interaction principles
- **One primary action per screen**, always yellow, always at the bottom, always labeled with a verb and the result ("Buat PDF", not "Lanjut").
- **No dead ends.** Every state has a way forward or back: errors offer retry and return, empty states offer the next action, permission denial offers a settings shortcut.
- **No modal dialogs** except system permission prompts. Use inline states and snackbars. Destructive actions (delete from history) happen immediately with an "Urungkan" snackbar, no confirmation dialog.
- **Auto-save history.** A history entry is created automatically when the PDF succeeds. There is no save step. File rename is optional and never blocks leaving the screen.
- **Live preview.** Filter, rotate, crop, and slider changes update the preview within about 300ms. Show a small teal progress ring in the corner of the preview while updating, never block the image.
- **Progress feedback.** If processing takes longer than about 300ms, show the Memproses screen. Under that, go straight to Hasil PDF.
- **Preserve state.** Rotating the phone or returning from the PDF viewer keeps the selected photo, filter, and settings.
- **Forgiving edits.** "Atur ulang" restores defaults. "Asli" filter shows the untouched photo.
- **Plain error language.** Say what happened and what to do next in one sentence. No error codes, no blame.
- **Consistency.** The same action has the same label and position on every screen.

## Components

### Buttons
- **Primary:** solid yellow fill, Ink text, 52px high, 12px radius, full width, no outline, no shadow. Disabled: 40% opacity of the same fill and text, plus the label stays readable.
- **Secondary:** white fill, 2px teal outline, Ink text, same size.
- **Text button:** Ink text, 48px touch area, underline on focus.

### Top bar
- Teal solid background, Ink title and icons, back arrow on the left when not on a root screen, 1px outline line at the bottom edge only if it touches a cream area.
- Beranda is the exception: cream background, the text "Athenix" at the left, history icon at the right.
- No profile avatar and no settings icon. They have no function here.

### Bottom navigation
- Two items: Beranda and Riwayat. Cream background, 1px top outline. Active item shows a solid teal rounded indicator behind the icon, Ink icon and label. Visible only on those two root screens.

### Cards
- White fill, 20px radius, 1px `outline-variant` border, no shadow.
- History card: thumbnail (6px radius), original image file name, date and time accessed, a small solid teal "PDF" label (6px radius, Ink text). On Beranda the newest card is larger. On Riwayat all cards are the same size.

### Chips and segmented switch
- Chips: white fill with 1px outline when idle, solid teal fill with a check icon when selected, 8px radius.
- Segmented switch "Asli" | "Hasil Scan": active segment solid teal, inactive white, 12px radius.

### Sliders
- Solid teal active track, `outline-variant` inactive track, Ink thumb, percentage at the right of the label.

### Document preview and crop
- Image inside a white 20px card with a 1px outline. Four crop handles (solid teal circle, 2px Ink outline, 28px drawn, 48px touch area) joined by a dashed teal line.

### Step indicator
- See UX Flow. Flat bars only.

### Status components
- **Loading:** centered document thumbnail with the animated scan line, one line of text.
- **Empty:** flat document drawing with a static scan line, a short title, one line of help text, one action button.
- **Error:** solid coral circle with an Ink exclamation mark, plain message, one primary and optionally one secondary action.

## Screens

All UI text is Indonesian. No emoji anywhere.

1. **Beranda:** headline "Ubah foto dokumen jadi hasil scan". Solid yellow hero card with a flat document drawing, a static scan line, and a white button "Pilih Gambar dari Galeri". Section "Riwayat Terbaru" with up to 3 cards and the link "Lihat Semua". Empty state when there is no history.
2. **Pilih Gambar:** teal top bar, step indicator "Langkah 1 dari 3", 3-column photo grid, one selected photo with a 3px teal border and check. Sticky yellow button "Lanjutkan". Permission-denied state with "Izinkan Akses" and "Buka Pengaturan".
3. **Pratinjau dan Edit:** step indicator "Langkah 2 dari 3", segmented switch "Asli" | "Hasil Scan", large preview with crop handles, tool buttons "Putar" and "Potong", filter chips "Hitam Putih", "Grayscale", "Warna Tajam", "Asli", sliders "Kecerahan" and "Kontras", sticky yellow button "Buat PDF". The title has no number prefix.
4. **Memproses:** step indicator "Langkah 3 dari 3", document thumbnail with the animated scan line, text "Sedang mengubah gambar menjadi PDF...". Error variant "PDF gagal dibuat" with "Coba Lagi" and "Kembali ke Pratinjau".
5. **Hasil PDF:** step indicator "Langkah 3 dari 3", solid coral check circle with a scan line, "PDF berhasil dibuat", flat A4 paper preview with a 1px outline, editable file name field, buttons "Buka PDF" (yellow), "Bagikan" (teal outline), "Scan Gambar Lain" (text). Small note "Tersimpan di Download/Athenix".
6. **Riwayat:** teal top bar "Riwayat Perubahan" with a search icon, uniform cards (thumbnail, original image file name, "26 Nov 2026, 14:32", PDF label), empty state "Belum ada riwayat" with "Pilih Gambar Pertama", no-results state "Tidak ada hasil".

Navigation: Beranda -> Pilih Gambar -> Pratinjau dan Edit -> Memproses -> Hasil PDF -> Beranda or Riwayat.

## Voice & Copy

- Indonesian, casual but clear. Short sentences. Verbs on buttons: "Pilih", "Buat", "Buka", "Bagikan".
- Button labels say exactly what happens. No "Mulai Sekarang", "Jelajahi", "Wujudkan", "Revolusioner".
- No exclamation marks, **no emoji**, no AI-sounding copy ("powered by AI", "magic", "otomatis cerdas").
- File name examples appear as plain samples: "IMG_2043.jpg", "scan_26112026.pdf".
- Do not use em dashes in any text.

## Accessibility and Android Implementation

- Touch targets are at least 48dp. Functional icons have a `contentDescription`, decorative icons use `null`. A visible focus indicator exists for keyboard navigation.
- No overflow from 320dp to 600dp width. Text stays readable at 130% system font size.
- Respect the system animation setting: with animations off, show animated elements (the scan line) as static.
- Android type scale (TextAppearance styles in XML): headlineLarge 28sp ExtraBold, headlineMedium 22sp Bold, titleMedium 16sp SemiBold, bodyLarge 16sp Regular, bodyMedium 14sp Regular, labelLarge 14sp SemiBold. Font files (Nunito Regular, SemiBold, Bold, ExtraBold, .ttf) go in `res/font`.
- Elevation is 0dp on every component (`app:elevation="0dp"`, `app:cardElevation="0dp"`, `android:stateListAnimator="@null"` on buttons). Illustrations are drawn with a custom View and Canvas, no stock images.
- Every data-driven screen has empty, loading, and error states where relevant.

## Do and Don't

Do:
- Keep every fill solid and every surface flat.
- Keep one focal point and one primary action per screen.
- Keep Ink text on all colored fills.
- Make every control do something real and lead somewhere in the flow.
- Show empty, loading, and error states.

Don't:
- Use gradients, shadows, glow, blur, 3D, or glossy effects.
- Use emoji or emoji-style icons anywhere.
- Add statistics, ratings, testimonials, fake user counts, or fake file sizes.
- Add a profile or settings icon, or any control that has no function.
- Use white text on yellow, teal, or coral.
- Make every element a pill, or repeat the same card layout on every screen.
- Invent a logo or mascot.
