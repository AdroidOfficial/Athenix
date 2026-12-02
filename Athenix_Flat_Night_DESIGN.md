---
name: Athenix Flat Night
colors:
  surface: '#1b1718'
  surface-dim: '#1b1718'
  surface-bright: '#3a3435'
  surface-container-lowest: '#151213'
  surface-container-low: '#231f20'
  surface-container: '#2a2526'
  surface-container-high: '#343031'
  surface-container-highest: '#3f3a3b'
  on-surface: '#fff8e7'
  on-surface-variant: '#d9cfc0'
  inverse-surface: '#fff8e7'
  inverse-on-surface: '#231f20'
  outline: '#8c817a'
  outline-variant: '#4a4340'
  surface-tint: '#ffc93c'
  primary: '#ffc93c'
  on-primary: '#231f20'
  primary-container: '#4a3a00'
  on-primary-container: '#ffe9a8'
  inverse-primary: '#8a6a00'
  secondary: '#19b5a5'
  on-secondary: '#231f20'
  secondary-container: '#0d4a44'
  on-secondary-container: '#bdf0ea'
  tertiary: '#ff6b57'
  on-tertiary: '#231f20'
  tertiary-container: '#5a1f17'
  on-tertiary-container: '#ffd8d1'
  error: '#ff6b57'
  on-error: '#231f20'
  error-container: '#5a1f17'
  on-error-container: '#ffd8d1'
  primary-fixed: '#ffe9a8'
  primary-fixed-dim: '#ffc93c'
  on-primary-fixed: '#231f20'
  on-primary-fixed-variant: '#4a3a00'
  secondary-fixed: '#bdf0ea'
  secondary-fixed-dim: '#19b5a5'
  on-secondary-fixed: '#231f20'
  on-secondary-fixed-variant: '#0d4a44'
  tertiary-fixed: '#ffd8d1'
  tertiary-fixed-dim: '#ff6b57'
  on-tertiary-fixed: '#231f20'
  on-tertiary-fixed-variant: '#5a1f17'
  background: '#1b1718'
  on-background: '#fff8e7'
  surface-variant: '#3f3a3b'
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

# Athenix Flat Night: Design System Document

> Dark companion to Athenix Flat Sunny. It exists only so Stitch can produce dark-variant screens. The Android app ships **light mode only**, so do not use this theme in the app build. Replaces the former "Carbon Dark Enterprise".

## Brand & Style

Athenix is a document scanner for students. The dark variant keeps the same personality as the light theme: **flat, clean, modern, and friendly**. It is a warm near-black canvas with the same three bright colors, not a cold industrial dashboard.

Design Read: student utility app at night, solid color blocks, calm structure. ENERGY 3 of 5, RHYTHM 2 of 5, MOTION 1 of 5.

Absolute bans, identical to the light theme:
- **No gradients.** Every fill is one solid color.
- **No emoji**, and no emoji-style icons, anywhere in UI, labels, states, or illustrations.
- **No shadows.** The original dark system used a modal drop shadow. Here there is none.
- **No glow, no blur, no glassmorphism, no 3D, no gloss, no textures.**

The app name "Athenix" is plain text only. No logo is designed here. Use a labeled placeholder `[LOGO]` if a logo spot is needed.

## Colors

Warm dark neutrals, three bright hues. Every fill is solid.

| Role | Name | Hex | Use |
| --- | --- | --- | --- |
| Background | Night | `#1B1718` | Every screen background |
| Surface | Ink Surface | `#231F20` | Cards and bars |
| Surface high | Raised Ink | `#2A2526` to `#3F3A3B` | Nested containers, selected rows |
| Text | Cream | `#FFF8E7` | Primary text and icons |
| Text secondary | Warm Gray | `#D9CFC0` | Secondary labels and metadata |
| Primary | Sunny Yellow | `#FFC93C` | Main buttons, hero card |
| Secondary | Fresh Teal | `#19B5A5` | Selected states, step indicator, PDF label |
| Accent | Coral | `#FF6B57` | Scan line, success marker, error marker |
| Outline | Warm Outline | `#4A4340` | 1px borders and dividers |

Rules:
- On a yellow, teal, or coral **fill**, text and icons are always Ink `#231F20`, never white and never cream.
- On the dark background, yellow, teal, and coral may be used for icons, outlines, and short text. Approximate contrast on `#1B1718`: yellow about 12:1, teal about 6.9:1, coral about 6.3:1, cream above 15:1. Verify in a contrast checker.
- No blue, no purple, no neon. Remove the IBM blue and purple tokens entirely.
- Selected states never rely on color alone: add a check icon or a thicker border.

## Typography

- **Font family:** Nunito for headings and body. No monospace font is needed. Fallback: sans-serif.
- Big bold headlines, small calm body text. Sentence case everywhere, no ALL CAPS, no letter-spacing tricks.
- On the dark canvas, keep body weight at 400 or 600. Avoid weight 300.

## Layout & Spacing

- 8px rhythm. Screen margin 20px, gutter 16px. This is a mobile portrait app, so use a single column layout and do not use the 16-column desktop grid.
- One focal point per screen. Whitespace is the main design tool.
- Primary actions sit at the bottom in thumb reach. Minimum touch target 48px. No overflow from 320px to 600px width.

## Elevation & Depth (flat)

Depth comes only from tonal layers and thin outlines. No shadows at all.

1. **Layer 0, canvas:** `#1B1718`.
2. **Layer 1, cards and bars:** `#231F20` with a 1px `#4A4340` border.
3. **Layer 2, raised or selected:** `#2A2526` to `#3F3A3B`, still with a 1px border.
4. **Selected or focused item:** 2px teal outline (3px for selected photos).

Bars are separated from content by a 1px outline line, not a shadow.

## Shapes

Mixed radii by role: 20px main cards, 12px buttons and inputs, 8px chips, 6px thumbnails and small labels. Fully round only for circular markers (selection check, success circle, slider thumb, crop handles). Replace the original 4px industrial corners everywhere. Do not make every element a pill.

## Iconography

Filled, chunky, rounded-end icons in Cream (or Ink on colored fills), one consistent set (Material Symbols Rounded, Filled). Meaning must match the action: Image, Crop, RotateRight, Share, History, PictureAsPdf, ArrowBack, Search, Delete, Home. Banned: emoji, sparkle, magic wand, star, robot, rocket, multicolor icons, icons with gradients or shadows.

## Signature Motif: The Scan Line

A flat 3px coral bar with rounded ends, sweeping across a document drawing or thumbnail. Solid color, no glow. Appears only on the home hero card (static), the processing screen (animated, about 1.8 seconds per sweep), the PDF success marker (static), and empty-state drawings (static). Nowhere else.

## Components

### Buttons
- **Primary:** solid yellow fill, Ink text, 52px high, 12px radius, full width, no outline, no shadow.
- **Secondary:** transparent fill, 2px teal outline, Cream text, same size.
- **Text button:** Cream text, 48px touch area.

### Top bar
- Screen headers use a solid teal bar with Ink title and icons, same as the light theme. The home screen is the exception: Night background, the text "Athenix" at the left, and a history icon at the right.
- No profile avatar and no settings icon.

### Bottom navigation
- Two items: Beranda and Riwayat. `#231F20` background, 1px top outline. Active item has a solid teal indicator behind the icon with an Ink icon, and a Cream label.

### Cards
- `#231F20` fill, 20px radius, 1px `#4A4340` border, no shadow. History card: thumbnail (6px radius), original image file name, date and time accessed, a small solid teal "PDF" label with Ink text.

### Chips and segmented switch
- Idle chip: `#231F20` fill, 1px outline, Cream text. Selected chip: solid teal fill, Ink text, check icon. Segmented switch: active segment solid teal with Ink text, inactive `#231F20`.

### Sliders
- Solid teal active track, `#4A4340` inactive track, Cream thumb.

### Status components
- **Loading:** document thumbnail with the animated scan line and one line of text.
- **Empty:** flat document drawing with a static scan line, short title, one line of help text, one action.
- **Error:** solid coral circle with an Ink exclamation mark, plain message, one primary and optionally one secondary action.

## UX Flow

Same flow and rules as Athenix Flat Sunny. In short: four-tap fast path (Pilih Gambar dari Galeri, pick photo and Lanjutkan, Buat PDF, Buka PDF), one yellow primary action per screen at the bottom, three-segment step indicator on Pilih Gambar, Pratinjau dan Edit, Memproses, and Hasil PDF, no dead ends, no modal dialogs except system permission prompts, history saved automatically.

## Voice & Copy

Indonesian, casual but clear, short sentences, verbs on buttons ("Pilih", "Buat", "Buka", "Bagikan"). No exclamation marks, no emoji, no AI-sounding copy, no em dashes. Sample file names appear as plain samples: "IMG_2043.jpg", "scan_26112026.pdf".

## Do and Don't

Do:
- Keep every fill solid and every surface flat.
- Keep one focal point and one primary action per screen.
- Put Ink text on every yellow, teal, or coral fill.
- Make every control do something real.
- Show empty, loading, and error states.

Don't:
- Use gradients, shadows, glow, blur, 3D, or emoji.
- Use IBM blue, purple, 4px industrial corners, or monospace type.
- Use white or cream text on yellow, teal, or coral fills.
- Add statistics, ratings, fake counts, a profile icon, or a settings icon.
- Invent a logo or mascot.

## Vibe Prompts

- "Use the attached DESIGN.md as the design system. Create the dark variant of the Memproses and Hasil PDF screens of Athenix. Flat solid fills only, no gradients, no shadows, no emoji."
- "Replace every blue or purple element with the yellow, teal, or coral from the palette, and put Ink text on colored fills."
- "Remove every shadow and use a 1px warm outline instead."
