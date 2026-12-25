// Saves each picture in pictures.html to docs/images/. See README.md here.
import { mkdir, writeFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import { chromium } from 'playwright';

const here = (path) => fileURLToPath(new URL(path, import.meta.url));
const out = here('../../docs/images/');
await mkdir(out, { recursive: true });

const browser = await chromium.launch();
const page = await browser.newPage({
  viewport: { width: 1240, height: 1000 },
  deviceScaleFactor: 2,
});
await page.goto(new URL('pictures.html', import.meta.url).href);
await page.evaluate(() => document.fonts.ready);
await page.waitForLoadState('networkidle');

const broken = await page.evaluate(() =>
  [...document.images].filter((i) => !i.naturalWidth).map((i) => i.src));
if (broken.length) throw new Error(`Missing screenshots:\n${broken.join('\n')}`);

for (const picture of await page.locator('.picture').all()) {
  const id = await picture.getAttribute('id');
  const png = (await picture.screenshot({ omitBackground: true })).toString('base64');
  // WebP keeps the round corners see-through at a fraction of the size.
  const webp = await page.evaluate(async (data) => {
    const image = new Image();
    image.src = `data:image/png;base64,${data}`;
    await image.decode();
    const canvas = Object.assign(document.createElement('canvas'), { width: image.width, height: image.height });
    canvas.getContext('2d').drawImage(image, 0, 0);
    return canvas.toDataURL('image/webp', 0.9).split(',')[1];
  }, png);
  await writeFile(`${out}${id}.webp`, Buffer.from(webp, 'base64'));
  console.log(`docs/images/${id}.webp`);
}
await browser.close();
