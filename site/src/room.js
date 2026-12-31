import Matter from 'matter-js';

// The game's own numbers, from game/app/src/main/java/com/downside/game: Gravity.kt PULL and BREATH, Game.kt POUR_COUNT and POUR_R.
const PULL = 1.62;        // metres per second squared
const BREATH = 350;       // ms the marbles hang still before the new pull starts
const COUNT = 50;
const RADIUS = 0.062;     // metres
const GLASS = [['#C9661B', '#FFD07A'], ['#24499E', '#A9CDFF'], ['#8E1F1A', '#FF9C86'], ['#0E6B45', '#B6F0A0'], ['#B9B2A2', '#FFFDF4']];  // Props.kt, the five marbles in the tin
const WAYS = { down: [0, 1], up: [0, -1], left: [-1, 0], right: [1, 0] };
const NAMES = { down: 'The floor is the floor again.', up: 'The ceiling is the floor now.', left: 'The left wall is the floor now.', right: 'The right wall is the floor now.' };

const { Engine, Bodies, Body, Composite } = Matter;
const room = document.getElementById('room'), canvas = document.getElementById('marbles'), now = document.getElementById('now');
const pen = canvas.getContext('2d');
const calm = matchMedia('(prefers-reduced-motion: reduce)');
const engine = Engine.create({ positionIterations: 10, velocityIterations: 8 });
engine.gravity.scale = 0;   // the pull is added by hand, in metres

let W = 0, H = 0, metre = 150, edges = [], way = 'down', holdUntil = 0;
const marbles = [];

function size() {
  const oldW = W || room.clientWidth, oldH = H || room.clientHeight;
  W = room.clientWidth; H = room.clientHeight;
  const dpr = Math.min(devicePixelRatio || 1, 2);
  canvas.width = W * dpr; canvas.height = H * dpr; pen.setTransform(dpr, 0, 0, dpr, 0, 0);
  const next = Math.max(150, Math.min(W, H) / 4.2);     // the room is about 2.6 m wide on a phone, 4.2 m high on a laptop
  const grow = next / metre; metre = next;
  Composite.remove(engine.world, edges);
  const t = 400, o = { isStatic: true, friction: .4, restitution: .3 };
  edges = [
    Bodies.rectangle(W / 2, 44 - t / 2, W + 2 * t, t, o), Bodies.rectangle(W / 2, H - 44 + t / 2, W + 2 * t, t, o),
    Bodies.rectangle(44 - t / 2, H / 2, t, H + 2 * t, o), Bodies.rectangle(W - 44 + t / 2, H / 2, t, H + 2 * t, o),
  ];
  Composite.add(engine.world, edges);
  for (const m of marbles) {
    if (grow !== 1) Body.scale(m, grow, grow);
    const r = RADIUS * metre + 44;
    Body.setPosition(m, { x: Math.min(W - r, Math.max(r, m.position.x * W / oldW)), y: Math.min(H - r, Math.max(r, m.position.y * H / oldH)) });
  }
}

function fill() {
  const r = RADIUS * metre, inner = W - 88 - 4 * r;
  for (let i = 0; i < COUNT; i++) {
    const m = Bodies.circle(44 + 2 * r + (i * 0.618034 % 1) * inner, 44 + 2 * r + (i * 0.37 % 1) * (H * .22), r, { restitution: .45, friction: .08, frictionAir: 0, density: .0025, slop: .02 });
    m.glass = GLASS[i % GLASS.length];
    marbles.push(m);
  }
  Composite.add(engine.world, marbles);
}

function turn(to, tell = true) {
  way = to; holdUntil = performance.now() + BREATH;
  for (const m of marbles) Body.setVelocity(m, { x: m.velocity.x * .2, y: m.velocity.y * .2 });
  document.querySelectorAll('.wall').forEach(b => b.setAttribute('aria-pressed', b.dataset.way === to));
  if (tell) now.textContent = NAMES[to];
}

const STEP = 1000 / 120;
function step() {
  if (performance.now() >= holdUntil) {
    const [x, y] = WAYS[way], a = PULL * metre / 1e6;   // px per ms squared
    for (const m of marbles) m.force.x += m.mass * a * x, m.force.y += m.mass * a * y;
  }
  Engine.update(engine, STEP);
}

function draw() {
  pen.clearRect(0, 0, W, H);
  const r = RADIUS * metre;
  for (const m of marbles) {
    pen.save(); pen.translate(m.position.x, m.position.y);
    pen.rotate(m.angle);
    pen.fillStyle = m.glass[0]; pen.beginPath(); pen.arc(0, 0, r, 0, 7); pen.fill();
    pen.strokeStyle = m.glass[1]; pen.lineWidth = r * .34; pen.lineCap = 'round';
    pen.beginPath(); pen.moveTo(-r * .55, -r * .2); pen.bezierCurveTo(-r * .1, -r * .75, r * .1, r * .75, r * .55, r * .2); pen.stroke();
    pen.rotate(-m.angle);
    pen.fillStyle = 'rgba(255,255,255,.75)'; pen.beginPath(); pen.arc(-r * .35, -r * .4, r * .16, 0, 7); pen.fill();
    pen.restore();
  }
}

let last = performance.now(), owed = 0;
function frame(t) {
  owed = Math.min(owed + t - last, 60); last = t;
  while (owed >= STEP) { step(); owed -= STEP; }
  draw(); requestAnimationFrame(frame);
}

/** With reduced motion the marbles are simply there, on the new floor. */
function settle() { holdUntil = 0; for (let i = 0; i < 1400; i++) step(); draw(); }

size(); fill(); turn('down', false);
if (calm.matches) settle(); else requestAnimationFrame(t => { last = t; frame(t); });
addEventListener('resize', () => { size(); if (calm.matches) settle(); });
const go = to => { turn(to); if (calm.matches) settle(); };
document.querySelectorAll('.wall').forEach(b => b.addEventListener('click', () => go(b.dataset.way)));
const ORDER = ['down', 'up', 'left', 'right'];
document.getElementById('tip').addEventListener('click', () => go(ORDER[(ORDER.indexOf(way) + 1) % 4]));
