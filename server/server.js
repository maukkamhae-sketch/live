const http = require('http');
const fs = require('fs');
const { TikTokLiveConnection } = require('tiktok-live-connector');

const USER = process.env.TIKTOK_USER;            // username tanpa @
const KEY = process.env.KEY;                     // kata sandi overlay
const MIN = Number(process.env.MIN_COIN || 10);  // koin per 1 video
const SEC = Number(process.env.MAX_SEC || 60);   // durasi per video
if (!USER || !KEY) throw new Error('Isi TIKTOK_USER dan KEY');

const coins = new Map(), queue = [], clients = new Set();
let now = null;

const send = (res) => res.write(`data: ${JSON.stringify(now)}\n\n`);
function next() {
  now = queue.shift() || null;
  clients.forEach(send);
  if (now) setTimeout(next, SEC * 1000);
}
const sound = fs.readFileSync(__dirname + '/mawar.mp3');
const mawar = () => clients.forEach((res) => res.write('event: mawar\ndata: 1\n\n'));
const followSound = fs.readFileSync(__dirname + '/follow.mp3');
const FILE = __dirname + '/followers.json';
let saved = [];
try { saved = JSON.parse(fs.readFileSync(FILE)); } catch {}
const followed = new Set(saved);
const follow = () => clients.forEach((res) => res.write('event: follow\ndata: 1\n\n'));
function add(name, text) {
  const m = String(text).match(/(?:youtu\.be\/|v=|shorts\/|^)([\w-]{11})(?![\w-])/);
  if (!m || queue.length >= 20) return false;
  queue.push({ id: m[1], name });
  if (!now) next();
  return true;
}

const page = `<!doctype html><meta name="viewport" content="width=device-width,initial-scale=1">
<style>html,body{margin:0;height:100%;background:transparent;font:bold 14px sans-serif;color:#fff}
iframe{width:100%;height:100%;border:0}#n{position:fixed;left:6px;top:6px;background:#000a;padding:3px 8px;border-radius:6px}</style>
<div id="v"></div><div id="n">MediaShare siap</div>
<script>
const es=new EventSource('/events'+location.search);
es.addEventListener('mawar',()=>{const a=new Audio('/mawar.mp3'+location.search);a.play()});
es.addEventListener('follow',()=>{new Audio('/follow.mp3'+location.search).play()});
es.onmessage=e=>{
  const d=JSON.parse(e.data);
  v.style.height='100%';
  v.innerHTML=d?'<iframe allow="autoplay" src="https://www.youtube.com/embed/'+d.id+'?autoplay=1&controls=0&playsinline=1"></iframe>':'';
  n.textContent=d?'Dari '+d.name:'';n.style.display=d?'':'none';
};
</script>`;

http.createServer((req, res) => {
  const u = new URL(req.url, 'http://x');
  if (u.searchParams.get('key') !== KEY) { res.writeHead(403); return res.end('key salah'); }
  if (u.pathname === '/events') {
    res.writeHead(200, { 'Content-Type': 'text/event-stream', 'Cache-Control': 'no-cache' });
    clients.add(res); send(res);
    const ping = setInterval(() => res.write(':\n\n'), 20000);
    return req.on('close', () => { clearInterval(ping); clients.delete(res); });
  }
  if (u.pathname === '/mawar.mp3') {
    res.writeHead(200, { 'Content-Type': 'audio/mpeg', 'Content-Length': sound.length });
    return res.end(sound);
  }
  if (u.pathname === '/follow.mp3') {
    res.writeHead(200, { 'Content-Type': 'audio/mpeg', 'Content-Length': followSound.length });
    return res.end(followSound);
  }
  if (u.pathname === '/test-follow') { follow(); return res.end('suara dikirim'); }
  if (u.pathname === '/test-mawar') { mawar(); return res.end('suara dikirim'); }
  if (u.pathname === '/test') {
    return res.end(add('Tes', u.searchParams.get('v') || '') ? 'masuk antrean' : 'link salah');
  }
  res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
  res.end(page);
}).listen(process.env.PORT || 3000);

const live = new TikTokLiveConnection(USER, process.env.SIGN_KEY ? { signApiKey: process.env.SIGN_KEY } : {});
const who = (d) => d.user?.uniqueId || d.user?.displayId || d.uniqueId;
function connect() {
  live.connect().then(() => console.log('Tersambung ke live'))
    .catch((e) => { console.log('Gagal:', e.message); setTimeout(connect, 15000); });
}
live.on('disconnected', () => setTimeout(connect, 15000));
live.on('gift', (d) => {
  const g = d.giftDetails || d.gift || {};
  const name = g.giftName || g.name || d.giftName || '';
  if (Number(d.giftId) === 5655 || /^(rose|mawar)$/i.test(name)) mawar();
  if ((g.giftType || g.type || d.giftType) === 1 && !d.repeatEnd) return; // tunggu combo selesai
  const coin = g.diamondCount || d.diamondCount || 0;
  const total = (coins.get(who(d)) || 0) + coin * (d.repeatCount || 1);
  coins.set(who(d), total);
  console.log(who(d), 'kirim', name, 'saldo', total);
});
live.on('follow', (d) => {
  if (followed.has(who(d))) return;
  followed.add(who(d));
  fs.writeFile(FILE, JSON.stringify([...followed]), () => {});
  follow();
});
live.on('chat', (d) => {
  const [cmd, link] = String(d.comment || d.content || '').trim().split(/\s+/);
  const have = coins.get(who(d)) || 0;
  if (cmd === '!play' && link && have >= MIN && add(who(d), link)) coins.set(who(d), have - MIN);
});
live.on('error', (e) => console.log('Error:', e?.info || e?.message || e));
connect();
