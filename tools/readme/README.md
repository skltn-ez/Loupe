# README pictures

The pictures in the main README are the real app with sample photos. To make them again after a
design change:

1. Run Loupe on an emulator with sample photos (never your own, this repository is public). Save the
   screenshots, 720 x 1560 with a 24dp status bar and nothing in it, to `build/readme/`: `video`,
   `pictures-light`, `pictures`, `frame`, `albums-light`, `pick`, and `theme-` with each name in
   `themes` in `pictures.html`, all `.png`.
2. From the repository's root:

   ```sh
   npm install --no-save playwright && npx playwright install chromium
   node tools/readme/pictures.mjs
   ```

`pictures.html` puts the screens in phone frames with their headings, and adds the clock, signal and
battery. `pictures.mjs` saves the results to `docs/images/`.
