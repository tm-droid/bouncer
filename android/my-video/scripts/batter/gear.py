"""What he wears over the clothes, each piece shaped round the figure's own bones at rest: helmet and grille, gloves
closed on the handle, pads, shoes. A piece is (points, quads or triangles, colour per point, finish) and moves with one bone."""
import numpy as np
from body import A, frame, norm

WHITE, OFF, GOLD, NAVY, STEEL, DARK = (.74, .73, .70), (.60, .58, .54), (.80, .47, .07), (.012, .014, .022), (.42, .43, .46), (.02, .02, .024)
LEATHER, SHELL, METAL, CLOTH = 0, 1, 2, 3


class Kit:
    def __init__(self): self.parts = {}
    def add(self, bone, v, f, colour, finish):
        v = np.asarray(v, float); c = np.asarray(colour, float); c = np.tile(c, (len(v), 1)) if c.ndim == 1 else c
        self.parts.setdefault((bone, finish), []).append((v, np.asarray(f), c))
    def merged(self):
        for (bone, finish), l in self.parts.items():
            n = np.cumsum([0] + [len(p[0]) for p in l]); yield bone, finish, np.vstack([p[0] for p in l]), np.vstack([p[1] + k for p, k in zip(l, n)]), np.vstack([p[2] for p in l])


def grid(fn, nu, nv, wrap=False):
    """A surface from fn(u, v) over the unit square."""
    U, V = np.meshgrid(np.linspace(0, 1, nu, endpoint=not wrap), np.linspace(0, 1, nv), indexing="ij"); p = fn(U.ravel(), V.ravel()); f = []
    for i in range(nu - (0 if wrap else 1)):
        a = np.arange(nv - 1) + i * nv; b = np.arange(nv - 1) + ((i + 1) % nu) * nv; f.append(np.column_stack([a, b, b + 1, a + 1]))
    return p, np.vstack(f)


def cushion(size, power=.42, n=18):
    """A padded block: a box gone soft, fuller in the middle. `size` is half extents."""
    def fn(u, v):
        a, b = u * 2 * np.pi, (v - .5) * np.pi * .9999; s = lambda x, p: np.sign(x) * np.abs(x) ** p
        return np.column_stack([s(np.cos(b), power) * s(np.cos(a), power), s(np.sin(b), power), s(np.cos(b), power) * s(np.sin(a), power)]) * size
    return grid(fn, n * 2, n, True)


def tube(points, r, n=10, closed=False):
    """A bar bent through `points`; r may vary along it."""
    p = np.asarray(points, float); r = np.broadcast_to(r, len(p)); d = np.gradient(p, axis=0); d /= np.linalg.norm(d, axis=1, keepdims=True); s = np.cross(d, A(0, 1, .02)); bad = np.linalg.norm(s, axis=1) < .2; s[bad] = np.cross(d[bad], A(1, 0, 0)); s /= np.linalg.norm(s, axis=1, keepdims=True); q = np.cross(d, s)
    a = np.arange(n) / n * 2 * np.pi; v = (p[:, None] + (s[:, None] * np.cos(a)[None, :, None] + q[:, None] * np.sin(a)[None, :, None]) * r[:, None, None]).reshape(-1, 3); f = []
    for i in range(len(p) - 1):
        for j in range(n): f.append((i*n+j, i*n+(j+1) % n, (i+1)*n+(j+1) % n, (i+1)*n+j))
    return v, np.array(f)


def helmet(kit, B):
    skin = B.rest[:13380]; hd = skin[skin[:, 1] > B.head["head"][1] + .02]; top = hd[:, 1].max(); band = hd[(hd[:, 1] > top - .11)]
    half = (np.ptp(band[:, 0]) / 2, np.ptp(band[:, 2]) / 2); mid = A(0, top - .100, (band[:, 2].max() + band[:, 2].min()) / 2); rx, rz, ry = half[0] + .016, half[1] + .017, .100 + .017
    eyes = B.rest[B.vg["helper-l-eye"]].mean(0); brow = eyes[1] + .034 - mid[1]
    # The rim: over the brow in front, down past the ears, and to the nape behind.
    rim = lambda a: np.interp(np.abs((a + np.pi) % (2 * np.pi) - np.pi), [0, .75, 1.12, 1.35, 2.0, 2.35, np.pi], [brow, brow - .004, brow - .030, -.082, -.088, -.074, -.070])
    def shell(grow):
        def fn(u, v):
            a = u * 2 * np.pi; low = rim(a); y = low + (ry + grow - low) * np.sin(v * np.pi / 2); up = np.clip(y, 0, None) / (ry + grow); k = np.sqrt(np.clip(1 - up ** 2.25, 0, 1)); tuck = 1 - .10 * np.clip(-y / .09, 0, 1) ** 1.5
            ridge = 1 + .012 * np.exp(-((np.abs(np.sin(a)) * k - .42) / .05) ** 2) * (up > .25)
            return mid + np.column_stack([np.sin(a) * (rx + grow) * k * tuck * ridge, y, np.cos(a) * (rz + grow) * k * tuck * ridge])
        return grid(fn, 128, 48, True)
    v, f = shell(0); kit.add("head", v, f, NAVY, SHELL); v, f = shell(-.006); kit.add("head", v, f[:, ::-1], DARK, CLOTH)
    ring = lambda a, g=0: mid + np.column_stack([np.sin(a) * (rx + g) * (1 - .10 * np.clip(-rim(a) / .09, 0, 1) ** 1.5), rim(a), np.cos(a) * (rz + g) * (1 - .10 * np.clip(-rim(a) / .09, 0, 1) ** 1.5)])
    a = np.linspace(0, 2 * np.pi, 200); v, f = tube(ring(a, -.002), .0042); kit.add("head", v, f, DARK, CLOTH)
    # The peak: long over the nose, gone by the temples, a little dropped and curved.
    def peak(under):
        def fn(u, v):
            a = (u - .5) * 2.1; out = .062 * np.clip(1 - (np.abs(a) / 1.05) ** 2.6, 0, 1) ** .6 * v; p = ring(a, .001); d = np.column_stack([np.sin(a) * .55, -.16 - .25 * v, np.cos(a)]); d /= np.linalg.norm(d, axis=1, keepdims=True)
            return p + d * out[:, None] + A(0, .006, 0) - under * A(0, .0045, 0)
        return grid(fn, 64, 14)
    for s in (0, 1): v, f = peak(s); kit.add("head", v, f[:, ::-1] if s else f, NAVY if not s else DARK, SHELL if not s else CLOTH)
    a = (np.linspace(0, 1, 64) - .5) * 2.1; v, _ = peak(.5); edge = v.reshape(64, 14, 3)[:, -1]; v, f = tube(edge, .0030); kit.add("head", v, f, NAVY, SHELL)
    # The grille: steel bars from ear to ear, standing off the face, joined by two uprights.
    def bar(y, reach, wide, sag=0.): a = np.linspace(-1.36, 1.36, 60); return np.column_stack([np.sin(a) * wide, mid[1] + y - sag * np.cos(a) ** 2, mid[2] + .004 + np.cos(a) ** .78 * reach])
    rows = [(brow - .026, rz + .040, rx + .004, .004), (brow - .062, rz + .046, rx + .004, .008), (brow - .084, rz + .044, rx + .002, .010), (brow - .106, rz + .038, rx - .002, .012), (brow - .127, rz + .026, rx - .008, .014)]
    bars = [bar(*r) for r in rows]
    for b in bars: v, f = tube(b, .0023); kit.add("head", v, f, STEEL, METAL)
    for i in (19, 40): v, f = tube(np.array([b[i] for b in bars[1:]]), .0020); kit.add("head", v, f, STEEL, METAL)
    for i in (2, 57): v, f = tube(np.array([b[i] for b in bars]), .0032); kit.add("head", v, f, STEEL, METAL)
    # The badge, set into the front, and a strap to the chin.
    c = mid + A(0, .066, 0); y = .066 / ry; z = rz * np.sqrt(1 - y ** 2.25); n = norm(A(0, .75, 1.0)); fr = frame(n, A(0, 1, 0)); a = np.arange(40) / 40 * 2 * np.pi
    disc = np.vstack([c + A(0, 0, z) + n * .0045, c + A(0, 0, z) + n * .0035 + (np.outer(np.cos(a), fr[:, 1]) + np.outer(np.sin(a), fr[:, 2])) * .0165]); kit.add("head", disc, [(0, i + 1, (i + 1) % 40 + 1, (i + 1) % 40 + 1) for i in range(40)], GOLD, SHELL)
    chin = skin[np.argmin(np.where((skin[:, 2] > mid[2]) & (skin[:, 1] > B.head["head"][1] - .01) & (np.abs(skin[:, 0]) < .012), skin[:, 1], 9))]
    a = np.linspace(-1, 1, 40); strap = np.column_stack([a * (half[0] - .004), chin[1] - .004 + (np.abs(a) ** 2.4) * (mid[1] - .07 - chin[1]), chin[2] - .012 - np.abs(a) ** 1.4 * (chin[2] - mid[2] - .01)]); v, f = tube(strap, .0036); kit.add("head", v, f, DARK, CLOTH)


def glove(kit, B, s):
    """Rolls of padding along the back of each closed finger, blocks over the knuckles, a leather hand and a cuff."""
    R = {b: np.eye(3) for b in B.bones}; P = dict(B.head); put = lambda b: P[B.parent[b]] + R[B.parent[b]] @ (B.head[b] - B.head[B.parent[b]]); B.fist(s, R, P, put)
    hf = B.hand[s]; palm = B.palm(s, hf); back = -palm; bone = f"hand_{s}"; wrist = B.head[bone]
    def block(centre, along, out, size, colour, power=.42): v, f = cushion(np.array(size), power); m = np.column_stack([np.cross(along, out), along, out]); kit.add(bone, centre + v @ m.T, f, colour, LEATHER)
    ends = {}
    for k, (fin, r) in enumerate((("index", .0132), ("middle", .0138), ("ring", .0134), ("pinky", .0122))):
        for i in (1, 2, 3):
            b = f"{fin}_0{i}_{s}"; a0 = P[b]; a1 = a0 + R[b] @ (B.tail[b] - B.head[b]); d = norm(a1 - a0); L = np.linalg.norm(a1 - a0); n = R[b] @ back; n = norm(n - d * (n @ d)); ends[fin, i] = (a0, a1, d, n)
            block((a0 + a1) / 2 + n * .0015, d, n, (r - .0002, L / 2 + .008, r - .001), OFF, .7)
            rolls = 2 if i < 3 else 1
            for j in range(rolls): q = (j + .5) / rolls; block(a0 + d * L * q + n * (r + .0045), d, n, (r + .0014, L / rolls / 2 + (.0012 if rolls == 2 else .005), .0080), WHITE if not (fin in ("index", "middle") and i == 1 and j == 1) else GOLD)
    for i in (1, 2, 3):
        b = f"thumb_0{i}_{s}"; a0 = P[b]; a1 = a0 + R[b] @ (B.tail[b] - B.head[b]); d = norm(a1 - a0); L = np.linalg.norm(a1 - a0); n = norm(back * .55 + hf[:, 0] * .85); n = norm(n - d * (n @ d)); block((a0 + a1) / 2, d, n, (.0145, L / 2 + .007, .0135), OFF, .7)
        if i > 1: block((a0 + a1) / 2 + n * .0165, d, n, (.0142, L / 2 + .002, .0085), WHITE)
    # The hand itself, then two rows of blocks over its back.
    kn = [B.head[f"{f}_01_{s}"] for f in ("index", "middle", "ring", "pinky")]; centre = (sum(kn) / 4 + wrist) / 2; L = np.linalg.norm(kn[1] - wrist)
    block(centre + palm * .002 + hf[:, 1] * .004, hf[:, 1], back, (.0455, L / 2 + .012, .0195), OFF, .6)
    for c, k in enumerate(kn):
        d = norm(k - wrist); side = k - wrist - hf[:, 1] * ((k - wrist) @ hf[:, 1])
        for j, q in enumerate((.88, .58)): block(wrist + hf[:, 1] * L * q + side * (.35 + .65 * q) + back * (.0225 - .0015 * abs(c - 1.2)), hf[:, 1], back, (.0121, L * .150, .0085), WHITE)
    # Cuff: a wide elastic band with a tab.
    fore = norm(wrist - B.head[f"lowerarm_{s}"]); e = frame(fore, back)
    def cuff(u, v): a = u * 2 * np.pi; r = 1 + .05 * np.sin(v * np.pi) + .02 * np.sin(v * 40); return wrist + np.outer((v - .72) * .072, fore) + (np.outer(np.cos(a) * .0285, e[:, 1]) + np.outer(np.sin(a) * .0365, e[:, 2])) * r[:, None]
    v, f = grid(cuff, 48, 24, True); kit.add(bone, v, f, WHITE, CLOTH); block(wrist - fore * .016 + back * .031, fore, back, (.021, .017, .0045), GOLD, .3)


def shoe(B, s):
    """The foot, filled out and squared off underneath: points, faces, colour and how far each follows which bone."""
    import bpy
    keep = B.rest[:13380, 1] < B.head[f"foot_{s}"][1] + .035; side = (B.rest[:13380, 0] > 0) == (s == "l"); ids = np.nonzero(keep & side)[0]; at = {i: k for k, i in enumerate(ids)}
    v = B.rest[ids].copy(); f = [[at[i] for i in B.faces[q]] for q in B.groups["body"] if all(i in at for i in B.faces[q])]
    c = v.mean(0); v[:, 0] = c[0] + (v[:, 0] - c[0]) * 1.08; v[:, 2] = c[2] + (v[:, 2] - c[2]) * 1.045
    m = bpy.data.meshes.new("shoe"); m.from_pydata(v.tolist(), [], f); o = bpy.data.objects.new("shoe", m); bpy.context.scene.collection.objects.link(o)
    for kind, kw in (("SOLIDIFY", dict(thickness=.0085, offset=1)), ("REMESH", dict(mode="VOXEL", voxel_size=.0042)), ("SMOOTH", dict(factor=.6, iterations=14)), ("REMESH", dict(mode="VOXEL", voxel_size=.0052)), ("SMOOTH", dict(factor=.5, iterations=5))):
        x = o.modifiers.new(kind, kind); [setattr(x, k, w) for k, w in kw.items()]
    e = o.evaluated_get(bpy.context.evaluated_depsgraph_get()).data; p = np.zeros(len(e.vertices) * 3); e.vertices.foreach_get("co", p); p = p.reshape(-1, 3); f = np.array([list(q.vertices) for q in e.polygons]); bpy.data.objects.remove(o)
    p[:, 1] = np.maximum(p[:, 1], -.014); low = p[:, 1] < .014; mid = p[:, [0, 2]].mean(0); p[low, 0] = mid[0] + (p[low, 0] - mid[0]) * 1.045; p[low, 2] = mid[1] + (p[low, 2] - mid[1]) * 1.02
    y = p[:, 1]; z = (p[:, 2] - p[:, 2].min()) / np.ptp(p[:, 2]); col = np.tile(np.array(WHITE), (len(p), 1)); col[y < .014] = OFF; col[np.abs(y - .016) < .003] = DARK
    outer = np.abs(p[:, 0] - mid[0]) > .022
    for q in (.36, .43, .50): col[outer & (np.abs(z - q - (y - .03) * 2.4) < .017) & (y > .022) & (y < .062)] = GOLD
    laces = (np.abs(p[:, 0] - mid[0]) < .020) & (z > .42) & (z < .72) & (y > .05); p[laces, 1] += .0022 * np.sign(np.sin(z[laces] * 95)); col[laces & (np.sin(z * 95) < 0)] = OFF
    w = np.zeros((len(p), len(B.bones))); u = np.clip((p[:, 2] - B.head[f"ball_{s}"][2] + .018) / .036, 0, 1); w[:, B.bones.index(f"foot_{s}")] = 1 - u; w[:, B.bones.index(f"ball_{s}")] = u
    return p, f, col, w


def pad(kit, B, s):
    """One moulded shield round the shin: seven canes, three knee rolls, a top flap, wings, and straps behind."""
    knee, ankle = B.head[f"calf_{s}"], B.head[f"foot_{s}"]; up = norm(knee - ankle); e = np.column_stack([norm(np.cross(up, A(0, 0, 1))), up, norm(A(0, 0, 1) - up * up[2])]); L = np.linalg.norm(knee - ankle); bone = f"calf_{s}"
    H = L + .20; lo = -.035
    def rib(a, n, wide): x = (a / wide * .5 + .5) * n; q = np.abs((x % 1) - .5) * 2; return (1 - q ** 3.2) ** .6
    def face(thick):
        def fn(u, v):
            wide = 1.62; a = (u - .5) * 2 * wide; y = lo + v * H; q = y / L; knee_ = (q > .86) & (q < 1.20)
            r = np.interp(q, [-.1, .1, .45, .75, 1.0, 1.2, 1.42], [.066, .067, .080, .083, .088, .090, .084])
            canes = .0145 * rib(np.clip(a, -.92, .92), 7, .92); roll = .021 * rib((q - 1.03) * 1., 3, .17); wing = .008 * rib(np.abs(a) - 1.27, 1, .34)
            front = np.where(np.abs(a) < .92, np.where(q < .86, canes, np.where(knee_, roll * np.clip((1.25 - np.abs(a)) * 3.0, .25, 1), .012 * rib(np.clip(a, -.92, .92), 1, .92))), np.where(knee_ & (np.abs(a) < 1.2), roll * np.clip((1.25 - np.abs(a)) * 3, .25, 1), wing))
            edge = np.clip(np.minimum(np.minimum(u, 1 - u) * 26, np.minimum(v, 1 - v) * 34), 0, 1) ** .5; r = r + (front + .010) * edge * thick
            lean = np.interp(q, [0, .9, 1.42], [0, 0, .030]); bow = .010 * np.sin(np.clip(q, 0, 1) * np.pi)
            return ankle + np.outer(np.sin(a) * r * .94, e[:, 0]) + np.outer(y, e[:, 1]) + np.outer(np.cos(a) * r + lean + bow + .004, e[:, 2])
        return fn
    v, f = grid(face(1), 170, 190); kit.add(bone, v, f, WHITE, LEATHER); v, f = grid(face(-.35), 60, 60); kit.add(bone, v, f[:, ::-1], OFF, CLOTH)
    calf = [(.20, .060), (.46, .068), (.72, .066)]
    for q, r in calf:
        a = np.linspace(1.45, 2 * np.pi - 1.45, 50)
        def band(u, v): a = 1.45 + u * (2 * np.pi - 2.9); return ankle + np.outer(np.sin(a) * (r + .012), e[:, 0]) + np.outer(q * L + (v - .5) * .034, e[:, 1]) + np.outer(np.cos(a) * (r + .012), e[:, 2])
        v, f = grid(band, 50, 6); kit.add(bone, v, f, GOLD, CLOTH)


def make(B):
    kit = Kit(); helmet(kit, B)
    for s in "lr": glove(kit, B, s); pad(kit, B, s)
    return kit
