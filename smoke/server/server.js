// Tiny local fixture server for the Vela TV smoke test.
// Serves an M3U playlist, an XMLTV guide whose programmes cover the current time,
// a valid PNG logo, and a 404 logo (to exercise the monogram fallback).
const http = require('http');
const PORT = 8765;

const HOST_IN_URL = '10.0.2.2'; // emulator alias for the host loopback

function pad(n, w = 2) { return String(n).padStart(w, '0'); }
function xmltvTime(ms) {
  const d = new Date(ms);
  return `${d.getUTCFullYear()}${pad(d.getUTCMonth() + 1)}${pad(d.getUTCDate())}${pad(d.getUTCHours())}${pad(d.getUTCMinutes())}${pad(d.getUTCSeconds())} +0000`;
}
function esc(s) { return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;'); }

const SHOWS = [
  ['Morning News', 'The latest headlines and analysis from around the world.'],
  ['Breakfast Live', 'Live interviews, weather and traffic to start the day.'],
  ['Midday Report', 'In-depth reports and the stories making news at noon.'],
  ['Afternoon Live', 'Talk show with guests, cooking and culture.'],
  ['Evening News', 'Your nightly round-up of the biggest stories of the day.'],
  ['Prime Time Quiz', 'Contestants compete for the jackpot in the big quiz.'],
  ['Late Show', 'Late-night chat, comedy and music.'],
  ['Night Movie', 'Classic cinema through the night.'],
  ['Overnight Replay', 'Highlights from the day of programming.'],
];
const CHANNELS = [
  { id: 'ch1', name: 'News One', offset: 0 },
  { id: 'ch2', name: 'News Two', offset: 2 },
  { id: 'ch3', name: 'Sports One', offset: 4 },
];

function playlist() {
  return [
    '#EXTM3U',
    `#EXTINF:-1 tvg-id="ch1" tvg-logo="http://${HOST_IN_URL}:${PORT}/logo1.png" group-title="News",News One`,
    `http://${HOST_IN_URL}:${PORT}/stream1.m3u8`,
    `#EXTINF:-1 tvg-id="ch2" tvg-logo="http://${HOST_IN_URL}:${PORT}/missing.png" group-title="News",News Two`,
    `http://${HOST_IN_URL}:${PORT}/stream2.m3u8`,
    `#EXTINF:-1 tvg-id="ch3" group-title="Sports",Sports One`,
    `http://${HOST_IN_URL}:${PORT}/stream3.m3u8`,
    `#EXTINF:-1 tvg-id="ch4" group-title="Sports",Sports Two`,
    `http://${HOST_IN_URL}:${PORT}/stream4.m3u8`,
    '',
  ].join('\n');
}

function epg() {
  const hour = 3600 * 1000;
  const base = Math.floor(Date.now() / hour) * hour;
  const lines = ['<?xml version="1.0" encoding="UTF-8"?>', '<tv>'];
  for (const ch of CHANNELS) lines.push(`  <channel id="${ch.id}"><display-name>${esc(ch.name)}</display-name></channel>`);
  for (const ch of CHANNELS) {
    for (let i = -1; i < 8; i++) {
      const start = base + i * hour;
      const [title, desc] = SHOWS[(i + ch.offset + SHOWS.length) % SHOWS.length];
      lines.push(
        `  <programme start="${xmltvTime(start)}" stop="${xmltvTime(start + hour)}" channel="${ch.id}">` +
        `<title lang="en">${esc(title)}</title><desc lang="en">${esc(desc)}</desc></programme>`
      );
    }
  }
  lines.push('</tv>', '');
  return lines.join('\n');
}

const PNG_1X1_RED = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==',
  'base64'
);

const server = http.createServer((req, res) => {
  const url = new URL(req.url, `http://${req.headers.host}`);
  console.log(`${new Date().toISOString()} ${req.method} ${url.pathname}`);
  if (url.pathname === '/playlist.m3u') {
    res.writeHead(200, { 'Content-Type': 'audio/x-mpegurl; charset=utf-8' });
    res.end(playlist());
  } else if (url.pathname === '/epg.xml') {
    res.writeHead(200, { 'Content-Type': 'application/xml; charset=utf-8' });
    res.end(epg());
  } else if (url.pathname === '/logo1.png') {
    res.writeHead(200, { 'Content-Type': 'image/png' });
    res.end(PNG_1X1_RED);
  } else {
    res.writeHead(404, { 'Content-Type': 'text/plain' });
    res.end('not found');
  }
});

server.listen(PORT, '0.0.0.0', () => console.log(`fixture server listening on ${PORT}`));
