import test from 'node:test';
import assert from 'node:assert/strict';
import {
  autoCategorizeChannel,
  buildDirectStreamUrl,
  buildXtreamUrls,
  computeBufferConfig,
  detectStreamFormat,
  findDuplicateChannels,
  matchEpgToChannel,
  parseM3U,
  parseXMLTV,
  parseXmltvTimestamp,
} from './parsers';

test('detectStreamFormat identifies HLS, MPEG-TS, DASH, RTSP, MP4 and IP:PORT', () => {
  assert.deepEqual(detectStreamFormat('https://cdn.example.com/live/channel.m3u8?token=abc'), {
    format: 'hls',
    protocol: 'https',
    isDirectIp: false,
  });
  assert.deepEqual(detectStreamFormat('http://192.168.10.50:8080/live/stream.ts'), {
    format: 'mpegts',
    protocol: 'http',
    isDirectIp: true,
  });
  assert.deepEqual(detectStreamFormat('https://example.org/manifest.mpd'), {
    format: 'dash',
    protocol: 'https',
    isDirectIp: false,
  });
  assert.deepEqual(detectStreamFormat('rtsp://200.10.20.30:554/stream1'), {
    format: 'rtsp',
    protocol: 'rtsp',
    isDirectIp: true,
  });
  assert.deepEqual(detectStreamFormat('https://example.org/video.mp4'), {
    format: 'mp4',
    protocol: 'https',
    isDirectIp: false,
  });
});

test('parseM3U parses EXTINF attributes, TXT lines, VLC options and assigns categories', () => {
  const sample = `#EXTM3U
#EXTINF:-1 tvg-id="sports.1" tvg-name="Deportes HD" tvg-logo="https://example.com/logo.png" group-title="Deportes",Deportes HD
#EXTVLCOPT:http-user-agent=PaMpATv/1.0
https://stream.example.com/sports/index.m3u8
#EXTINF:-1,Noticias 24H
http://198.51.100.10:8000/news.ts
Cine Clásico | https://vod.example.com/movie/classic.mp4
`;
  const channels = parseM3U(sample, 'pl-test');
  assert.equal(channels.length, 3);
  assert.equal(channels[0].name, 'Deportes HD');
  assert.equal(channels[0].tvgId, 'sports.1');
  assert.equal(channels[0].group, 'Deportes');
  assert.equal(channels[0].userAgent, 'PaMpATv/1.0');
  assert.equal(channels[0].format, 'hls');

  assert.equal(channels[1].name, 'Noticias 24H');
  assert.equal(channels[1].group, 'Noticias');
  assert.equal(channels[1].isDirectIp, true);
  assert.equal(channels[1].format, 'mpegts');

  assert.equal(channels[2].name, 'Cine Clásico');
  assert.equal(channels[2].kind, 'movie');
  assert.equal(channels[2].format, 'mp4');
});

test('parseXMLTV parses timestamps with timezone and matches current & upcoming EPG', () => {
  const t1 = parseXmltvTimestamp('20261222180000 +0000');
  const t2 = parseXmltvTimestamp('20261222190000 +0000');
  assert.equal(t2 - t1, 3_600_000);

  const xml = `<?xml version="1.0" encoding="UTF-8"?>
<tv>
  <programme start="20261222180000 +0000" stop="20261222190000 +0000" channel="sports.1">
    <title>Final de Copa</title>
    <desc>Transmisión en directo</desc>
    <category>Deportes</category>
  </programme>
  <programme start="20261222190000 +0000" stop="20261222200000 +0000" channel="sports.1">
    <title>Resumen Nocturno</title>
    <desc>Análisis y goles</desc>
    <category>Deportes</category>
  </programme>
</tv>`;

  const programs = parseXMLTV(xml);
  assert.equal(programs.length, 2);
  assert.equal(programs[0].title, 'Final de Copa');

  const ch = parseM3U(
    '#EXTINF:-1 tvg-id="sports.1" group-title="Deportes",Sports 1\nhttps://example.com/s.m3u8',
    'pl-1'
  )[0];
  const matched = matchEpgToChannel(ch, programs, t1 + 60_000);
  assert.equal(matched.current?.title, 'Final de Copa');
  assert.equal(matched.upcoming.length, 1);
  assert.equal(matched.upcoming[0].title, 'Resumen Nocturno');
});

test('findDuplicateChannels flags identical URLs and identical name+group pairs', () => {
  const list = parseM3U(
    `#EXTM3U
#EXTINF:-1 group-title="Deportes",Canal Uno
https://example.com/live/1.m3u8
#EXTINF:-1 group-title="Deportes",Canal Uno Mirror
https://example.com/live/1.m3u8
#EXTINF:-1 group-title="Noticias",Canal Dos
https://example.com/live/2.m3u8`,
    'pl-dup'
  );
  const { duplicateIds, duplicateGroups } = findDuplicateChannels(list);
  assert.equal(duplicateIds.size, 1);
  assert.equal(duplicateGroups.length, 1);
  assert.equal(duplicateGroups[0].count, 2);
});

test('buildXtreamUrls and buildDirectStreamUrl generate valid URLs and validate port', () => {
  const x = buildXtreamUrls({
    serverUrl: 'https://panel.example.com/',
    port: 8443,
    username: 'demo user',
    password: 'pw&1',
  });
  assert.equal(x.baseUrl, 'https://panel.example.com:8443');
  assert.match(x.m3uUrl, /username=demo%20user/);
  assert.match(x.epgUrl, /xmltv\.php/);

  assert.equal(
    buildDirectStreamUrl({
      name: 'Directo',
      host: '203.0.113.10',
      port: 8080,
      protocol: 'http',
      path: '',
      format: 'mpegts',
      group: 'Países',
      kind: 'live',
    }),
    'http://203.0.113.10:8080/live/stream.ts'
  );

  assert.throws(() =>
    buildDirectStreamUrl({
      name: 'Bad',
      host: '203.0.113.10',
      port: 99999,
      protocol: 'http',
      path: '',
      format: 'hls',
      group: 'Países',
      kind: 'live',
    })
  );
});

test('computeBufferConfig enforces fast, balanced, stable, and custom thresholds', () => {
  const fast = computeBufferConfig({
    profile: 'fast',
    customMinBufferSec: 10,
    customMaxBufferSec: 20,
    customTimeoutSec: 10,
    customRetries: 3,
  });
  const stable = computeBufferConfig({
    profile: 'stable',
    customMinBufferSec: 10,
    customMaxBufferSec: 20,
    customTimeoutSec: 10,
    customRetries: 3,
  });
  const custom = computeBufferConfig({
    profile: 'custom',
    customMinBufferSec: 18,
    customMaxBufferSec: 45,
    customTimeoutSec: 22,
    customRetries: 6,
  });

  assert.ok(fast.maxBufferSec < stable.maxBufferSec);
  assert.equal(fast.hlsConfig.lowLatencyMode, true);
  assert.equal(custom.minBufferSec, 18);
  assert.equal(custom.maxBufferSec, 45);
  assert.equal(custom.maxRetries, 6);
});

test('autoCategorizeChannel classifies ungrouped IPTV items accurately', () => {
  assert.deepEqual(autoCategorizeChannel('ESPN Sur HD', '', 'http://x/1.m3u8'), {
    group: 'Deportes',
    kind: 'live',
  });
  assert.deepEqual(autoCategorizeChannel('Serie Orbital S01E02', '', 'http://x/series/2.mp4'), {
    group: 'Series',
    kind: 'series',
  });
});
