#!/usr/bin/env python3
"""Real homes for the game to be tested in.

They come from ARKitScenes (Apple, 2021): homes scanned with an iPad by people who had nothing to do with this game.
Its LICENSE file grants use for non-commercial purposes only. The scans are used for testing and nothing else: none is in the app, the repo
or the video, and they are fetched into a temporary folder.

Which homes: one scan, the first, of each home (visit_id) in the set's own validation list, in the list's order.
Homes 1 to 10 were used on 2026-12-31 to find out why real rooms gave so few puzzles, and the search was changed on them.
Homes 11 to 20 were the first test, the same evening: 5 gave nothing to play, 2 only one-turn puzzles, 3 longer ones, 25 of 25 solved.
The game was changed again after that (commit after f225535), so they are spent too.
Homes 21 to 30 were the test after that, for four runs on the same evening. The last one failed (game/measure.py says how), and what
went wrong in them was looked at, so they are spent as well. Homes 31 to 40 were played by a tester.
Homes 41 to 50 are the test now. They were fixed here, and committed, before the game was ever run in them. None is left out.

What is done to a scan: the floor is put at height 0, the player stands on the clearest patch of floor and faces the
longest way along the walls, and the mesh is thinned to about 30,000 triangles, near what a headset gives.

    uv run --with numpy --with scipy --with fast-simplification game/rooms.py OUTDIR test|spent|tuned      (game/measure.py calls it)"""
import csv, io, os, struct, subprocess, sys, tempfile
from concurrent.futures import ThreadPoolExecutor
import numpy as np, fast_simplification
from scipy import ndimage

HOMES = {'tuned': (0, 10), 'spent': (10, 30), 'test': (40, 50)}
LIST = 'https://github.com/apple/ARKitScenes/raw/main/threedod/3dod_train_val_splits.csv'
MESH = 'https://docs-assets.developer.apple.com/ml-research/datasets/arkitscenes/v1/raw/Validation/{0}/{0}_3dod_mesh.ply'
TRIANGLES = 30000
CELL = 0.05


def get(url):
    """Fetch, and pick up where it stopped when a connection goes quiet."""
    with tempfile.NamedTemporaryFile() as f:
        for _ in range(12):
            if subprocess.run(['curl', '-sSfL', '-C', '-', '--connect-timeout', '8', '--speed-limit', '150000', '--speed-time', '6', '-o', f.name, url], stderr=subprocess.DEVNULL).returncode == 0: return open(f.name, 'rb').read()
        raise SystemExit('could not fetch ' + url)


def homes(which):
    seen, out = set(), []
    for r in csv.DictReader(io.StringIO(get(LIST).decode())):
        if r['fold'] == 'Validation' and r['visit_id'] not in seen:
            seen.add(r['visit_id']); out.append(r['video_id'])
    return out[slice(*HOMES[which])]


def ply(b):
    """Corners and triangles of a binary PLY, whatever else it carries."""
    head, body = b.split(b'end_header\n', 1); kinds = {'float': '<f4', 'uchar': 'u1', 'int': '<i4', 'uint': '<u4', 'double': '<f8', 'short': '<i2', 'ushort': '<u2'}
    nv = nf = 0; fields = []; at = None
    for l in head.decode().splitlines():
        w = l.split()
        if w[0] == 'format': assert w[1] == 'binary_little_endian', w
        elif w[0] == 'element': at = w[1]; nv, nf = (int(w[2]), nf) if at == 'vertex' else (nv, int(w[2]) if at == 'face' else nf)
        elif w[0] == 'property' and at == 'vertex': fields.append((w[2], kinds[w[1]]))
    v = np.frombuffer(body, np.dtype(fields), nv); f = np.frombuffer(body, np.dtype([('n', 'u1'), ('i', '<i4', 3)]), nf, nv * v.itemsize)
    assert (f['n'] == 3).all()
    return np.stack([v['x'], v['y'], v['z']], 1).astype('f8'), f['i'].astype('i4')


def faces(v, f):
    n = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]]); a = np.linalg.norm(n, axis=1); ok = a > 1e-10
    return f[ok], n[ok] / a[ok, None], a[ok] / 2


def place(v, f):
    """The scan has z up. Turn it to the game's frame: y up, floor at 0, the player at the middle, looking along -z."""
    v = np.stack([v[:, 0], v[:, 2], -v[:, 1]], 1); f, n, a = faces(v, f); mid = v[f].mean(1)
    up = np.abs(n[:, 1]) > .95; low = np.percentile(v[:, 1], 1)
    near = up & (mid[:, 1] < low + .6); bins = np.arange(low - .1, low + .62, .02)
    v[:, 1] -= bins[np.histogram(mid[near, 1], bins, weights=a[near])[0].argmax()] + .01; mid = v[f].mean(1)
    # Walls: the angle, out of a quarter turn, that most standing surface agrees on.
    wall = np.abs(n[:, 1]) < .2; ang = np.degrees(np.arctan2(n[wall, 0], n[wall, 2])) % 90
    h = np.histogram(ang, 90, (0, 90), weights=a[wall])[0]; h = np.convolve(np.r_[h[-2:], h, h[:2]], np.ones(5), 'valid'); t = np.radians(h.argmax() + .5)
    c, s = np.cos(-t), np.sin(-t); v = v @ np.array([[c, 0, -s], [0, 1, 0], [s, 0, c]]); mid = v[f].mean(1)
    # Where a person can stand: floor, with nothing between shin and head height.
    lo = v[:, [0, 2]].min(0) - .2; size = np.ceil((v[:, [0, 2]].max(0) + .2 - lo) / CELL).astype(int)
    def grid(m): g = np.zeros(size, bool); i = ((mid[m][:, [0, 2]] - lo) / CELL).astype(int); g[i[:, 0], i[:, 1]] = True; return g
    floor = ndimage.binary_closing(grid(up & (np.abs(mid[:, 1]) < .06)), iterations=2); things = grid((mid[:, 1] > .15) & (mid[:, 1] < 1.9))
    clear = ndimage.distance_transform_edt(floor & ~things); i, j = np.unravel_index(clear.argmax(), clear.shape)
    # Face the longest open way along the walls, at chest height.
    chest = grid((mid[:, 1] > .9) & (mid[:, 1] < 1.7)); best = (-1, 0)
    for k, (dx, dz) in enumerate(((0, -1), (1, 0), (0, 1), (-1, 0))):
        x, z, far = i, j, 0
        while 0 <= x < size[0] and 0 <= z < size[1] and not chest[x, z]: x += dx; z += dz; far += 1
        if 0 <= x < size[0] and 0 <= z < size[1]: best = max(best, (far, k), key=lambda q: q[0])
    v[:, 0] -= lo[0] + (i + .5) * CELL; v[:, 2] -= lo[1] + (j + .5) * CELL
    for _ in range(best[1]): v = np.stack([v[:, 2], v[:, 1], -v[:, 0]], 1)    # a quarter turn brings +x to -z
    return v, f, clear.max() * CELL, best[0] * CELL


def write(path, v, f):
    """Pieces two metres square, like a headset's scan comes in parts. Big-endian, read by Room.swap."""
    f, n, a = faces(v, f); vn = np.zeros_like(v)
    for k in range(3): np.add.at(vn, f[:, k], n * a[:, None])
    vn /= np.maximum(np.linalg.norm(vn, axis=1), 1e-9)[:, None]
    key = np.floor(v[f].mean(1)[:, [0, 2]] / 2).astype(int); _, part = np.unique(key, axis=0, return_inverse=True); part = part.ravel()
    with open(path, 'wb') as o:
        o.write(struct.pack('>i', part.max() + 1))
        for p in range(part.max() + 1):
            use, idx = np.unique(f[part == p], return_inverse=True); q = v[use]; lo, hi = q.min(0), q.max(0)
            for block, kind in ((q, '>f4'), (idx.reshape(-1, 1), '>i4'), (vn[use], '>f4'), (np.stack([(lo + hi) / 2, (hi - lo) / 2 + .01]), '>f4')):
                o.write(struct.pack('>i', len(block))); o.write(block.astype(kind).tobytes())
    return part.max() + 1


def one(vid, out):
    if os.path.exists(os.path.join(out, vid + '.room')): return vid + ' is here already'
    v, f = ply(get(MESH.format(vid))); was = len(f)
    v, f, clear, view = place(v, f)
    v, f = fast_simplification.simplify(v.astype('f4'), f.astype('i4'), target_count=min(TRIANGLES, len(f))); parts = write(os.path.join(out, vid + '.room'), v.astype('f8'), f)
    return f'{vid} {was} triangles to {len(f)} in {parts} pieces, {clear:.1f} m clear around the player, {view:.1f} m ahead, ceiling side reaches {np.percentile(v[:, 1], 99.5):.1f} m'


if __name__ == '__main__':
    out = sys.argv[1]; os.makedirs(out, exist_ok=True)
    with ThreadPoolExecutor(5) as pool:
        for line in pool.map(lambda h: one(h, out), homes(sys.argv[2])): print(line, flush=True)
