import * as THREE from "three"
import { CITIES, DOTS, type CityId } from "@/geo-data"
import type { Req, Trip } from "@/data"

/*
 * 3D route map: the landing page's dot-matrix Europe laid flat and tilted, the
 * carrier's trips as lifted arcs (one hop per stop) with dashes flowing in the
 * driving direction, and open requests as pins standing on their pickup city.
 * Plain three.js, no post-processing: everything glows by additive blending.
 */

const S = 1 / 50
export const toWorld = (x: number, y: number) => new THREE.Vector3((x - 300) * S, 0, (y - 210) * S)
const cityW = (id: CityId) => toWorld(CITIES[id].xy[0], CITIES[id].xy[1])

const SIGNAL = new THREE.Color("#5b8ef6")
const WHITE = new THREE.Color("#ffffff")

const easeOut = (t: number) => 1 - Math.pow(1 - Math.min(1, Math.max(0, t)), 3)
const easeBack = (t: number) => {
  const c1 = 1.70158
  const c3 = c1 + 1
  const x = Math.min(1, Math.max(0, t))
  return 1 + c3 * Math.pow(x - 1, 3) + c1 * Math.pow(x - 1, 2)
}
const lerp = (a: number, b: number, k: number) => a + (b - a) * k

// Label side per city, so neighbouring names don't sit on each other
const LABEL_SIDE: Partial<Record<CityId, "l" | "r" | "b" | "t">> = {
  rotterdam: "l",
  amsterdam: "l",
  brussels: "l",
  dusseldorf: "r",
  hamburg: "r",
  frankfurt: "l",
  stuttgart: "l",
  munich: "t",
  vienna: "r",
  salzburg: "l",
  milan: "l",
  zagreb: "l",
  belgrade: "r",
  budapest: "r",
  sofia: "b",
  plovdiv: "r",
  varna: "t",
  burgas: "b",
  ruse: "t",
  lyon: "l",
}

const tubeVert = /* glsl */ `
  varying vec2 vUv;
  varying vec3 vN;
  varying vec3 vV;
  void main() {
    vUv = uv;
    vec4 mv = modelViewMatrix * vec4(position, 1.0);
    vN = normalize(normalMatrix * normal);
    vV = normalize(-mv.xyz);
    gl_Position = projectionMatrix * mv;
  }
`

const tubeFrag = /* glsl */ `
  uniform float uTime;
  uniform float uDraw;
  uniform float uDim;
  uniform float uEmph;
  uniform float uLen;
  uniform float uGlow;
  uniform float uFlow;
  uniform float uHead;     // >= 0: a truck sits here (in transit); < 0: travelling pulse
  uniform float uSeed;
  uniform float uOpacity;
  uniform vec3 uColor;
  varying vec2 vUv;
  varying vec3 vN;
  varying vec3 vV;
  void main() {
    float u = vUv.x;
    if (u > uDraw) discard;
    float s = u * uLen;
    float dash = step(fract(s * 4.2 - uTime * uFlow), 0.42);
    float pulse;
    float base = 0.26;
    if (uHead >= 0.0) {
      // in transit: driven part solid, the rest dashed and fainter
      float driven = step(u, uHead);
      base = mix(0.12, 0.55, driven);
      dash *= (1.0 - driven);
      pulse = exp(-pow((u - uHead) * uLen * 3.0, 2.0));
    } else {
      float p = fract(uTime * 0.11 + uSeed);
      pulse = exp(-pow((u - p) * uLen * 2.4, 2.0));
    }
    float edge = smoothstep(0.035, 0.0, abs(u - uDraw)) * (1.0 - step(0.999, uDraw));
    float a = base + 0.42 * dash + 1.1 * pulse + 1.4 * edge;
    a *= mix(1.0, 0.16, uDim) * (1.0 + 0.9 * uEmph) * uOpacity;
    if (uGlow > 0.5) {
      float rim = pow(abs(dot(vN, vV)), 2.0);
      a *= 0.2 * rim;
    }
    vec3 col = uColor * (1.0 + 0.5 * pulse + 0.35 * uEmph);
    gl_FragColor = vec4(col, a);
  }
`

const dotVert = /* glsl */ `
  attribute float aHi;
  attribute float aSeed;
  uniform float uTime;
  uniform float uIntro;
  uniform float uScale;
  uniform vec3 uPointer;
  uniform float uPointerOn;
  varying float vHi;
  varying float vA;
  void main() {
    vec3 p = position;
    float sweep = (p.x + 6.0) / 12.0;
    float t = clamp((uIntro * 1.45 - sweep * 0.9 - aSeed * 0.12) / 0.4, 0.0, 1.0);
    float e = 1.0 - pow(1.0 - t, 3.0);
    p.y -= (1.0 - e) * 0.5;
    float pd = distance(p.xz, uPointer.xz);
    float lift = uPointerOn * smoothstep(1.1, 0.0, pd);
    p.y += lift * 0.16 * (0.6 + 0.4 * sin(uTime * 3.0 + aSeed * 20.0));
    vec4 mv = modelViewMatrix * vec4(p, 1.0);
    gl_Position = projectionMatrix * mv;
    gl_PointSize = (0.062 + aHi * 0.008) * uScale * (1.0 + lift * 0.7) / -mv.z;
    vHi = aHi;
    vA = e * (0.86 + 0.14 * sin(uTime * 1.3 + aSeed * 50.0)) + lift * 0.9;
  }
`

const dotFrag = /* glsl */ `
  uniform vec3 uBase;
  uniform vec3 uHiColor;
  uniform float uDim;
  varying float vHi;
  varying float vA;
  void main() {
    float r = length(gl_PointCoord - 0.5);
    float a = smoothstep(0.5, 0.32, r);
    vec3 col = mix(uBase, uHiColor, vHi);
    float alpha = mix(0.17, 0.78, vHi) * mix(1.0, 0.7, uDim);
    gl_FragColor = vec4(col, a * alpha * vA);
  }
`

function glowTexture() {
  const c = document.createElement("canvas")
  c.width = c.height = 64
  const g = c.getContext("2d")!
  const grd = g.createRadialGradient(32, 32, 0, 32, 32, 32)
  grd.addColorStop(0, "rgba(255,255,255,1)")
  grd.addColorStop(0.18, "rgba(190,210,255,0.9)")
  grd.addColorStop(0.45, "rgba(91,142,246,0.35)")
  grd.addColorStop(1, "rgba(91,142,246,0)")
  g.fillStyle = grd
  g.fillRect(0, 0, 64, 64)
  const tex = new THREE.CanvasTexture(c)
  tex.colorSpace = THREE.SRGBColorSpace
  return tex
}

function arcPath(stops: CityId[], lift = 0.3) {
  const path = new THREE.CurvePath<THREE.Vector3>()
  for (let i = 0; i < stops.length - 1; i++) {
    const a = cityW(stops[i])
    const b = cityW(stops[i + 1])
    const mid = a.clone().add(b).multiplyScalar(0.5)
    mid.y = a.distanceTo(b) * lift + 0.06
    path.add(new THREE.QuadraticBezierCurve3(a, mid, b))
  }
  return path
}

type TripObj = {
  sig: string
  group: THREE.Group
  mats: THREE.ShaderMaterial[]
  nodes: { mesh: THREE.Mesh; pulse?: THREE.Mesh }[]
  truck?: THREE.Sprite
  path: THREE.CurvePath<THREE.Vector3>
  born: number
  dim: number
  emph: number
  transit: boolean
}

type PinObj = {
  group: THREE.Group
  head: THREE.Mesh
  beam: THREE.Mesh
  ring: THREE.Mesh
  born: number
  fresh: boolean
  dim: number
  emph: number
  kind: "match" | "other" | "offered"
  worldTop: THREE.Vector3
}

export interface SceneOptions {
  reduced: boolean
  onHover: (id: string | null) => void
  onSelect: (id: string) => void
  onCardMove?: (x: number, y: number, visible: boolean) => void
}

export class RouteScene {
  private renderer: THREE.WebGLRenderer
  private scene = new THREE.Scene()
  private camera = new THREE.PerspectiveCamera(30, 1, 0.1, 100)
  private target = toWorld(318, 190)
  private baseCam = new THREE.Vector3()
  private camOffset = new THREE.Vector3()
  private dots: THREE.Points
  private dotMat: THREE.ShaderMaterial
  private trips = new Map<string, TripObj>()
  private pins = new Map<string, PinObj>()
  private reqArc: { id: string; mesh: THREE.Mesh; mat: THREE.ShaderMaterial; born: number } | null = null
  private reqData = new Map<string, Req>()
  private reqTrip = new Map<string, string>()
  private labels = new Map<string, { el: HTMLSpanElement; pos: THREE.Vector3; side: string; strong: boolean; alive: boolean }>()
  private glow = glowTexture()
  private pointer = new THREE.Vector2(0, 0)
  private pointerPx: { x: number; y: number } | null = null
  private pointerWorld = new THREE.Vector3(99, 0, 99)
  private pointerOn = 0
  private raycaster = new THREE.Raycaster()
  private ground = new THREE.Plane(new THREE.Vector3(0, 1, 0), 0)
  private emphReq: string | null = null
  private emphTrip: string | null = null
  private layers = { trips: true, requests: true }
  private hovered: string | null = null
  private t0 = performance.now()
  private raf = 0
  private visible = true
  private w = 1
  private h = 1
  private io: IntersectionObserver
  private ro: ResizeObserver
  private v = new THREE.Vector3()
  private disposed = false

  constructor(
    private canvas: HTMLCanvasElement,
    private labelLayer: HTMLElement,
    private opts: SceneOptions,
  ) {
    this.renderer = new THREE.WebGLRenderer({ canvas, antialias: true, alpha: true, powerPreference: "high-performance" })
    this.renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2))
    this.renderer.setClearColor(0x000000, 0)

    // land
    const n = DOTS.length / 3
    const pos = new Float32Array(n * 3)
    const hi = new Float32Array(n)
    const seed = new Float32Array(n)
    for (let i = 0; i < n; i++) {
      const w = toWorld(DOTS[i * 3], DOTS[i * 3 + 1])
      pos[i * 3] = w.x
      pos[i * 3 + 1] = 0
      pos[i * 3 + 2] = w.z
      hi[i] = DOTS[i * 3 + 2]
      seed[i] = (Math.sin(i * 12.9898) * 43758.5453) % 1
    }
    const g = new THREE.BufferGeometry()
    g.setAttribute("position", new THREE.BufferAttribute(pos, 3))
    g.setAttribute("aHi", new THREE.BufferAttribute(hi, 1))
    g.setAttribute("aSeed", new THREE.BufferAttribute(seed.map(Math.abs), 1))
    this.dotMat = new THREE.ShaderMaterial({
      vertexShader: dotVert,
      fragmentShader: dotFrag,
      transparent: true,
      depthWrite: false,
      uniforms: {
        uTime: { value: 0 },
        uIntro: { value: opts.reduced ? 1 : 0 },
        uScale: { value: 1000 },
        uPointer: { value: this.pointerWorld },
        uPointerOn: { value: 0 },
        uBase: { value: new THREE.Vector3(1, 1, 1) },
        uHiColor: { value: new THREE.Vector3(SIGNAL.r, SIGNAL.g, SIGNAL.b) },
        uDim: { value: 0 },
      },
    })
    // SIGNAL is linear after THREE.Color parsing; the shader writes raw values, so use sRGB
    const sig = new THREE.Color("#5b8ef6").convertLinearToSRGB()
    this.dotMat.uniforms.uHiColor.value.set(sig.r, sig.g, sig.b)
    this.dots = new THREE.Points(g, this.dotMat)
    this.scene.add(this.dots)

    // interaction
    canvas.addEventListener("pointermove", this.onPointerMove)
    canvas.addEventListener("pointerleave", this.onPointerLeave)
    canvas.addEventListener("click", this.onClick)

    this.ro = new ResizeObserver(() => this.resize())
    this.ro.observe(canvas)
    this.io = new IntersectionObserver((e) => {
      this.visible = e[0]?.isIntersecting ?? true
      if (this.visible) this.loop()
    })
    this.io.observe(canvas)
    document.addEventListener("visibilitychange", this.onVisibility)
    this.resize()
    this.loop()
  }

  // ───────────── data ─────────────

  setTrips(trips: Trip[]) {
    const now = this.time()
    const intro = now < 1.2
    const seen = new Set<string>()
    trips.forEach((t, i) => {
      seen.add(t.id)
      const transit = t.status === "transit"
      const sig = `${t.stops.join(">")}|${transit}`
      const existing = this.trips.get(t.id)
      if (existing && existing.sig === sig) {
        if (transit && existing.truck && t.progress !== undefined) {
          existing.mats.forEach((m) => (m.uniforms.uHead.value = t.progress!))
        }
        return
      }
      if (existing) this.removeTrip(t.id)
      this.trips.set(t.id, this.buildTrip(t, sig, now + (intro ? 0.55 + i * 0.22 : 0.05)))
    })
    for (const id of [...this.trips.keys()]) if (!seen.has(id)) this.removeTrip(id)
    this.syncLabels()
  }

  /** `tripOf` maps a request id to the trip it matches (or was offered on). */
  setRequests(reqs: Req[], tripOf: Map<string, string>) {
    const now = this.time()
    this.reqTrip = tripOf
    const byCity = new Map<CityId, Req[]>()
    for (const r of reqs) byCity.set(r.from, [...(byCity.get(r.from) ?? []), r])
    const seen = new Set<string>()
    let order = 0
    for (const [city, list] of byCity) {
      list.forEach((r, k) => {
        seen.add(r.id)
        this.reqData.set(r.id, r)
        const kind: PinObj["kind"] = r.status === "offered" ? "offered" : tripOf.has(r.id) ? "match" : "other"
        const base = cityW(city)
        if (list.length > 1) {
          const ang = (k / list.length) * Math.PI * 2 + 0.6
          base.x += Math.cos(ang) * 0.13
          base.z += Math.sin(ang) * 0.13
        }
        let pin = this.pins.get(r.id)
        if (!pin) {
          const intro = now < 1.2
          pin = this.buildPin(base, intro ? 1.35 + order * 0.07 : now, !!r.fresh)
          this.pins.set(r.id, pin)
        } else {
          pin.group.position.set(base.x, 0, base.z)
        }
        pin.fresh = !!r.fresh
        pin.kind = kind
        pin.worldTop.set(base.x, 0.42, base.z)
        order++
      })
    }
    for (const [id, pin] of [...this.pins]) {
      if (!seen.has(id)) {
        this.scene.remove(pin.group)
        this.disposeObject(pin.group)
        this.pins.delete(id)
        this.reqData.delete(id)
      }
    }
    if (this.emphReq && !this.pins.has(this.emphReq)) this.setEmphasis(null, this.emphTrip)
    this.invalidate()
  }

  setEmphasis(reqId: string | null, tripId: string | null) {
    if (reqId !== this.emphReq) {
      if (this.reqArc) {
        this.scene.remove(this.reqArc.mesh)
        this.disposeObject(this.reqArc.mesh)
        this.reqArc = null
      }
      const r = reqId ? this.reqData.get(reqId) : undefined
      if (r) {
        const path = arcPath([r.from, r.to], 0.36)
        const len = path.getLength()
        const mat = this.tubeMaterial(WHITE, len, false, 0.9)
        mat.uniforms.uFlow.value = 1.6
        const mesh = new THREE.Mesh(new THREE.TubeGeometry(path, 120, 0.011, 5, false), mat)
        mesh.renderOrder = 3
        this.scene.add(mesh)
        this.reqArc = { id: r.id, mesh, mat, born: this.time() }
      }
    }
    this.emphReq = reqId
    this.emphTrip = tripId
    this.syncLabels()
    this.invalidate()
  }

  setLayers(l: { trips: boolean; requests: boolean }) {
    this.layers = l
    this.syncLabels()
    this.invalidate()
  }

  dispose() {
    this.disposed = true
    cancelAnimationFrame(this.raf)
    this.io.disconnect()
    this.ro.disconnect()
    document.removeEventListener("visibilitychange", this.onVisibility)
    this.canvas.removeEventListener("pointermove", this.onPointerMove)
    this.canvas.removeEventListener("pointerleave", this.onPointerLeave)
    this.canvas.removeEventListener("click", this.onClick)
    this.disposeObject(this.scene)
    this.glow.dispose()
    this.labelLayer.replaceChildren()
    this.renderer.dispose()
  }

  // ───────────── builders ─────────────

  private tubeMaterial(color: THREE.Color, len: number, glow: boolean, opacity = 1) {
    const c = color.clone().convertLinearToSRGB()
    return new THREE.ShaderMaterial({
      vertexShader: tubeVert,
      fragmentShader: tubeFrag,
      transparent: true,
      depthWrite: false,
      blending: THREE.AdditiveBlending,
      uniforms: {
        uTime: { value: 0 },
        uDraw: { value: this.opts.reduced ? 1 : 0 },
        uDim: { value: 0 },
        uEmph: { value: 0 },
        uLen: { value: len },
        uGlow: { value: glow ? 1 : 0 },
        uFlow: { value: 0.9 },
        uHead: { value: -1 },
        uSeed: { value: Math.random() },
        uOpacity: { value: opacity },
        uColor: { value: new THREE.Vector3(c.r, c.g, c.b) },
      },
    })
  }

  private buildTrip(t: Trip, sig: string, born: number): TripObj {
    const transit = t.status === "transit"
    const path = arcPath(t.stops)
    const len = path.getLength()
    const segs = Math.max(80, Math.round(len * 46))
    const color = transit ? new THREE.Color("#cfe0ff") : SIGNAL
    const m1 = this.tubeMaterial(color, len, false)
    const m2 = this.tubeMaterial(color, len, true)
    const seed = Math.random()
    m1.uniforms.uSeed.value = seed
    m2.uniforms.uSeed.value = seed
    if (transit) {
      m1.uniforms.uHead.value = t.progress ?? 0.5
      m2.uniforms.uHead.value = t.progress ?? 0.5
    }
    const group = new THREE.Group()
    const line = new THREE.Mesh(new THREE.TubeGeometry(path, segs, 0.016, 6, false), m1)
    const halo = new THREE.Mesh(new THREE.TubeGeometry(path, segs, 0.06, 8, false), m2)
    line.renderOrder = 2
    halo.renderOrder = 1
    group.add(halo, line)

    const nodes: TripObj["nodes"] = []
    t.stops.forEach((id, i) => {
      const p = cityW(id)
      const last = i === t.stops.length - 1
      const mat = new THREE.MeshBasicMaterial({
        color: last ? SIGNAL : WHITE,
        transparent: true,
        opacity: 0,
        depthWrite: false,
        side: THREE.DoubleSide,
      })
      const geo = last ? new THREE.CircleGeometry(0.085, 32) : new THREE.RingGeometry(0.05, 0.078, 32)
      const mesh = new THREE.Mesh(geo, mat)
      mesh.rotation.x = -Math.PI / 2
      mesh.position.set(p.x, 0.004, p.z)
      group.add(mesh)
      let pulse: THREE.Mesh | undefined
      if (last) {
        pulse = new THREE.Mesh(
          new THREE.RingGeometry(0.09, 0.115, 40),
          new THREE.MeshBasicMaterial({ color: SIGNAL, transparent: true, opacity: 0, depthWrite: false, side: THREE.DoubleSide }),
        )
        pulse.rotation.x = -Math.PI / 2
        pulse.position.set(p.x, 0.003, p.z)
        group.add(pulse)
      }
      nodes.push({ mesh, pulse })
    })

    let truck: THREE.Sprite | undefined
    if (transit) {
      truck = new THREE.Sprite(
        new THREE.SpriteMaterial({ map: this.glow, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending }),
      )
      truck.scale.setScalar(0.42)
      truck.position.copy(path.getPointAt(t.progress ?? 0.5))
      truck.renderOrder = 4
      group.add(truck)
    }
    this.scene.add(group)
    return { sig, group, mats: [m1, m2], nodes, truck, path, born, dim: 0, emph: 0, transit }
  }

  private removeTrip(id: string) {
    const o = this.trips.get(id)
    if (!o) return
    this.scene.remove(o.group)
    this.disposeObject(o.group)
    this.trips.delete(id)
  }

  private buildPin(base: THREE.Vector3, born: number, fresh: boolean): PinObj {
    const group = new THREE.Group()
    group.position.set(base.x, 0, base.z)
    const beam = new THREE.Mesh(
      new THREE.CylinderGeometry(0.0055, 0.0055, 0.42, 6),
      new THREE.MeshBasicMaterial({ color: WHITE, transparent: true, opacity: 0.4, depthWrite: false }),
    )
    beam.position.y = 0.21
    const head = new THREE.Mesh(
      new THREE.SphereGeometry(0.048, 20, 14),
      new THREE.MeshBasicMaterial({ color: WHITE, transparent: true, opacity: 1, depthWrite: false }),
    )
    head.position.y = 0.42
    const ring = new THREE.Mesh(
      new THREE.RingGeometry(0.05, 0.068, 36),
      new THREE.MeshBasicMaterial({ color: WHITE, transparent: true, opacity: 0.5, depthWrite: false, side: THREE.DoubleSide }),
    )
    ring.rotation.x = -Math.PI / 2
    ring.position.y = 0.003
    group.add(beam, head, ring)
    group.renderOrder = 5
    this.scene.add(group)
    return { group, head, beam, ring, born, fresh, dim: 0, emph: 0, kind: "match", worldTop: new THREE.Vector3(base.x, 0.42, base.z) }
  }

  // ───────────── labels ─────────────

  private syncLabels() {
    const want = new Map<string, { pos: THREE.Vector3; side: string; strong: boolean; text: string }>()
    if (this.layers.trips) {
      for (const [id, o] of this.trips) {
        const stopsSig = o.sig.split("|")[0].split(">") as CityId[]
        stopsSig.forEach((c, i) => {
          const strong = i === stopsSig.length - 1 || this.emphTrip === id
          const prev = want.get(c)
          if (!prev || strong) want.set(c, { pos: cityW(c), side: LABEL_SIDE[c] ?? "r", strong: strong || !!prev?.strong, text: CITIES[c].name })
        })
      }
    }
    if (this.emphReq) {
      const r = this.reqData.get(this.emphReq)
      if (r) {
        for (const c of [r.from, r.to]) want.set(c, { pos: cityW(c), side: LABEL_SIDE[c] ?? "r", strong: true, text: CITIES[c].name })
      }
    }
    for (const [k, l] of this.labels) {
      if (!want.has(k)) {
        l.el.remove()
        this.labels.delete(k)
      }
    }
    for (const [k, w] of want) {
      let l = this.labels.get(k)
      if (!l) {
        const el = document.createElement("span")
        el.className = "map-label"
        const txt = document.createElement("span")
        txt.textContent = w.text.toUpperCase()
        el.appendChild(txt)
        this.labelLayer.appendChild(el)
        l = { el, pos: w.pos, side: w.side, strong: w.strong, alive: true }
        this.labels.set(k, l)
      }
      l.strong = w.strong
      l.side = w.side
      l.el.dataset.strong = String(w.strong)
      l.el.dataset.side = w.side
    }
  }

  // ───────────── loop ─────────────

  private time() {
    return (performance.now() - this.t0) / 1000
  }

  private invalidate() {
    if (this.opts.reduced) this.loop()
  }

  private loop = () => {
    cancelAnimationFrame(this.raf)
    if (this.disposed) return
    this.raf = requestAnimationFrame(() => {
      this.frame()
      if (!this.opts.reduced && this.visible && !document.hidden) this.loop()
    })
  }

  private onVisibility = () => {
    if (!document.hidden) this.loop()
  }

  private resize() {
    const r = this.canvas.getBoundingClientRect()
    this.w = Math.max(1, r.width)
    this.h = Math.max(1, r.height)
    this.renderer.setSize(this.w, this.h, false)
    this.camera.aspect = this.w / this.h
    this.camera.updateProjectionMatrix()
    this.fit()
    const pr = this.renderer.getPixelRatio()
    const tan = Math.tan((this.camera.fov * Math.PI) / 360)
    this.dotMat.uniforms.uScale.value = (this.h * pr) / (2 * tan)
    this.invalidate()
  }

  /** Frame the routes region (Rotterdam/Hamburg down to the Black Sea) whatever the box's shape. */
  private fit() {
    const corners = [
      [128, 44],
      [512, 44],
      [128, 330],
      [512, 330],
    ].map(([x, y]) => toWorld(x, y))
    const phi = (54 * Math.PI) / 180
    const target = toWorld(320, 187)
    const place = (d: number) => {
      this.camera.position.set(target.x, target.y + d * Math.sin(phi), target.z + d * Math.cos(phi))
      this.camera.lookAt(target)
      this.camera.updateMatrixWorld()
    }
    const fits = () =>
      corners.every((c) => {
        this.v.copy(c).project(this.camera)
        return Math.abs(this.v.x) <= 0.96 && Math.abs(this.v.y) <= 0.9
      })
    let d = 10
    for (let iter = 0; iter < 3; iter++) {
      let lo = 2
      let hi = 80
      for (let i = 0; i < 24; i++) {
        const mid = (lo + hi) / 2
        place(mid)
        if (fits()) hi = mid
        else lo = mid
      }
      d = hi
      place(d)
      // re-centre the projected region
      let x0 = 9, x1 = -9, y0 = 9, y1 = -9
      for (const c of corners) {
        this.v.copy(c).project(this.camera)
        x0 = Math.min(x0, this.v.x)
        x1 = Math.max(x1, this.v.x)
        y0 = Math.min(y0, this.v.y)
        y1 = Math.max(y1, this.v.y)
      }
      const tan = Math.tan((this.camera.fov * Math.PI) / 360)
      target.x += ((x0 + x1) / 2) * d * tan * this.camera.aspect
      target.z -= (((y0 + y1) / 2) * d * tan) / Math.sin(phi)
    }
    place(d)
    this.target.copy(target)
    this.baseCam.copy(this.camera.position)
  }

  private onPointerMove = (e: PointerEvent) => {
    const r = this.canvas.getBoundingClientRect()
    this.pointerPx = { x: e.clientX - r.left, y: e.clientY - r.top }
    this.pointer.set((this.pointerPx.x / r.width) * 2 - 1, -(this.pointerPx.y / r.height) * 2 + 1)
    this.raycaster.setFromCamera(this.pointer, this.camera)
    this.raycaster.ray.intersectPlane(this.ground, this.pointerWorld)
    this.pointerOn = 1
    this.hitTest()
    this.invalidate()
  }

  private onPointerLeave = () => {
    this.pointerPx = null
    this.pointerOn = 0
    this.pointer.set(0, 0)
    if (this.hovered) {
      this.hovered = null
      this.opts.onHover(null)
    }
    this.canvas.style.cursor = ""
    this.invalidate()
  }

  private onClick = () => {
    if (this.hovered) this.opts.onSelect(this.hovered)
  }

  private hitTest() {
    if (!this.pointerPx || !this.layers.requests) return
    let best: string | null = null
    let bestD = 20
    for (const [id, pin] of this.pins) {
      this.v.copy(pin.worldTop).project(this.camera)
      const x = (this.v.x * 0.5 + 0.5) * this.w
      const y = (-this.v.y * 0.5 + 0.5) * this.h
      const d = Math.hypot(x - this.pointerPx.x, y - this.pointerPx.y)
      if (d < bestD) {
        bestD = d
        best = id
      }
    }
    if (best !== this.hovered) {
      this.hovered = best
      this.opts.onHover(best)
      this.canvas.style.cursor = best ? "pointer" : ""
    }
  }

  private frame() {
    const t = this.opts.reduced ? 10 : this.time()
    const k = this.opts.reduced ? 1 : 0.12

    // camera: pointer parallax + slow idle drift
    if (!this.opts.reduced) {
      const ox = this.pointer.x * 0.32 + Math.sin(t * 0.13) * 0.1
      const oz = -this.pointer.y * 0.22 + Math.cos(t * 0.11) * 0.06
      this.camOffset.x = lerp(this.camOffset.x, ox, 0.05)
      this.camOffset.z = lerp(this.camOffset.z, oz, 0.05)
      this.camera.position.set(this.baseCam.x + this.camOffset.x, this.baseCam.y, this.baseCam.z + this.camOffset.z)
      this.v.copy(this.target).addScaledVector(this.camOffset, 0.25)
      this.camera.lookAt(this.v)
    }

    const anyReq = !!this.emphReq
    const anyTrip = !!this.emphTrip
    const matchTripOfReq = anyReq ? this.reqTripId(this.emphReq!) : null

    this.dotMat.uniforms.uTime.value = t
    this.dotMat.uniforms.uIntro.value = this.opts.reduced ? 1 : Math.min(1, t / 1.9)
    this.dotMat.uniforms.uPointerOn.value = lerp(this.dotMat.uniforms.uPointerOn.value, this.pointerOn, 0.08)
    this.dotMat.uniforms.uDim.value = lerp(this.dotMat.uniforms.uDim.value, anyReq || anyTrip ? 1 : 0, k)

    // trips
    for (const [id, o] of this.trips) {
      const draw = this.opts.reduced ? 1 : easeOut((t - o.born) / 1.5)
      const targetEmph = (anyTrip && this.emphTrip === id) || (matchTripOfReq === id) ? 1 : 0
      const targetDim = (anyTrip && this.emphTrip !== id) || (anyReq && matchTripOfReq !== id) ? 1 : 0
      o.emph = lerp(o.emph, targetEmph, k)
      o.dim = lerp(o.dim, targetDim, k)
      const layerOn = this.layers.trips ? 1 : 0
      for (const m of o.mats) {
        m.uniforms.uTime.value = t
        m.uniforms.uDraw.value = draw
        m.uniforms.uEmph.value = o.emph
        m.uniforms.uDim.value = o.dim
        m.uniforms.uOpacity.value = lerp(m.uniforms.uOpacity.value, layerOn, k)
      }
      o.group.visible = o.mats[0].uniforms.uOpacity.value > 0.01
      const nodeA = easeOut((t - o.born - 0.2) / 0.8) * (1 - 0.75 * o.dim) * o.mats[0].uniforms.uOpacity.value
      o.nodes.forEach((n, i) => {
        ;(n.mesh.material as THREE.MeshBasicMaterial).opacity = nodeA * (i === o.nodes.length - 1 ? 1 : 0.85)
        if (n.pulse) {
          const p = this.opts.reduced ? 0.4 : (t * 0.45 + i * 0.13) % 1
          n.pulse.scale.setScalar(1 + p * 2.4)
          ;(n.pulse.material as THREE.MeshBasicMaterial).opacity = (1 - p) * 0.6 * nodeA
        }
      })
      if (o.truck) {
        const s = 0.38 + (this.opts.reduced ? 0 : Math.sin(t * 3) * 0.05)
        o.truck.scale.setScalar(s * (1 + o.emph * 0.3))
        o.truck.material.opacity = nodeA
      }
    }

    // pins
    for (const [id, p] of this.pins) {
      const age = t - p.born
      const drop = this.opts.reduced ? 1 : easeOut(age / 0.6)
      const pop = this.opts.reduced ? 1 : easeBack((age - 0.25) / 0.5)
      const isEmph = this.emphReq === id || this.hovered === id
      const tripLinked = anyTrip && !anyReq && this.reqTripId(id) === this.emphTrip
      p.emph = lerp(p.emph, isEmph || tripLinked ? 1 : 0, k * 1.4)
      p.dim = lerp(p.dim, (anyReq && !isEmph) || (anyTrip && !tripLinked) ? 1 : 0, k)
      const layerA = this.layers.requests ? 1 : 0
      const visible = Math.max(0, Math.min(1, age / 0.25)) * layerA
      p.group.visible = visible > 0.01 && age > 0
      p.group.position.y = (1 - drop) * 0.8
      const s = (0.4 + 0.6 * Math.max(0, pop)) * (1 + p.emph * 0.55)
      p.head.scale.setScalar(s)
      const headMat = p.head.material as THREE.MeshBasicMaterial
      const ringMat = p.ring.material as THREE.MeshBasicMaterial
      const beamMat = p.beam.material as THREE.MeshBasicMaterial
      const baseA = p.kind === "other" ? 0.45 : 1
      headMat.color.copy(p.kind === "offered" || p.fresh ? SIGNAL : WHITE)
      headMat.opacity = baseA * visible * (1 - 0.8 * p.dim)
      beamMat.opacity = 0.42 * baseA * visible * (1 - 0.8 * p.dim) * (1 + p.emph)
      const period = p.fresh ? 1.1 : 2.6
      const ph = this.opts.reduced ? 0.5 : ((t + p.born * 0.37) / period) % 1
      p.ring.scale.setScalar(1 + ph * (p.fresh ? 4 : 2.2) + p.emph * 0.6)
      ringMat.color.copy(p.fresh ? SIGNAL : WHITE)
      ringMat.opacity = (1 - ph) * (p.fresh ? 0.9 : 0.45) * baseA * visible * (1 - 0.85 * p.dim)
    }

    // hovered request's own route
    if (this.reqArc) {
      const m = this.reqArc.mat
      m.uniforms.uTime.value = t
      m.uniforms.uDraw.value = this.opts.reduced ? 1 : easeOut((t - this.reqArc.born) / 0.7)
      m.uniforms.uOpacity.value = this.layers.requests ? 0.95 : 0
    }

    this.renderer.render(this.scene, this.camera)
    this.placeLabels()
  }

  private reqTripId(reqId: string) {
    return this.reqTrip.get(reqId) ?? null
  }

  private placeLabels() {
    const halfW = this.w / 2
    const halfH = this.h / 2
    for (const l of this.labels.values()) {
      this.v.copy(l.pos).project(this.camera)
      const x = this.v.x * halfW + halfW
      const y = -this.v.y * halfH + halfH
      l.el.style.transform = `translate(${x.toFixed(1)}px, ${y.toFixed(1)}px)`
    }
    if (this.opts.onCardMove) {
      const id = this.emphReq ?? this.hovered
      const pin = id ? this.pins.get(id) : undefined
      if (pin && this.layers.requests) {
        this.v.copy(pin.worldTop).project(this.camera)
        this.opts.onCardMove(this.v.x * halfW + halfW, -this.v.y * halfH + halfH, true)
      } else this.opts.onCardMove(0, 0, false)
    }
  }

  private disposeObject(o: THREE.Object3D) {
    o.traverse((c) => {
      const m = c as THREE.Mesh
      if (m.geometry) m.geometry.dispose()
      const mat = m.material as THREE.Material | THREE.Material[] | undefined
      if (Array.isArray(mat)) mat.forEach((x) => x.dispose())
      else if (mat) mat.dispose()
    })
  }
}
