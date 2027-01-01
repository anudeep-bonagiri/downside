// The game's own numbers, from game/app/src/main/java/com/downside/game: Gravity.kt PULL and BREATH, Game.kt POUR_COUNT and POUR_R.
const PULL = 1.62;        // metres per second squared
const BREATH = 350;       // ms the marbles hang still before the new pull starts
const COUNT = 50;
const RADIUS = 0.062;     // metres
const UNIT = 0.0085;      // metres to one unit of the jar drawing in index.html, which is 102 by 62
const TILT = 48 * Math.PI / 180;   // Tip is caught mid-tip, mouth up and to the right, as in media/mascot.svg
const COS = Math.cos(TILT), SIN = Math.sin(TILT);
const BURST = 10;         // marbles that tumble out the moment the page opens, so the floor is never bare
const TRICKLE = 24;       // marbles that run out on their own before anyone presses anything
const WAYS = { down: [0, 1], up: [0, -1], left: [-1, 0], right: [1, 0] };
const NAMES = { down: 'The floor is the floor again.', up: 'The ceiling is the floor now.', left: 'The left wall is the floor now.', right: 'The right wall is the floor now.' };
const PLACES = { down: 'the floor', up: 'the ceiling', left: 'the left wall', right: 'the right wall' };
const LABELS = { down: 'floor', up: 'ceiling', left: 'left wall', right: 'right wall' };

const room = document.getElementById('room'), canvas = document.getElementById('marbles'), now = document.getElementById('now');
const jar = document.getElementById('jar'), inside = document.getElementById('inside');
const walls = [...document.querySelectorAll('.wall')];
const pen = canvas.getContext('2d');
const calm = matchMedia('(prefers-reduced-motion: reduce)');
const SHOW = 600;         // ms after arrival before the room tips once on its own, onto the right wall
let green = '#0E6B45';    // the marble colour comes from the page, which lightens it a step in the dark
const readGreen = () => { green = getComputedStyle(document.documentElement).getPropertyValue('--marble').trim() || green; };
readGreen(); matchMedia('(prefers-color-scheme: dark)').addEventListener('change', () => { readGreen(); if (calm.matches) draw(); });

// The marbles you can see through the glass: twenty places, lowest first, so the jar empties from the top.
const SLOTS = [];
for (let row = 0; row < 4; row++) for (let i = 0; i < 5; i++) {
  const c = document.createElementNS('http://www.w3.org/2000/svg', 'circle'), x = 10.3 + (row % 2) * 7.3 + i * 14.6, y = 52.2 - row * 12.7;
  c.setAttribute('cx', x); c.setAttribute('cy', y); c.setAttribute('r', RADIUS / UNIT);
  c.low = y * COS - x * SIN; inside.append(c); SLOTS.push(c);
}
SLOTS.sort((p, q) => q.low - p.low);
let inJar = COUNT;
function showJar() {
  const full = Math.ceil(inJar * SLOTS.length / COUNT);
  SLOTS.forEach((c, i) => { c.style.display = i < full ? '' : 'none'; });
}
showJar();

let W = 0, H = 0, metre = 160, unit = 1, foot = { x: 0, y: 0 };
const E = { up: 44, down: 44, left: 44, right: 44 };   // px, how thick each wall is: read from the page, which adds the safe area
/** A point of the jar drawing, in pixels of the room. The jar stands on its bottom left corner. */
const onJar = (x, y) => ({ x: foot.x + (x * COS + (y - 62) * SIN) * unit, y: foot.y + (-x * SIN + (y - 62) * COS) * unit });
function place() {
  W = room.clientWidth; H = room.clientHeight;
  for (const b of walls) E[b.dataset.way] = b.dataset.way === 'up' || b.dataset.way === 'down' ? b.offsetHeight : b.offsetWidth;
  const wide = W >= 900;
  metre = Math.max(160, Math.min(W, H) / 3.2);     // the room is about 2.4 m wide on a phone, 3.2 m high on a laptop
  unit = UNIT * metre;
  foot = { x: wide ? W * .56 : E.left + (62 * SIN + 5) * unit, y: H - E.down };   // on a wide screen Tip stands in the right half, clear of the words
  Object.assign(jar.style, { left: foot.x + 'px', top: foot.y - 62 * unit + 'px', width: 102 * unit + 'px', height: 62 * unit + 'px', visibility: 'visible' });   // hidden until now, so it never flashes over the words
}
place();
room.classList.add('fresh');
// The small clip plays where it is. A press pauses it or starts it, and the play mark shows only while it is stopped.
const peek = document.getElementById('peek'), box = document.querySelector('.peek');
peek.addEventListener('play', () => box.classList.add('playing')); peek.addEventListener('pause', () => box.classList.remove('playing'));
document.getElementById('play').addEventListener('click', e => { e.stopPropagation(); if (peek.paused) peek.play().catch(() => {}); else peek.pause(); });
// It also plays on its own, unless the visitor asked for less motion.
if (!calm.matches) peek.play().catch(() => {});

const { default: Matter } = await import('matter-js');   // the physics loads after the room is drawn
const { Engine, Bodies, Body, Composite } = Matter;
const engine = Engine.create({ positionIterations: 10, velocityIterations: 8 });
engine.gravity.scale = 0;   // the pull is added by hand, in metres

let fixed = [], way = 'down', clock = 0, holdUntil = 0, nextOut = 0, pouring = false, touched = false, shown = false, showAt = Infinity, told = true, lastMetre = metre;
let marbles = [];
const perTick = v => v * metre / 60;     // metres per second to Matter's pixels per sixtieth

function build() {
  const oldW = W, oldH = H;
  place();
  const dpr = Math.min(devicePixelRatio || 1, 2);
  canvas.width = W * dpr; canvas.height = H * dpr; pen.setTransform(dpr, 0, 0, dpr, 0, 0);
  Composite.remove(engine.world, fixed);
  const t = 400, o = { isStatic: true, friction: .4, restitution: .3 }, body = onJar(43.5, 31), neck = onJar(93, 31);
  fixed = [
    Bodies.rectangle(W / 2, E.up - t / 2, W + 2 * t, t, o), Bodies.rectangle(W / 2, H - E.down + t / 2, W + 2 * t, t, o),
    Bodies.rectangle(E.left - t / 2, H / 2, t, H + 2 * t, o), Bodies.rectangle(W - E.right + t / 2, H / 2, t, H + 2 * t, o),
    Bodies.rectangle(body.x, body.y, 87 * unit, 62 * unit, { ...o, angle: -TILT, chamfer: { radius: 12 * unit } }),   // the jar stays put, like the furniture does in the game
    Bodies.rectangle(neck.x, neck.y, 18 * unit, 47 * unit, { ...o, angle: -TILT }),
  ];
  Composite.add(engine.world, fixed);
  const grow = metre / lastMetre; lastMetre = metre;
  const r = RADIUS * metre;
  for (const m of marbles) {
    if (grow !== 1) Body.scale(m, grow, grow);
    Body.setPosition(m, { x: Math.min(W - E.right - r, Math.max(E.left + r, m.position.x * W / oldW)), y: Math.min(H - E.down - r, Math.max(E.up + r, m.position.y * H / oldH)) });
  }
}

/** One marble leaves the mouth of the jar, if there is room for it there. */
function letOut() {
  const r = RADIUS * metre, at = onJar(102 + RADIUS / UNIT + 2, 31);
  let free = false;
  for (let lift = 0; lift < 6 && !free; lift++) {
    free = marbles.every(m => Math.hypot(m.position.x - at.x, m.position.y - at.y) > 2.1 * r);
    if (!free) at.y -= r * 1.6;
  }
  if (!free) return false;
  const n = COUNT - inJar, wob = (n * 0.618034) % 1;
  const m = Bodies.circle(at.x, at.y, r, { restitution: .45, friction: .08, frictionAir: 0, density: .0025, slop: .02 });
  const go = pouring ? 1.3 + wob * 1.7 : n < BURST ? .7 + wob * 1.5 : 2.0 + wob * 2.1;     // metres per second, out along the neck
  Body.setVelocity(m, { x: perTick(go * COS), y: perTick(-go * SIN) });
  marbles.push(m); Composite.add(engine.world, m);
  inJar--; showJar();
  if (!calm.matches) document.getElementById('limb').animate([{ transform: 'rotate(-160deg)' }, {}], { duration: 260, easing: 'cubic-bezier(.2,.8,.2,1)' });
  return true;
}

function mood() {
  const holding = clock < holdUntil;
  jar.dataset.mood = holding || (pouring && inJar > 0) ? 'oh' : 'smile';
  jar.dataset.lid = pouring && inJar > 0 ? 'wide' : inJar === 0 || (!pouring && COUNT - inJar >= TRICKLE) ? 'shut' : 'ajar';
}

/** Gravity turns. byHand is false for the one turn the page makes on its own to show what a press does. */
function turn(to, tell = true, byHand = true) {
  way = to; holdUntil = clock + BREATH;
  if (tell) { pouring = true; shown = true; told = false; now.textContent = NAMES[to]; }
  if (tell && byHand) { touched = true; room.classList.remove('fresh'); }
  for (const m of marbles) Body.setVelocity(m, { x: m.velocity.x * .2, y: m.velocity.y * .2 });
  for (const b of walls) {
    b.setAttribute('aria-pressed', b.dataset.way === to);
    b.firstElementChild.textContent = b.dataset.way !== to ? 'press the ' + LABELS[b.dataset.way] : shown ? 'floor now' : LABELS[b.dataset.way];
  }
  const [x, y] = WAYS[to];          // Tip watches where they are about to go
  jar.style.setProperty('--lx', (x * COS - y * SIN) * 2.4 + 'px'); jar.style.setProperty('--ly', (x * SIN + y * COS) * 2.4 + 'px');
  mood();
}

/** All fifty go back in the jar and pour again. The first time, they pour onto the right wall. */
function spill() {
  Composite.remove(engine.world, marbles); marbles = []; inJar = COUNT; showJar();
  turn(touched ? way : 'right');
}

const STEP = 1000 / 120;
function step() {
  clock += STEP;
  if (!shown && clock >= showAt) turn('right', true, false);
  if (clock >= holdUntil) {
    const [x, y] = WAYS[way], a = PULL * metre / 1e6;   // px per ms squared
    for (const m of marbles) m.force.x += m.mass * a * x, m.force.y += m.mass * a * y;
    if (inJar > 0 && clock >= nextOut && (pouring || COUNT - inJar < TRICKLE)) {
      nextOut = clock + (letOut() ? (pouring ? 60 : COUNT - inJar < BURST ? 110 : 800) : 40);
      mood();
    }
  }
  Engine.update(engine, STEP);
}

function draw() {
  pen.clearRect(0, 0, W, H);
  const r = RADIUS * metre;
  for (const m of marbles) {
    pen.save(); pen.translate(m.position.x, m.position.y);
    pen.fillStyle = green; pen.beginPath(); pen.arc(0, 0, r, 0, 7); pen.fill();
    pen.rotate(m.angle);        // a swirl in the glass, so you can see it roll
    pen.strokeStyle = '#5FA783'; pen.lineWidth = r * .26; pen.lineCap = 'round';
    pen.beginPath(); pen.moveTo(-r * .5, -r * .15); pen.bezierCurveTo(-r * .1, -r * .7, r * .1, r * .7, r * .5, r * .15); pen.stroke();
    pen.rotate(-m.angle);
    pen.fillStyle = '#FBF0E7'; pen.beginPath(); pen.arc(-r * .36, -r * .4, r * .15, 0, 7); pen.fill();
    pen.restore();
  }
}

/** Says so once, when all fifty are out and lying still. Counted from the marbles, not assumed. */
function rest() {
  if (told || inJar > 0 || clock < holdUntil + 1500) return;
  if (marbles.some(m => m.speed > .12)) return;
  // On the wall means touching it, or resting on a marble that is. The jar stays put, so it can keep some back.
  const r = RADIUS * metre, gap = { down: m => H - E.down - m.position.y, up: m => m.position.y - E.up, left: m => m.position.x - E.left, right: m => W - E.right - m.position.x }[way];
  const on = new Set(marbles.filter(m => gap(m) < r * 1.4));
  for (const m of on) for (const n of marbles) if (!on.has(n) && Math.hypot(m.position.x - n.position.x, m.position.y - n.position.y) < r * 2.4) on.add(n);
  const held = COUNT - on.size;
  told = true; mood();
  now.textContent = held ? `${COUNT - held} are on ${PLACES[way]}. Tip is in the way of the other ${held === 1 ? 'one' : held}.` : `All fifty are on ${PLACES[way]}.`;
  if (!touched) now.textContent += ' Your turn.';
}

let last = performance.now(), owed = 0, seen = true;
function frame(t) {
  owed = Math.min(owed + t - last, 60); last = t;
  while (owed >= STEP) { step(); owed -= STEP; }
  if (clock === holdUntil || (clock >= holdUntil && clock - holdUntil < 2 * STEP)) mood();
  draw(); rest();
  if (seen) requestAnimationFrame(frame);
}

/** With reduced motion the marbles are simply there, where they would have come to rest. */
function settle() {
  for (let i = 0; i < 4000 && (i < 1500 || inJar > 0 && pouring); i++) step();
  for (let i = 0; i < 1300; i++) step();
  mood(); draw(); told = !pouring; rest();
}

build(); turn('down', false);
for (let i = 0; i < 3.2 * 120; i++) step();   // the page opens 3.2 seconds into the spill, so the first ten are already on the floor
showAt = clock + SHOW;
if (calm.matches) { turn('right', true, false); settle(); } else requestAnimationFrame(t => { last = t; frame(t); });
addEventListener('resize', () => { build(); if (calm.matches) settle(); });
new IntersectionObserver(([e]) => {       // nothing runs while the room is scrolled away
  const was = seen; seen = e.isIntersecting;
  if (seen && !was && !calm.matches) requestAnimationFrame(t => { last = t; frame(t); });
}).observe(room);

const go = to => { turn(to); if (calm.matches) settle(); };
walls.forEach(b => b.addEventListener('click', e => { e.stopPropagation(); go(b.dataset.way); }));
document.getElementById('tip').addEventListener('click', e => { e.stopPropagation(); spill(); if (calm.matches) settle(); });
jar.addEventListener('click', e => { e.stopPropagation(); spill(); if (calm.matches) settle(); });
// A press anywhere else in the room counts for the edge it is nearest to.
room.addEventListener('click', e => {
  if (e.target.closest('a, button')) return;
  const b = room.getBoundingClientRect(), x = (e.clientX - b.left) / b.width, y = (e.clientY - b.top) / b.height;
  const near = { left: x, right: 1 - x, up: y, down: 1 - y };
  go(Object.keys(near).sort((p, q) => near[p] - near[q])[0]);
});
const KEYS = { ArrowUp: 'up', ArrowDown: 'down', ArrowLeft: 'left', ArrowRight: 'right' };
room.addEventListener('keydown', e => { if (KEYS[e.key]) { e.preventDefault(); go(KEYS[e.key]); room.querySelector(`.wall[data-way="${KEYS[e.key]}"]`).focus(); } });
