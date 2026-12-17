# Muse Android Suite Design System

Derived Dec 14, 2026 from `local-muse-spaces-apps` (Muse Dash New
language, visual-language + small-breakpoint references) at Jonathan's
order to redesign the Android app suite using the spaces apps skill.
This file is the shared spec every suite app consumes. Copy the tokens
into each repo (framework-only Java apps have no shared module); keep
values identical across apps.

## Tokens (light / dark, both schemes always, follow system)

- Canvas: `#F3F3F1` / `#000000`
- Card surface: `#FFFFFF` / `#1C1C1E`
- Selected fill: `#E7E7EA` / `#3A3A3C`
- Primary text: `#1B1B1B` / `#F2F2F7`
- Muted text: `#6E6E73` / `#98989F` (60% class)
- Hairline divider: `#E3E3E0` / `#2C2C2E`
- Urgent/destructive: `#D93025` / `#FF453A`
- Accent (FAB, primary action): `#1B1B1B` bg + white text light;
  `#F2F2F7` bg + black text dark
- No gradients. Shadows only extremely soft, floating elements only.

## Geometry (dp = px values from the spaces skill)

- Cards: 20dp radius (tiles), 28dp for the one large detail card/sheet
- Sheets: 28dp radius, 40x5 handle
- Chips, secondary/ghost buttons: 40dp tall, full pill radius
- Icon buttons: 44x44dp
- Pill badges: 24dp tall, 4/10 padding, full pill radius
- Count badges: 22dp tall
- Search rows: 52dp, full pill
- Floating pill nav: full radius, 5dp padding, 4dp gap, bottom 14dp,
  buttons icon 21dp over label 12sp, min-width 86dp, height 52dp,
  padding 7/16, active = selected fill + weight 600, inactive =
  transparent + 60% text + weight 500, press scale 0.96.
  **The icon is mandatory on every button, active and inactive
  (Jonathan's correction, 2026-12-16):** a plain Android `Button`
  is text-only by default and shipping it label-only is a defect,
  as Device Assistance and Timeline both did. Use a top compound
  drawable (own vector drawable, tinted to the state text color,
  21dp bounds) or a custom ImageView-over-TextView column;
  framework-only apps ship their own glyphs. Crowding is solved
  by shorter labels or sideways scroll, never by dropping icons.
  Verify on the rendered screen: visible icon count equals
  button count, none clipped by the 52dp height.
- Create FAB: 56dp circle, right 18dp, above pill nav, only where the
  view has a primary create action
- Bottom content clearance under floating controls: 132dp
- Screen padding: 16dp; card inset margin 12-16dp; section gap 24dp

## Components

- Rows flat: hairline dividers only, no row cards, no row shadows.
  Name near-black medium left, time/status muted right, small
  status glyph before the row. Urgent rows in urgent red.
- Grouping: small muted section headers above row groups; count
  badges are small pills, same position on every card.
- Top controls: floating card pill grouping filter/search/overflow;
  full-width search pill where search exists. Refresh icon only when
  it triggers a real fetch/sync, inside the top-right pill group,
  right of search. Create is the round FAB only, never a plus dup.
- Actions are light pills (selected-fill bg, primary text).
- Filters live in exactly one place: bottom floating pill nav on
  phone; All view first, default, never duplicated as a pill row.
- Empty states: centered short line in the detail card, nothing else.
- Typography: Roboto-class sans (system), large titles, sentence
  case, no display fonts. Title 22sp medium, row name 16sp medium,
  body 14sp, muted/status 13sp, section header 13sp medium muted,
  badge 12sp medium.
- Same line, same height for controls sharing a row. Text fits its
  element: wrap/ellipsize at word boundaries, never clip or split
  mid-word, verified at phone width.
- Header row, Samsung form (Jonathan's correction 2026-12-16,
  Phone app screenshot as the example): every app renders its own
  header, title at the left (22sp medium, sentence case, app or
  destination name), real action icons at the right on the same
  line (filter, search, refresh, overflow, only ones that do
  something, 44dp icon buttons), scrolling away with content.
  The spaces no-title rule does not carry here: it exists because
  the Muse app bar shows the name, and a native app has no such
  bar, so headerless is a defect. At wide/foldable width: icon
  rail left (hamburger top, selected destination in a light
  rounded pill, dotted separator before secondary destinations),
  list pane with the header row, detail as a rounded card.
  No decision-narrating, explanatory, backend, or "Powered by"
  notes anywhere: every visible string is a label, data value,
  status, action, stamp, or source link.
- One control per function. Headers scroll away, nothing pinned
  except the floating bottom controls.
- Accessibility: 4.5:1 small text, 3:1 large, color never the only
  state signal, 48dp touch targets where layout allows, content
  descriptions on icon controls.

## Suite inventory (Dec 14, 2026)

- Muse Device Assistance (host) com.jonathancruzate.metamusedeviceassistance, ~/workspace/muse-device-assistance
- Muse Galaxy Buds (plugin) com.jonathancruzate.metamusebuds, ~/workspace/muse-galaxy-buds/plugin
- Muse Duo Companion (plugin) com.jonathancruzate.metamuseduo, ~/workspace/muse-duo-companion
- Muse Timeline (plugin, merged Places replacement, parallel run) com.jonathancruzate.metamusetimeline, ~/workspace/muse-timeline-plugin + ~/workspace/timeline-android
- Muse for Android Auto com.jonathancruzate.metamuseandroidauto, ~/workspace/muse-android-auto/auto-app
- Muse Voice Mode Shortcut com.jonathancruzate.metamusevoicemodeshortcut, ~/workspace/muse-voice-mode-shortcut
- Muse Widget com.jonathancruzate.metamusewidget, ~/workspace/muse-widget
- Muse Panel com.jonathancruzate.musepanel, ~/workspace/muse-panel
- Muse for Wear OS is DEPRECATED and deleted (retired 2026-11-09, replaced by Meta's official Wear OS app; Worker, KV, and hook deleted; source archived at ~/workspace/archive/retired-apps/muse-wear-os-retired-2026-11-09). Out of scope for suite redesigns, builds, and installs; never recreate it as part of this suite (Jonathan's correction, 2026-12-17, after it was wrongly listed here as live).
- Muse GitHub Updater com.jonathancruzate.metamusegithubupdater, ~/workspace/github-updater
- Essentials is a control script (~/workspace/essentials-control), not an Android app; out of scope.
