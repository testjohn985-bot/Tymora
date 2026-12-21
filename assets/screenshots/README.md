# Tymora App Screenshots

Place real Android screenshots of Tymora inside this folder (`assets/screenshots/`) so both the repository `README.md` and the GitHub Pages website (`index.html`) can display them using relative paths.

No fabricated or stock images are included in this directory.

## Required Screenshot Files

Capture portrait screenshots directly from Tymora on an Android phone or emulator (recommended format: `.png` or `.webp`, ~1080×2400 or similar, optimized under 500 KB each):

| Screen | Light Mode Filename | Dark Mode Filename |
| :--- | :--- | :--- |
| **My Day / Dashboard** | `my-day-light.png` | `my-day-dark.png` |
| **Tasks & Checklists** | `tasks-light.png` | `tasks-dark.png` |
| **Reminders** | `reminders-light.png` | `reminders-dark.png` |
| **Ideas & Memory** | `ideas-memory-light.png` | `ideas-memory-dark.png` |
| **People & Birthdays** | `people-birthdays-light.png` | `people-birthdays-dark.png` |
| **Events** | `events-light.png` | `events-dark.png` |
| **Smart Import** | `smart-import-light.png` | `smart-import-dark.png` |
| **Save Anything** | `save-anything-light.png` | `save-anything-dark.png` |
| **Settings** | `settings-light.png` | `settings-dark.png` |
| **Colour Theme Selection** | `colour-theme-light.png` | `colour-theme-dark.png` |

## Activating the Galleries

1. Upload your captured screenshots into `assets/screenshots/` using the exact filenames above.
2. In `README.md`, uncomment the `<img>` tags inside the **Screenshots** section table.
3. In `index.html`, uncomment the `<img>` tags inside each card in the `#screenshots` gallery section (and remove the placeholder slot note div).
4. Commit and push to GitHub — relative paths (`assets/screenshots/<filename>.png`) work automatically on both GitHub README and GitHub Pages (`https://testjohn985-bot.github.io/Tymora/`).
