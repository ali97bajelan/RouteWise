---
name: "RouteWise — Tehran Transit System"
description: "Modern mobile transit design system for Tehran walking and metro journey planning."
---

## Overview

RouteWise is a mobile-first transit planning system built for navigating Tehran on foot and by metro. It prioritizes scannable legibility, confident decision points (station entrances, line directions, transfers, exits), and transparent handling of incomplete or unknown timing data.

The visual language follows a **Night Commuter HUD** direction: low-glare obsidian surfaces (`#0C0F14`), elevated slate cards (`#151A22`), high-contrast amber-gold primary actions (`#F59E0B`), cyan secondary accents (`#06B6D4`), crisp `1px` slate borders (`#2A3342`), and `Space Grotesk` + `Inter` + `IBM Plex Mono` typography. Every metro line and route segment pairs color with an explicit line number, badge shape, and directional icon so meaning never relies on color alone.

## Colors

The system supports **both Dark Mode (Night Commuter HUD, default) and Light Mode** via `dark-*` and `light-*` token pairs controlled by `class="dark"` on `<html>`. Dark Mode pairs high-contrast amber-gold (`#F59E0B`) for primary navigation actions with electric cyan (`#06B6D4`) on deep obsidian surfaces (`#0C0F14`); Light Mode pairs warm amber (`#B45309`) and deep cyan (`#0E7490`) on crisp slate surfaces (`#F8FAFC`). Semantic warning and metro-line tokens remain mode-agnostic at the top level.

- **Primary:** Amber-Gold — reserved for primary CTAs, active route selection, and key decision points.
- **Secondary:** Cyan — used for map controls, filter chips, and secondary actions.
- **Warning / Unknown:** Amber Container (`#451A03` / `#FDE68A`) — strictly for unknown timing/waiting notices, incomplete results, and illustrative-data disclaimers.
- **Metro Lines:** High-contrast line identifiers always paired with line numbers (`L1`, `L2`, `L3`, `L4`).

```yaml
colors:
  warning: "#F59E0B"
  on-warning: "#111827"
  warning-container: "#451A03"
  on-warning-container: "#FDE68A"
  success: "#22C55E"
  on-success: "#052E16"
  line-1: "#EF4444"
  line-2: "#3B82F6"
  line-3: "#06B6D4"
  line-4: "#F59E0B"
  light:
    primary: "#B45309"
    on-primary: "#FFFFFF"
    primary-container: "#FEF3C7"
    on-primary-container: "#78350F"
    secondary: "#0E7490"
    on-secondary: "#FFFFFF"
    secondary-container: "#CFFAFE"
    on-secondary-container: "#164E63"
    tertiary: "#7F4025"
    on-tertiary: "#FFFFFF"
    tertiary-container: "#FFDBCE"
    on-tertiary-container: "#552007"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
    error-container: "#FFDAD6"
    on-error-container: "#93000A"
    background: "#F8FAFC"
    on-background: "#0C0F14"
    surface: "#F8FAFC"
    surface-dim: "#E2E8F0"
    surface-bright: "#FFFFFF"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#F1F5F9"
    surface-container: "#E2E8F0"
    surface-container-high: "#CBD5E1"
    surface-container-highest: "#94A3B8"
    on-surface: "#0C0F14"
    surface-variant: "#E2E8F0"
    on-surface-variant: "#475569"
    outline: "#64748B"
    outline-variant: "#CBD5E1"
    inverse-surface: "#151A22"
    inverse-on-surface: "#F8FAFC"
    inverse-primary: "#F59E0B"
  dark:
    primary: "#F59E0B"
    on-primary: "#111827"
    primary-container: "#D97706"
    on-primary-container: "#2C2A23"
    secondary: "#06B6D4"
    on-secondary: "#083344"
    secondary-container: "#164E63"
    on-secondary-container: "#CFFAFE"
    tertiary: "#FDBA74"
    on-tertiary: "#431407"
    tertiary-container: "#7C2D12"
    on-tertiary-container: "#FFEDD5"
    error: "#FCA5A5"
    on-error: "#450A0A"
    error-container: "#7F1D1D"
    on-error-container: "#FEE2E2"
    background: "#0C0F14"
    on-background: "#F8FAFC"
    surface: "#0C0F14"
    surface-dim: "#090B0F"
    surface-bright: "#1D2430"
    surface-container-lowest: "#090B0F"
    surface-container-low: "#151A22"
    surface-container: "#1D2430"
    surface-container-high: "#232B39"
    surface-container-highest: "#2A3342"
    on-surface: "#F8FAFC"
    surface-variant: "#1D2430"
    on-surface-variant: "#94A3B8"
    outline: "#64748B"
    outline-variant: "#2A3342"
    inverse-surface: "#F8FAFC"
    inverse-on-surface: "#0C0F14"
    inverse-primary: "#B45309"
```

## Typography

**Space Grotesk** anchors display and screen headlines with crisp HUD precision. **Inter** handles all body copy, station names, and UI labels for high-legibility dark-mode mobile scanning. **IBM Plex Mono** formats line codes (`L1`, `L4`), stop counts, and distances with strict `tabular-nums` alignment.

```yaml
typography:
  headline-lg:
    fontFamily: "Space Grotesk"
    fontSize: 32px
    fontWeight: 700
    lineHeight: 38px
    letterSpacing: -0.5px
  headline-lg-mobile:
    fontFamily: "Space Grotesk"
    fontSize: 24px
    fontWeight: 700
    lineHeight: 30px
    letterSpacing: -0.3px
  headline-md:
    fontFamily: "Space Grotesk"
    fontSize: 20px
    fontWeight: 700
    lineHeight: 26px
    letterSpacing: -0.2px
  title-lg:
    fontFamily: "Space Grotesk"
    fontSize: 18px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: -0.1px
  title-md:
    fontFamily: "Inter"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 22px
    letterSpacing: 0px
  body-lg:
    fontFamily: "Inter"
    fontSize: 15px
    fontWeight: 400
    lineHeight: 22px
    letterSpacing: 0px
  body-md:
    fontFamily: "Inter"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0px
  label-lg:
    fontFamily: "Inter"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0px
  label-sm:
    fontFamily: "Inter"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 16px
    letterSpacing: 0.1px
  mono-sm:
    fontFamily: "IBM Plex Mono"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 16px
    letterSpacing: 0.1px
```

## Layout & Spacing

Mobile screens use a fluid single-column grid (`390px` base) with `16px` page margins and a `4px` base spacing scale. Interactive targets maintain a minimum `48px` height for reliable one-handed use while walking or transferring.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 24px
  section: 32px
  page-margin: 16px
```

## Elevation & Depth

RouteWise uses **crisp tonal surface layering** without heavy drop shadows in both themes. In Dark Mode, elevated slate cards (`dark-surface-container-low`: `#151A22`, `dark-surface-container`: `#1D2430`) lift off the obsidian canvas (`dark-surface`: `#0C0F14`) via `1px` slate borders (`dark-outline-variant`: `#2A3342`). In Light Mode, soft slate cards (`light-surface-container-low`: `#F1F5F9`, `light-surface-container`: `#E2E8F0`) separate from the crisp canvas (`light-surface`: `#F8FAFC`) via `1px` borders (`light-outline-variant`: `#CBD5E1`).

## Shapes

Geometry is crisp, instrument-grade, and tactile. Cards use `16px` (`md`) or `20px` (`lg`) corners, primary action buttons and inputs use `14px` (`DEFAULT`) corners, and transit line badges and filter chips use `9999px` (`full`) pills.

```yaml
rounded:
  sm: 8px
  DEFAULT: 14px
  md: 16px
  lg: 20px
  full: 9999px
```

## Motion & Micro-interaction

Motion is crisp, mechanical, and restrained. Interactive state changes land in `100ms`, while sheet or panel transitions settle in `200ms` with standard deceleration. Nothing loops decoratively, and all transitions respect `prefers-reduced-motion`.

```yaml
motion:
  state-change:
    duration: 100ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 200ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 150ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

- **Tone:** Calm, factual, and transparent. Never guess or fabricate wait times or arrival schedules; state `"Wait time unknown"` or `"Illustrative fixture"` plainly.
- **Capitalisation:** Sentence case for headings, labels, and alerts; Title Case only for proper station names (e.g., `Tajrish Square`, `Enghelab Sq`).
- **Action Labels:** Verb-first phrases (`Compare Routes`, `View Steps`, `Swap Stations`, `Retry Search`).
- **Numbers & Units:** Use `tabular-nums` for all stop counts, distances (`m`, `km`), and leg counts (`1 transfer`, `6 stops`).

## Components

The original specification references individual HTML sticker sheet files in
`components/`, but those files were not included with the supplied document.
Use the tokens and guidance above until those component references are available.

- **Alert** → `@components/alert.html` — `alert-info`
- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Input Field** → `@components/input-field.html` — `input-field-text`, `input-field-icon`


## Android Compose implementation

`app/src/main/java/com/example/routewise/ui/RouteWiseTheme.kt` defines the
light and dark color schemes, typography, shapes, warning colors, spacing, and
minimum touch target. Apply `RouteWiseTheme` at the app root and use its Material theme
roles instead of introducing screen-specific copies of these tokens.

`RouteWiseComponents.kt` provides shared cards, primary and secondary buttons,
filter chips, search fields, map overlays, list screens, and picker dialog surfaces
and headers. `RouteWiseFeedback.kt` provides warning and error feedback and
status and progress messages.
Use these components when their behavior fits; keep genuinely different
interaction states and content explicit. Primary buttons use the primary color;
secondary text actions use the secondary color. Status and error messages use
polite live-region semantics, while selectable controls expose their state.

Maintain the 48 dp minimum touch target, support both layout directions, and
retain accessible labels and selection states when adding or changing controls.
For line-colored badges, use `routeWiseOnAccent` with opaque colors to select
a contrasting foreground and always include the line identifier.

`RouteWiseRouteComponents.kt` contains shared route chips, line-color and distance
formatting, and timetable summaries used by route cards. Use `RouteWiseSpacing`
for the documented spacing scale when composing layouts.

`RouteWiseMapView.kt` provides the shared MapLibre view setup and lifecycle
binding for map screens and pickers.
