"""Dresses the batter: a loose shirt and trousers cut from the figure's own clothing helper, simulated by Blender
through the whole stroke. Writes rest shapes and every simulated frame to $OUT/<garment>.npz."""
import os, sys, struct, time
import bpy, bmesh
import numpy as np
from scipy.spatial import cKDTree
sys.path.insert(0, os.path.dirname(__file__))
from body import A, Body, blend, norm

OUT, FPS = os.environ["OUT"], 240
LEVELS, QUALITY, SELF = int(os.environ.get("LEVELS", 2)), int(os.environ.get("QUALITY", 4)), os.environ.get("SELF", "1") == "1"
IN, SETTLE, START, END = 110, 50, -0.42, 0.62
B = Body(); H = B.head
TIMES = [None] * IN + [START] * SETTLE + list(np.arange(START, END + 1e-6, 1 / FPS)); N = len(TIMES)


def poses():
    first = B.at(START)[:2]
    for i, t in enumerate(TIMES):
        if t is not None: yield B.at(t)[:2]; continue
        u = i / (IN - 1); u = u * u * (3 - 2 * u); R, P = {}, {}
        for b in sorted(B.bones, key=depth):
            R[b] = blend(np.eye(3), first[0][b], u); p = B.parent[b]
            P[b] = H[b] * (1 - u) + first[1][b] * u if not p or b == "pelvis" else P[p] + R[p] @ (H[b] - H[p])
        yield R, P
depth = lambda b: 0 if not B.parent[b] else 1 + depth(B.parent[b])


def pc2(path, frames):
    with open(path, "wb") as f:
        f.write(struct.pack("<12siiffi", b"POINTCACHE2\0", 1, len(frames[0]), 0., 1., len(frames)))
        for v in frames: f.write(v.astype("<f4").tobytes())


def add(name, v, f):
    m = bpy.data.meshes.new(name); m.from_pydata(v.tolist(), [], f); o = bpy.data.objects.new(name, m); scene.collection.objects.link(o)
    return o

def cache(o, path):
    m = o.modifiers.new("move", "MESH_CACHE"); m.cache_format = "PC2"; m.filepath = path; m.frame_start = 1; m.interpolation = "NONE"; return m


def cut(name, levels, planes, ease):
    """A garment: the clothing helper, cut at `planes` (point, normal: what lies beyond goes), subdivided and let out by `ease`."""
    faces = [B.faces[i] for i in B.groups["helper-tights"]]; ids = sorted({i for f in faces for i in f}); at = {i: k for k, i in enumerate(ids)}
    m = bpy.data.meshes.new(name); m.from_pydata(B.rest[ids].tolist(), [], [[at[i] for i in f] for f in faces]); bm = bmesh.new(); bm.from_mesh(m)
    for p, n, near in planes:
        geo = [g for g in bm.verts[:] + bm.edges[:] + bm.faces[:] if near(np.array(g.co if isinstance(g, bmesh.types.BMVert) else sum((v.co for v in g.verts), g.verts[0].co * 0) / len(g.verts)))]
        bmesh.ops.bisect_plane(bm, geom=geo, plane_co=p, plane_no=n, clear_outer=True, dist=.004)
    # Keep the largest piece only.
    seen, best = set(), []
    for v in bm.verts:
        if v in seen: continue
        todo, part = [v], []; seen.add(v)
        while todo:
            x = todo.pop(); part.append(x)
            for e in x.link_edges:
                y = e.other_vert(x)
                if y not in seen: seen.add(y); todo.append(y)
        if len(part) > len(best): best = part
    bmesh.ops.delete(bm, geom=list(set(bm.verts) - set(best)), context="VERTS")
    bm.to_mesh(m); o = bpy.data.objects.new(name, m); scene.collection.objects.link(o)
    s = o.modifiers.new("s", "SUBSURF"); s.levels = levels; bpy.context.view_layer.objects.active = o; bpy.ops.object.modifier_apply(modifier="s")
    n = len(o.data.vertices); v = np.zeros(n * 3); o.data.vertices.foreach_get("co", v); v = v.reshape(-1, 3); no = np.zeros(n * 3); o.data.vertices.foreach_get("normal", no); no = no.reshape(-1, 3)
    v = v + no * np.array([ease(p) for p in v])[:, None]; f = [list(p.vertices) for p in o.data.polygons]; bpy.data.objects.remove(o)
    d, k = cKDTree(B.rest[ids]).query(v, 5); w = 1 / (d + .004) ** 2; w /= w.sum(1, keepdims=True); W = (B.w[np.array(ids)][k] * w[..., None]).sum(1)
    return v, f, W


def simulate(name, garment, pin, cloth, firm=None):
    v, f, W = garment; t0 = time.time(); pc2(f"{OUT}/{name}.pc2", [B.skin(p, v, W) for p in POSES]); o = add(name, v, f); cache(o, f"{OUT}/{name}.pc2")
    g = o.vertex_groups.new(name="pin")
    for i, p in enumerate(v):
        k = pin(p)
        if k > 0: g.add([i], k, "REPLACE")
    c = o.modifiers.new("cloth", "CLOTH"); s, k = c.settings, c.collision_settings; s.vertex_group_mass = "pin"; s.quality = QUALITY; s.pin_stiffness = 1
    for a, x in cloth.items(): setattr(s, a, x)
    if firm:
        # A sewn hem: stiffer than the cloth, and not let out, so it hangs as a ring instead of a frill.
        h = o.vertex_groups.new(name="firm")
        for i, p in enumerate(v):
            x = firm(p)
            if x > 0: h.add([i], x, "REPLACE")
        s.vertex_group_bending = s.vertex_group_shrink = "firm"; s.bending_stiffness_max = 14; s.shrink_max = 0
    k.collision_quality = 2; k.distance_min = .004; k.use_self_collision = SELF; k.self_distance_min = .003; k.self_friction = 5; c.point_cache.frame_start = 1; c.point_cache.frame_end = N
    out = np.zeros((N, len(v), 3), np.float32)
    for i in range(1, N + 1):
        scene.frame_set(i); e = o.evaluated_get(bpy.context.evaluated_depsgraph_get()).data; x = np.zeros(len(v) * 3, np.float32); e.vertices.foreach_get("co", x); out[i - 1] = x.reshape(-1, 3)
        if i % 20 == 0: print(name, len(v), i, N, round(time.time() - t0), flush=True)
    np.savez(f"{OUT}/{name}.npz", rest=v, faces=np.array(f), frames=out[IN + SETTLE:]); print(name, len(v), "points", N, "frames", round(time.time() - t0), "s", flush=True)


bpy.ops.wm.read_factory_settings(use_empty=True); scene = bpy.context.scene; scene.render.fps = FPS; scene.gravity = (0, -9.81, 0); scene.frame_end = N
POSES = list(poses())
# What the cloth lands on: the body without head, hands and feet, which it never meets and which cost the most to test.
far = sum(B.w[:13380, i] for i, b in enumerate(B.bones) if b.split("_")[0] in ("head", "hand", "index", "middle", "ring", "pinky", "thumb", "foot", "ball")) > .5
bf = [B.faces[i] for i in B.groups["body"] if not any(far[j] for j in B.faces[i])]; ids = sorted({i for f in bf for i in f}); at = {i: k for k, i in enumerate(ids)}
pc2(f"{OUT}/body-{sys.argv[1]}.pc2", [B.skin(p, B.rest[ids], B.w[ids]) for p in POSES]); skin = add("body", B.rest[ids], [[at[i] for i in f] for f in bf]); cache(skin, f"{OUT}/body-{sys.argv[1]}.pc2"); skin.modifiers.new("c", "COLLISION"); skin.collision.thickness_outer = .004; skin.collision.thickness_inner = .03; skin.collision.cloth_friction = 6

WAIST = H["pelvis"][1] + .06
GRIP = float(os.environ.get("GRIP", .6))  # how firmly a sleeve goes with its arm; without it an arm swung across the chest slips out
arm = {s: (H[f"upperarm_{s}"], H[f"lowerarm_{s}"]) for s in "lr"}
def along(s, p): a, b = arm[s]; return (p - a) @ norm(b - a) / np.linalg.norm(b - a)
reach = lambda p: max(along("l", p) if p[0] > .16 else -1, along("r", p) if p[0] < -.16 else -1)
if "shirt" in sys.argv:
    side = lambda s: (lambda p: (p[0] if s == "l" else -p[0]) > .16)
    sleeve = [(tuple(arm[s][0] + (arm[s][1] - arm[s][0]) * .90), tuple(norm(arm[s][1] - arm[s][0])), side(s)) for s in "lr"]
    g = cut("shirt", LEVELS, sleeve + [((0, WAIST - .07, 0), (0, -1, 0), lambda p: True), (tuple(H["neck_01"] + A(0, .035, .0)), tuple(norm(A(0, 1, .28))), lambda p: abs(p[0]) < .15)],
            lambda p: .012 + .014 * np.clip(reach(p) * 1.4, 0, 1) + .012 * np.exp(-((p[1] - WAIST - .17) / .10) ** 2))
    simulate("shirt", g, lambda p: float(p[1] < WAIST + .012) + .55 * float(p[1] > H["neck_01"][1] - .005 and abs(p[0]) < .1) + GRIP * float(np.clip((reach(p) - .15) / .5, 0, 1)), dict(mass=.22, air_damping=1.2, tension_stiffness=18, compression_stiffness=18, shear_stiffness=6, bending_stiffness=2.2, tension_damping=6, compression_damping=6, shear_damping=4, bending_damping=.5, shrink_min=-.035), firm=lambda p: float(np.clip((reach(p) - .35) / .35, 0, 1)))
if "trousers" in sys.argv:
    g = cut("trousers", LEVELS, [((0, WAIST + .045, 0), (0, 1, 0), lambda p: True), ((0, .13, 0), (0, -1, 0), lambda p: True)], lambda p: .019 + .013 * np.clip((WAIST - .1 - p[1]) / .25, 0, 1) + .005 * np.clip((p[1] - WAIST + .05) / .05, 0, 1))
    simulate("trousers", g, lambda p: float(p[1] > WAIST - .01) + float(p[1] < .36), dict(mass=.3, air_damping=1.2, tension_stiffness=22, compression_stiffness=22, shear_stiffness=8, bending_stiffness=.5, tension_damping=6, compression_damping=6, shear_damping=4, bending_damping=.5, shrink_min=-.05))
