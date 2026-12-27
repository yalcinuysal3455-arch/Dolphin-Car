'use strict';
(function () {
  var MAJOR = ['motorway', 'trunk'], MAIN = ['primary', 'secondary'], MID = ['tertiary', 'minor'];
  var NAME = ['coalesce', ['get', 'name:tr'], ['get', 'name:latin'], ['get', 'name']];
  function cls(list) { return ['match', ['get', 'class'], list, true, false]; }
  function line(c) { return { type: 'Feature', properties: {}, geometry: { type: 'LineString', coordinates: c } }; }
  function width(a, b, c) { return ['interpolate', ['exponential', 1.6], ['zoom'], 8, a, 14, b, 18, c]; }
  function road(id, list, color, w, minzoom, opacity) {
    return { id: id, type: 'line', source: 'omt', 'source-layer': 'transportation', minzoom: minzoom,
      filter: ['all', cls(list), ['match', ['geometry-type'], ['LineString', 'MultiLineString'], true, false]],
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': color, 'line-width': w, 'line-opacity': opacity || 1 } };
  }
  var style = {
    version: 8,
    glyphs: 'https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf',
    sources: { omt: { type: 'vector', url: 'https://tiles.openfreemap.org/planet' }, route: { type: 'geojson', data: line([]) } },
    sky: { 'sky-color': '#0b1730', 'horizon-color': '#14507a', 'fog-color': '#0b1a36',
      'fog-ground-blend': 0.6, 'horizon-fog-blend': 0.7, 'sky-horizon-blend': 0.8 },
    layers: [
      { id: 'bg', type: 'background', paint: { 'background-color': '#0a1530' } },
      { id: 'wood', type: 'fill', source: 'omt', 'source-layer': 'landcover', filter: cls(['wood', 'grass']),
        paint: { 'fill-color': '#0d2a35', 'fill-opacity': 0.6 } },
      { id: 'park', type: 'fill', source: 'omt', 'source-layer': 'park', paint: { 'fill-color': '#0c2d38', 'fill-opacity': 0.5 } },
      { id: 'water', type: 'fill', source: 'omt', 'source-layer': 'water', paint: { 'fill-color': '#0c4a72' } },
      { id: 'river', type: 'line', source: 'omt', 'source-layer': 'waterway', paint: { 'line-color': '#0c4a72', 'line-width': width(0.5, 2, 6) } },
      road('path', ['path', 'track', 'service'], '#1a3154', width(0.2, 1, 6), 14),
      road('mid-c', MID, '#0a1326', width(0.4, 5, 26), 12),
      road('main-c', MAIN, '#0a1326', width(1.2, 8, 34), 8),
      road('major-c', MAJOR, '#062a44', width(2.4, 11, 44), 6),
      road('mid', MID, '#2b4a78', width(0.2, 3, 20), 12),
      road('main', MAIN, '#3b6ba6', width(0.8, 5.5, 27), 8),
      road('major', MAJOR, '#38bdf8', width(1.4, 7.5, 35), 6),
      { id: 'rail', type: 'line', source: 'omt', 'source-layer': 'transportation', minzoom: 13, filter: cls(['rail', 'transit']),
        paint: { 'line-color': '#4a5d80', 'line-width': 1.2, 'line-dasharray': [3, 3] } },
      { id: 'route-glow', type: 'line', source: 'route', layout: { 'line-cap': 'round', 'line-join': 'round' },
        paint: { 'line-color': '#38bdf8', 'line-width': width(9, 20, 62), 'line-opacity': 0.35, 'line-blur': width(4, 8, 22) } },
      { id: 'route-edge', type: 'line', source: 'route', layout: { 'line-cap': 'round', 'line-join': 'round' },
        paint: { 'line-color': '#ffffff', 'line-width': width(5, 11, 34) } },
      { id: 'route', type: 'line', source: 'route', layout: { 'line-cap': 'round', 'line-join': 'round' },
        paint: { 'line-color': '#38bdf8', 'line-width': width(3.4, 8, 27) } },
      { id: 'building', type: 'fill-extrusion', source: 'omt', 'source-layer': 'building', minzoom: 14,
        filter: ['!=', ['get', 'hide_3d'], true],
        paint: {
          'fill-extrusion-color': ['interpolate', ['linear'], ['coalesce', ['get', 'render_height'], 6], 0, '#17305a', 25, '#1f4c80', 90, '#2f86b8'],
          'fill-extrusion-height': ['interpolate', ['linear'], ['zoom'], 14, 0, 15, ['coalesce', ['get', 'render_height'], 6]],
          'fill-extrusion-base': ['coalesce', ['get', 'render_min_height'], 0],
          'fill-extrusion-opacity': 0.82 } },
      { id: 'road-name', type: 'symbol', source: 'omt', 'source-layer': 'transportation_name', minzoom: 13,
        layout: { 'symbol-placement': 'line', 'text-field': NAME, 'text-font': ['Noto Sans Regular'],
          'text-size': ['interpolate', ['linear'], ['zoom'], 13, 11, 18, 17] },
        paint: { 'text-color': '#cfe4ff', 'text-halo-color': '#081022', 'text-halo-width': 1.6 } },
      { id: 'place', type: 'symbol', source: 'omt', 'source-layer': 'place', maxzoom: 17,
        filter: cls(['city', 'town', 'village', 'suburb', 'quarter']),
        layout: { 'text-field': NAME, 'text-font': ['Noto Sans Bold'],
          'text-size': ['match', ['get', 'class'], 'city', 20, 'town', 17, 14] },
        paint: { 'text-color': '#ffffff', 'text-halo-color': '#081022', 'text-halo-width': 1.8 } }
    ]
  };

  // The theme: hue shift and saturation for the map, accent colors for the main roads and the arrow
  var q = new URLSearchParams(location.search), hue = +(q.get('h') || 0), sat = +(q.get('s') || 100) / 100;
  var accent = '#' + (q.get('a') || '38bdf8'), accent2 = '#' + (q.get('b') || '2dd4bf');
  function shift(hex) {
    var r = parseInt(hex.substr(1, 2), 16) / 255, g = parseInt(hex.substr(3, 2), 16) / 255, b = parseInt(hex.substr(5, 2), 16) / 255;
    var x = Math.max(r, g, b), n = Math.min(r, g, b), l = (x + n) / 2, d = x - n, h = 0, s = 0;
    if (d) {
      s = d / (1 - Math.abs(2 * l - 1));
      h = x === r ? ((g - b) / d) % 6 : x === g ? (b - r) / d + 2 : (r - g) / d + 4;
    }
    h = (h * 60 + hue + 720) % 360;
    s *= sat;
    function f(k) {
      k = (k + h / 30) % 12;
      return Math.round(255 * (l - s * Math.min(l, 1 - l) * Math.max(-1, Math.min(k - 3, 9 - k, 1)))).toString(16).padStart(2, '0');
    }
    return '#' + f(0) + f(8) + f(4);
  }
  if (hue || sat !== 1) style = JSON.parse(JSON.stringify(style).replace(/#[0-9a-f]{6}/g, shift));
  style.layers.forEach(function (l) {
    if (l.id === 'major') l.paint['line-color'] = accent;
    if (l.id === 'route' || l.id === 'route-glow') l.paint['line-color'] = accent2;
  });
  document.body.style.background = document.getElementById('map').style.background = shift('#081022');

  var map, marker, follow = true, cur = null, from = null, to = null, t0 = 0, raf = 0, speed = 0;
  var DUR = 1100, route = null, flag = null, overview = 0, shown = '';

  function say(m) { if (window.Host) window.Host.onMapState(m); }

  try {
    map = new maplibregl.Map({ container: 'map', style: style, center: [35.2, 39.0], zoom: 5, pitch: 60,
      maxPitch: 70, attributionControl: false, fadeDuration: 150, dragRotate: true });
  } catch (e) {
    say('nogl');
    return;
  }

  var el = document.createElement('div');
  el.id = 'car';
  el.innerHTML = '<svg viewBox="0 0 64 64" width="64" height="64"><defs><linearGradient id="g" x1="0" y1="0" x2="0" y2="1">' +
    '<stop offset="0" stop-color="' + accent + '"/><stop offset="1" stop-color="' + accent2 + '"/></linearGradient></defs>' +
    '<circle cx="32" cy="32" r="30" fill="' + accent + '" fill-opacity=".18" stroke="' + accent + '" stroke-opacity=".5"/>' +
    '<path d="M32 9 50 50 32 41 14 50Z" fill="url(#g)" stroke="#fff" stroke-width="2.5" stroke-linejoin="round"/></svg>';
  marker = new maplibregl.Marker({ element: el, rotationAlignment: 'map', pitchAlignment: 'map' });

  function padding() {
    var h = map.getContainer().clientHeight;
    return { top: h * 0.34, bottom: 0, left: 0, right: 0 };
  }
  function zoomFor(kmh) { return kmh > 100 ? 15.7 : kmh > 70 ? 16.3 : kmh > 35 ? 16.9 : 17.4; }
  function turn(a, b) { return ((b - a + 540) % 360) - 180; }

  function frame() {
    raf = 0;
    if (!to) return;
    var k = Math.min(1, (performance.now() - t0) / DUR);
    cur = { lon: from.lon + (to.lon - from.lon) * k, lat: from.lat + (to.lat - from.lat) * k,
      brg: from.brg + turn(from.brg, to.brg) * k, zoom: from.zoom + (to.zoom - from.zoom) * k };
    marker.setLngLat([cur.lon, cur.lat]).setRotation(cur.brg);
    if (follow && !overview) map.jumpTo({ center: [cur.lon, cur.lat], bearing: cur.brg, zoom: cur.zoom, pitch: 60, padding: padding() });
    if (k < 1) raf = requestAnimationFrame(frame);
  }

  function setFollow(f) {
    if (!f && overview) { clearTimeout(overview); overview = 0; }
    if (follow === f) return;
    follow = f;
    say(f ? 'follow' : 'free');
  }
  ['dragstart', 'pitchstart', 'rotatestart', 'zoomstart'].forEach(function (n) {
    map.on(n, function (e) { if (e.originalEvent) setFollow(false); });
  });
  var failed = false;
  map.on('error', function () { if (!failed && !map.isStyleLoaded()) { failed = true; say('offline'); } });
  map.on('sourcedata', function (e) { if (failed && e.isSourceLoaded) { failed = false; say('online'); } });
  map.once('load', function () { say('ready'); });

  function decode(s) {
    var r = [], i = 0, y = 0, x = 0;
    function next() {
      var v = 0, k = 0, b;
      do { b = s.charCodeAt(i++) - 63; v |= (b & 31) << k; k += 5; } while (b >= 32);
      return v & 1 ? ~(v >> 1) : v >> 1;
    }
    while (i < s.length) { y += next(); x += next(); r.push([x / 1e6, y / 1e6]); }
    return r;
  }
  function drawRoute(c) { var s = map.getSource('route'); if (s) s.setData(line(c)); }

  window.Drive = {
    // An encoded polyline or an empty string
    route: function (s, show) {
      if (s === shown) return;
      shown = s;
      route = s ? decode(s) : null;
      if (flag) { flag.remove(); flag = null; }
      clearTimeout(overview);
      overview = 0;
      drawRoute(route || []);
      if (!route) return;
      var e = document.createElement('div');
      e.innerHTML = '<svg viewBox="0 0 48 60" width="48" height="60"><path d="M24 58C10 38 4 31 4 21a20 20 0 0 1 40 0c0 10-6 17-20 37Z" fill="' +
        accent2 + '" stroke="#fff" stroke-width="3"/><circle cx="24" cy="21" r="8" fill="#fff"/></svg>';
      flag = new maplibregl.Marker({ element: e, anchor: 'bottom' }).setLngLat(route[route.length - 1]).addTo(map);
      if (!show || !follow) return;
      // Show the whole route for a while
      var b = new maplibregl.LngLatBounds();
      route.forEach(function (p) { b.extend(p); });
      var h = map.getContainer().clientHeight, w = map.getContainer().clientWidth;
      map.setPadding({ top: 0, bottom: 0, left: 0, right: 0 });
      overview = setTimeout(function () { overview = 0; if (cur) cur.zoom = map.getZoom(); if (to) window.Drive.update(to.lat, to.lon, to.brg, speed); }, 5000);
      map.fitBounds(b, { pitch: 20, bearing: 0, duration: 1200, maxZoom: 16,
        padding: { top: h * 0.2, bottom: h * 0.28, left: w * 0.3, right: w * 0.26 } });
    },
    progress: function (i) {
      if (!route || overview) return;
      // The passed part is hidden, a part far away is not visible anyway
      var c = route.slice(i + 1, i + 1500);
      if (to) c.unshift([to.lon, to.lat]);
      if (c.length > 1) drawRoute(c);
    },
    update: function (lat, lon, brg, kmh) {
      speed = kmh;
      var first = !cur;
      var slow = kmh < 3;
      // Araç dururken GPS yönü anlamsız ve gürültülüdür; bu da oku titretir.
      // Düşük hızda son yönü koru ve ~5 m altındaki konum oynamalarını yok say.
      if (slow && cur) {
        if (Math.abs(cur.lat - lat) + Math.abs(cur.lon - lon) < 0.00005) return;
        brg = cur.brg;
      }
      to = { lat: lat, lon: lon, brg: brg, zoom: zoomFor(kmh) };
      from = first ? to : cur;
      if (!first && Math.abs(from.lat - lat) + Math.abs(from.lon - lon) > 0.05) from = to;
      if (first) marker.setLngLat([lon, lat]).addTo(map);
      t0 = performance.now();
      if (!raf) raf = requestAnimationFrame(frame);
    },
    center: function () {
      if (cur) cur.zoom = map.getZoom();
      setFollow(true);
      if (to) window.Drive.update(to.lat, to.lon, to.brg, speed);
    }
  };
})();
