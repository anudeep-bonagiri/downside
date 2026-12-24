#!/usr/bin/env python3
"""Write the game's shader graph materials as USDA text. Run it after changing a look, then build.

Each look is ordinary math on Node objects. Every node is checked against PICO's own node definitions.
"""
import glob, os, sys, uuid
import xml.etree.ElementTree as ET

LIB = os.path.expanduser('~/Library/PICO/sdk/6.3/editor/Spatial Editor.app/Contents/Resources/materialx')
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../editor-asset/src/main/res3d/SpatialPackContent/Sources/Scenes/Looks.usda')
USD = {'float': 'float', 'vector3': 'float3', 'color3': 'color3f', 'string': 'string', 'integer': 'int', 'boolean': 'bool'}
DEFS = {}
for f in glob.glob(LIB + '/**/*.mtlx', recursive=True):
    try:
        root = ET.parse(f).getroot()
    except ET.ParseError:
        continue
    for d in root.iter('nodedef'):
        DEFS.setdefault(d.get('name'), {i.get('name'): i.get('type') for i in d.findall('input')})


def lit(v):
    if isinstance(v, (tuple, list)): return '(' + ', '.join(repr(float(x)) for x in v) + ')'
    if isinstance(v, str): return f'"{v}"'
    if isinstance(v, bool): return str(int(v))
    return repr(float(v))


class Mat:
    def __init__(self, name, blend='OPAQUE', cull='BACK', depth_write=True, tone=True):
        self.name, self.blend, self.cull, self.dw, self.tone = name, blend, cull, depth_write, tone
        self.params, self.nodes, self.memo = [], [], {}

    def param(self, name, kind, default):
        self.params.append((name, kind, default))
        return N(self, f'</Root/{self.name}.inputs:{name}>', kind)

    def node(self, nd, kind, **inp):
        types = DEFS.get(nd)
        if types is None: sys.exit(f'{self.name}: PICO has no node called {nd}')
        for k in inp:
            if k not in types: sys.exit(f'{self.name}: {nd} has no input {k}, it has {list(types)}')
        key = (nd, tuple((k, v.ref if isinstance(v, N) else str(v)) for k, v in sorted(inp.items())))
        if key in self.memo: return self.memo[key]
        nm = f'n{len(self.nodes)}_{[p for p in nd.split("_") if p][1]}'
        body = [f'uniform token info:id = "{nd}"']
        for k, v in inp.items():
            t = USD[types[k]]
            if isinstance(v, N):
                if USD[v.kind] != t: sys.exit(f'{self.name}: {nd}.{k} wants {types[k]}, got {v.kind}')
                body.append(f'{t} inputs:{k}.connect = {v.ref}')
            else:
                body.append(f'{t} inputs:{k} = {lit(v)}')
        body.append(f'{"token" if kind == "surface" else USD[kind]} outputs:out')
        self.nodes.append((nm, body))
        n = N(self, f'</Root/{self.name}/{nm}.outputs:out>', kind)
        self.memo[key] = n
        return n

    def text(self, surface):
        o = [f'    def Material "{self.name}" (', '        customData = {',
             f'            bool applyToneMapping = {int(self.tone)}', f'            string blendingMode = "{self.blend}"',
             f'            string cullingMode = "{self.cull}"', '            bool depthTest = 1', f'            bool depthWrite = {int(self.dw)}',
             '            string materialType = "SHADER_GRAPH"', '            float opacityThreshold = 0',
             f'            string shaderGraphGuid = "{uuid.uuid5(uuid.NAMESPACE_DNS, "downside." + self.name)}"', '        }', '    )', '    {']
        o += [f'        {USD[k]} inputs:{n} = {lit(d)}' for n, k, d in self.params]
        o.append(f'        token outputs:mtlx:surface.connect = {surface.ref}')
        for nm, body in self.nodes:
            o += ['', f'        def Shader "{nm}"', '        {'] + ['            ' + b for b in body] + ['        }']
        return '\n'.join(o + ['    }'])


class N:
    def __init__(s, m, ref, kind): s.m, s.ref, s.kind = m, ref, kind
    def _op(s, op, o, swap=False):
        scalar = isinstance(o, (int, float)) or (isinstance(o, N) and o.kind == 'float')
        fa = 'FA' if s.kind != 'float' and scalar else ''
        a, b = (o, s) if swap else (s, o)
        return s.m.node(f'ND_{op}_{s.kind}{fa}', s.kind, in1=a, in2=b)
    def __add__(s, o): return s._op('add', o)
    __radd__ = __add__
    def __sub__(s, o): return s._op('subtract', o)
    def __rsub__(s, o): return s._op('subtract', o, True)
    def __mul__(s, o): return s._op('multiply', o)
    __rmul__ = __mul__
    def __truediv__(s, o): return s._op('divide', o)
    def __neg__(s): return s * -1.0
    def __rtruediv__(s, o): return s.m.node('ND_divide_float', 'float', in1=o, in2=s)


def f1(op, x, **k): return x.m.node(f'ND_{op}_{x.kind}', x.kind, **{'in': x}, **k)
def absv(x): return f1('absval', x)
def fract(x): return f1('fractional', x)
def expf(x): return f1('exp', x)
def sinf(x): return f1('sin', x)
def deriv(op, x):
    nd = f'ND_{op}_{x.kind}'
    return x.m.node(nd, x.kind, **{list(DEFS[nd])[0]: x})
def ddx(x): return deriv('ddx', x)
def ddy(x): return deriv('ddy', x)
def norm(x): return f1('normalize', x)
def mag(x): return x.m.node('ND_magnitude_vector3', 'float', **{'in': x})
def clamp(x, lo=0.0, hi=1.0): return f1('clamp', x, low=lo, high=hi)
def maxf(a, b): return a._op('max', b)
def minf(a, b): return a._op('min', b)
def dot(a, b): return a.m.node('ND_dotproduct_vector3', 'float', in1=a, in2=b)
def dist(a, b): return a.m.node('ND_distance_vector3', 'float', in1=a, in2=b)
def smooth(x, lo, hi): return f1('smoothstep', x, low=lo, high=hi)
def mix(a, b, t): return t.m.node('ND_mix_float', 'float', bg=a, fg=b, mix=t)
def mixc(a, b, t): return t.m.node('ND_mix_color3', 'color3', bg=a, fg=b, mix=t)
def position(m, space='world'): return m.node('ND_position_vector3', 'vector3', space=space)
def normal(m, space='world'): return m.node('ND_normal_vector3', 'vector3', space=space)


LAMPS = 15
HERO = 0.09          # the marble, same as in Marble.kt


def contour():
    """The room as a night map: dusk over everything, height lines above whatever is down."""
    m = Mat('Contour', blend='TRANSPARENT', depth_write=False)
    old, new = m.param('OldDown', 'vector3', (0, -1, 0)), m.param('NewDown', 'vector3', (0, -1, 0))
    old0, new0 = m.param('OldGround', 'float', 0.0), m.param('NewGround', 'float', 0.0)
    org0 = m.param('OldOrigin', 'vector3', (0, 0, 0))
    org, front = m.param('Origin', 'vector3', (0, 0, 0)), m.param('Front', 'float', 50.0)
    dusk, ink = m.param('Dusk', 'float', 0.6), m.param('Ink', 'float', 1.0)
    beacon, bon = m.param('Beacon', 'vector3', (0, 0, 0)), m.param('BeaconOn', 'float', 0.0)
    lamp, lon = m.param('Lamp', 'vector3', (0, 0, 0)), m.param('LampOn', 'float', 0.0)
    eye, words = m.param('Eye', 'vector3', (0, 1.6, 0)), m.param('WordsWay', 'vector3', (0, -0.35, -0.94))
    oldink, newink = m.param('OldInk', 'float', 1.0), m.param('NewInk', 'float', 1.0)   # 0 until the first pinch draws the lines
    loud, mark = m.param('Loud', 'float', 1.0), m.param('Mark', 'float', 0.0)
    joy, joyon = m.param('Joy', 'float', 0.0), m.param('JoyOn', 'float', 0.0)
    P = position(m)
    px = mag(ddx(P)) + mag(ddy(P)) + 1e-5            # metres covered by one pixel here

    def lines(down, ground, shake):
        h = dot(P, down) * -1.0 - ground + shake
        g = absv(ddx(h)) + absv(ddy(h)) + 1e-6
        steep = smooth(g / px, 0.06, 0.22)           # flat ground has no height lines
        def line(step, width):
            f = absv(fract(h / step + 0.5) - 0.5)    # distance to the nearest line, in steps
            w = g / step                             # one pixel, in steps
            fade = 1.0 - smooth(w, 0.22, 0.5)        # too dense to read: let go
            return (1.0 - smooth(f, w * width, w * (width + 1.0))) * fade
        return h, maxf(line(0.2, 0.35) * 0.42, line(1.0, 0.9)) * steep

    ho, lo = lines(old, old0, 0.0)
    d = dist(P, org)
    since = maxf(front - d, 0.0)                     # the new lines ring like plucked strings, then settle
    hn, ln = lines(new, new0, sinf(since * 16.0) * expf(since * -2.6) * 0.05)
    swept = 1.0 - smooth(d, front - 0.25, front)     # 1 where the new down has arrived
    L, H = mix(lo * oldink, ln * newink, swept), mix(ho, hn, swept)
    # The lines are loudest near the marble and the cup, and step aside for the words.
    near = clamp(expf(dist(P, lamp) * -0.55) * lon + expf(dist(P, beacon) * -0.55) * bon)
    look = norm(P - eye)
    offy = absv(dot(look - words, m.node('ND_combine3_vector3', 'vector3', in1=0.0, in2=1.0, in3=0.0)) + 0.012)
    offx = mag((look - words) * m.node('ND_combine3_vector3', 'vector3', in1=1.0, in2=0.0, in3=1.0))
    behind_words = (1.0 - smooth(offy, 0.085, 0.13)) * (1.0 - smooth(offx, 0.36, 0.54))
    # Home: a shell of light runs out from the cup and lights every line it crosses.
    jb = (dist(P, beacon) - joy) / 0.22
    shell = expf(jb * jb * -1.0) * joyon
    L = L * (mix(0.42, 1.15, near) * loud + shell * 1.6) * (1.0 - behind_words)
    # Low ground is ember, high ground is bone, so "lower" reads without a legend.
    col = mixc((1.0, 0.34, 0.06), (0.93, 0.88, 0.80), smooth(H, 0.05, 1.1))
    q = (d - front) / 0.020
    crest = expf(q * q * -1.0)                       # the bright edge of the sweep
    behind = front - d
    trail = expf(maxf(behind, 0.0) * -4.5) * smooth(behind, 0.0, 0.05)
    # Whatever is down glows like coals, hottest where it was pinched, and wears rings where walls wear lines.
    def embers(down, h, away, drawn):
        slope = (absv(ddx(dot(P, down))) + absv(ddy(dot(P, down)))) / px     # 0 on ground; scanned normals cannot be trusted
        flat = (1.0 - smooth(slope, 0.05, 0.16)) * (1.0 - smooth(absv(h), 0.25, 0.60))
        glow = expf(maxf(h, 0.0) * -2.6) * mix(0.17, expf(away * -0.75) * 0.20 + 0.035, flat)
        gd = (absv(ddx(away)) + absv(ddy(away)) + 1e-6) / 0.4
        fr = absv(fract(away / 0.4 + 0.5) - 0.5)
        rings = (1.0 - smooth(fr, gd * 0.5, gd * 1.6)) * (1.0 - smooth(gd, 0.2, 0.5)) * expf(away * -0.35) * 0.75 * flat * mix(0.45, 1.0, loud)
        return (glow + rings) * drawn
    floor = mix(embers(old, ho, dist(P, org0), oldink), embers(new, hn, d, newink), swept) * (1.0 - behind_words * 0.9)
    s1, s2 = (d - 0.15) / 0.006, (d - 0.24) / 0.004
    stamp = (expf(s1 * s1 * -1.0) + expf(s2 * s2 * -1.0) * 0.55 + (1.0 - smooth(d, 0.02, 0.05))) * mark   # where the pinch landed
    # Slow rings spreading from the cup, so it can be found from anywhere in the room.
    b = dist(P, beacon)
    w = (fract(b / 0.30 - m.node('ND_time_float', 'float') * 0.45) - 0.5) / 0.07
    call = expf(w * w * -1.0) * expf(b * -2.4) * smooth(b, 0.07, 0.12) * bon
    a_line = clamp((L * (trail * 1.5 + 1.0) + (crest * 0.42 + trail * 0.10) * (1.0 - behind_words * 0.92) + floor + stamp + shell * 0.16 + call * 0.8) * ink)
    # The marble and the cup are lamps: near them the dusk lifts and the real room shows, warmed.
    n = norm(m.node('ND_crossproduct_vector3', 'vector3', in1=ddx(P), in2=ddy(P)))       # the true face, whatever the scan says
    def pool(at, reach, on):
        to = at - P
        r = mag(to) + 0.001
        facing = absv(dot(n, to / r)) * 0.7 + 0.3
        return facing * on / (1.0 + (r / reach) * (r / reach) * 2.0)
    light = clamp(pool(lamp, 0.95, lon) + pool(beacon, 0.75, bon))
    touch = smooth(dist(P, lamp), HERO * 0.95, HERO * 1.75) * 0.8 + 0.2      # a dark spot where glass meets wall
    dark = 1.0 - (1.0 - dusk * (1.0 - light * 0.9)) * touch
    warm = light * 0.20 * ink * touch
    under = 1.0 - (1.0 - dark) * (1.0 - warm)
    night = mixc((0.030, 0.014, 0.008), (0.006, 0.012, 0.022), smooth(H, 0.0, 1.6))   # low ground keeps some warmth
    base = mixc(night, (1.0, 0.50, 0.16), warm / (under + 0.001))
    rgb = mixc(base, col, a_line)
    return m.text(m.node('ND__unlit_surfaceshader', 'surface', color=rgb, opacity=clamp(maxf(a_line, under))))


def spill():
    """The tin's light where it lands on the room: five colours, three marbles each. Its own layer, because the packer
    drops any material of about 400 nodes without a word, and because it is only needed while the tin is out."""
    m = Mat('Spill', blend='ADD', depth_write=False)
    tin = [m.param(f'Tin{i}', 'vector3', (0, -50, 0)) for i in range(LAMPS)]
    on = m.param('On', 'float', 0.0)
    P = position(m)
    n = norm(m.node('ND_crossproduct_vector3', 'vector3', in1=ddx(P), in2=ddy(P)))       # the true face, whatever the scan says
    tints = ((1.0, 0.42, 0.07), (0.09, 0.32, 1.25), (1.2, 0.09, 0.05), (0.06, 0.80, 0.24), (0.42, 0.36, 0.27))
    hue, touch = None, None
    for c, tint in enumerate(tints):
        f = None
        for at in tin[c::5]:
            to = at - P
            r = mag(to) + 0.001
            q = r / 0.24
            one = clamp(1.0 / (1.0 + q * q) - 0.045) * (absv(dot(n, to / r)) * 0.75 + 0.25)
            rim = smooth(r, 0.062 * 0.97, 0.062 * 1.6)       # a dark spot where glass meets wall
            f = one if f is None else f + one
            touch = rim if touch is None else touch * rim
        k = m.node('ND_multiply_color3FA', 'color3', in1=tint, in2=f)
        hue = k if hue is None else hue + k
    return m.text(m.node('ND__unlit_surfaceshader', 'surface', color=hue * (touch * on), opacity=1.0))


def depth():
    """Draws nothing, but fills the depth buffer so only the nearest surface of the room gets tinted."""
    m = Mat('Depth')
    return m.text(m.node('ND__occlusion_surfaceshader', 'surface'))


def marble():
    """A glass marble with a twisted ribbon inside. The ribbon is found where the eye's ray passes the middle."""
    m = Mat('Marble')
    glass, ribbon = m.param('Glass', 'color3', (0.55, 0.16, 0.02)), m.param('Ribbon', 'color3', (1.0, 0.62, 0.16))
    r, glow = m.param('Radius', 'float', 0.03), m.param('Glow', 'float', 0.35)
    p = position(m, 'object') / r
    v = m.node('ND__viewdirection_vector3', 'vector3', space='object')
    v = norm(v)
    q = (p - v * dot(p, v)) * 0.92 + p * 0.10        # inside the glass, with a little of the surface
    x, y, z = (dot(q, m.node('ND_combine3_vector3', 'vector3', in1=a, in2=b, in3=c)) for a, b, c in ((1, 0, 0), (0, 1, 0), (0, 0, 1)))
    turn = y * 2.6
    c, sn = m.node('ND_cos_float', 'float', **{'in': turn}), sinf(turn)
    across, along = absv(x * c + z * sn), absv(z * c - x * sn)
    core = (1.0 - smooth(across, 0.10, 0.17)) * (1.0 - smooth(along, 0.58, 0.72))
    thread = (1.0 - smooth(absv(across - 0.27), 0.015, 0.045)) * (1.0 - smooth(along, 0.42, 0.55))
    rim = clamp(1.0 - absv(dot(p, v)))
    deep = mixc(glass, (0.02, 0.008, 0.004), rim * rim * 0.75)
    col = mixc(mixc(deep, (1.0, 0.95, 0.86), thread * 0.85), ribbon, core)
    lit = col * (glow * (core * 1.3 + thread + 0.45))
    return m.text(m.node('ND_UsdPreviewSurface_surfaceshader', 'surface', diffuseColor=col, emissiveColor=lit,
                         roughness=0.08, metallic=0.0, clearcoat=1.0, clearcoatRoughness=0.02))


def halo():
    """Soft light: brightest at the middle of the ball, nothing at its edge."""
    m = Mat('Halo', blend='ADD', depth_write=False)
    col, power = m.param('Tint', 'color3', (1.0, 0.55, 0.18)), m.param('Power', 'float', 0.5)
    f = clamp(dot(normal(m), norm(m.node('ND__viewdirection_vector3', 'vector3', space='world'))) * 1.0)
    f = absv(f)
    a = f * f * f * power
    return m.text(m.node('ND__unlit_surfaceshader', 'surface', color=col * a, opacity=a))


MATS = [contour, spill, depth, marble, halo]
HEAD = '#usda 1.0\n(\n    defaultPrim = "Root"\n    metersPerUnit = 1\n    upAxis = "Y"\n)\n\ndef Xform "Root"\n{\n'
if __name__ == '__main__':
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    parts = [f() for f in MATS]
    for f, t in zip(MATS, parts):
        assert t.count('def Shader') <= 366, f'{f.__name__} has {t.count("def Shader")} nodes: the packer would drop it silently'
    text = HEAD + '\n\n'.join(parts) + '\n}\n'
    open(OUT, 'w').write(text)
    print('wrote', os.path.normpath(OUT), text.count('def Shader'), 'nodes')
