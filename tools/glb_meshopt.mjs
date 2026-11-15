// Rewrites map GLBs (tools/build_models.py) with EXT_meshopt_compression, in place.
//
//   node tools/glb_meshopt.mjs <file.glb>...
//
// PICO's renderer decodes it: the Spatial SDK 6.1 lists EXT_meshopt_compression among its
// supported glTF extensions ("Supported model formats"), and the PICO OS 6 image ships Filament's
// gltfio with the meshoptimizer decoder (meshopt_decodeVertexBuffer, meshopt_decodeIndexSequence).
//
// Lossless for what is drawn: every vertex keeps its exact bytes and every triangle its vertices and
// winding. Per primitive, the vertices are renumbered in order of first use after a vertex-cache
// optimisation of the triangle list (meshopt_optimizeVertexCache, meshopt_optimizeVertexFetchRemap),
// then each vertex and index bufferView is meshopt-encoded (ATTRIBUTES / TRIANGLES, no filters) into
// buffer 0; the bufferViews themselves point at an empty fallback buffer, as the extension allows
// when it is required. Images stay as they are. The decoded mesh is checked against the input
// before anything is written.
import { readFileSync, writeFileSync } from "node:fs";
import { MeshoptEncoder } from "meshoptimizer";
import { MeshoptDecoder } from "meshoptimizer";

const EXT = "EXT_meshopt_compression";
const ARRAY_BUFFER = 34962, ELEMENT_ARRAY_BUFFER = 34963;
const COMPONENT_SIZE = { 5120: 1, 5121: 1, 5122: 2, 5123: 2, 5125: 4, 5126: 4 };
const TYPE_COUNT = { SCALAR: 1, VEC2: 2, VEC3: 3, VEC4: 4 };

function readGlb(bytes) {
  const dv = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  if (dv.getUint32(0, true) !== 0x46546c67) throw new Error("not a GLB");
  const jsonLen = dv.getUint32(12, true);
  const json = JSON.parse(new TextDecoder().decode(bytes.subarray(20, 20 + jsonLen)));
  const binLen = dv.getUint32(20 + jsonLen, true);
  const bin = bytes.subarray(28 + jsonLen, 28 + jsonLen + binLen);
  return { json, bin };
}

function pad4(n) {
  return (n + 3) & ~3;
}

function writeGlb(json, bin) {
  const text = new TextEncoder().encode(JSON.stringify(json));
  const jsonLen = pad4(text.length);
  const binLen = pad4(bin.length);
  const out = new Uint8Array(12 + 8 + jsonLen + 8 + binLen);
  const dv = new DataView(out.buffer);
  dv.setUint32(0, 0x46546c67, true);
  dv.setUint32(4, 2, true);
  dv.setUint32(8, out.length, true);
  dv.setUint32(12, jsonLen, true);
  dv.setUint32(16, 0x4e4f534a, true);
  out.fill(0x20, 20, 20 + jsonLen);
  out.set(text, 20);
  dv.setUint32(20 + jsonLen, binLen, true);
  dv.setUint32(24 + jsonLen, 0x004e4942, true);
  out.set(bin, 28 + jsonLen);
  return out;
}

function viewBytes(json, bin, i) {
  const v = json.bufferViews[i];
  const off = v.byteOffset ?? 0;
  return bin.subarray(off, off + v.byteLength);
}

function elementSize(acc) {
  return COMPONENT_SIZE[acc.componentType] * TYPE_COUNT[acc.type];
}

function equalBytes(a, b) {
  if (a.length !== b.length) return false;
  for (let i = 0; i < a.length; i++) if (a[i] !== b[i]) return false;
  return true;
}

/** One primitive's triangles as vertex byte strings, rotated to start at the smallest, sorted. */
function triangleSet(indices, attrs) {
  const key = (v) => attrs.map(({ data, stride }) => Buffer.from(data.subarray(v * stride, (v + 1) * stride)).toString("hex")).join("|");
  const tris = [];
  for (let t = 0; t < indices.length; t += 3) {
    const k = [key(indices[t]), key(indices[t + 1]), key(indices[t + 2])];
    let m = 0;
    if (k[1] < k[m]) m = 1;
    if (k[2] < k[m]) m = 2;
    tris.push(`${k[m]}/${k[(m + 1) % 3]}/${k[(m + 2) % 3]}`);
  }
  return tris.sort();
}

function sameTriangles(a, b) {
  if (a.length !== b.length) return false;
  for (let i = 0; i < a.length; i++) if (a[i] !== b[i]) return false;
  return true;
}

async function compress(path) {
  const { json, bin } = readGlb(readFileSync(path));
  if (json.extensionsUsed?.includes(EXT)) return null;
  if (json.buffers.length !== 1) throw new Error(`${path}: expected one buffer`);

  // Per primitive: original attribute and index data, then the reordered versions.
  const replaced = new Map(); // bufferView index -> { data, count, size, mode }
  const checks = [];
  for (const mesh of json.meshes) {
    for (const prim of mesh.primitives) {
      if ((prim.mode ?? 4) !== 4 || prim.indices === undefined || prim.targets) throw new Error(`${path}: unsupported primitive`);
      const ia = json.accessors[prim.indices];
      if (ia.byteOffset || ia.componentType !== 5123) throw new Error(`${path}: expected tightly packed uint16 indices`);
      const indexView = viewBytes(json, bin, ia.bufferView);
      const src = new Uint16Array(indexView.buffer.slice(indexView.byteOffset, indexView.byteOffset + ia.count * 2));
      const attrs = Object.values(prim.attributes).map((a) => {
        const acc = json.accessors[a];
        const view = json.bufferViews[acc.bufferView];
        const stride = view.byteStride ?? elementSize(acc);
        if (acc.byteOffset || acc.sparse || stride % 4) throw new Error(`${path}: unsupported attribute layout`);
        const data = viewBytes(json, bin, acc.bufferView).subarray(0, acc.count * stride);
        return { acc, view: acc.bufferView, stride, data, count: acc.count };
      });
      const vertexCount = attrs[0].count;
      for (const a of attrs) if (a.count !== vertexCount) throw new Error(`${path}: attribute counts differ`);
      for (const k of [ia.bufferView, ...attrs.map((a) => a.view)]) {
        if (replaced.has(k)) throw new Error(`${path}: bufferView ${k} shared between primitives`);
      }

      const indices = new Uint32Array(src);
      const [remap, unique] = MeshoptEncoder.reorderMesh(indices, true, false);
      if (unique !== vertexCount) throw new Error(`${path}: ${vertexCount - unique} unused vertices`);
      const reordered = attrs.map((a) => {
        const out = new Uint8Array(unique * a.stride);
        for (let v = 0; v < vertexCount; v++) out.set(a.data.subarray(v * a.stride, (v + 1) * a.stride), remap[v] * a.stride);
        return { ...a, data: out };
      });
      const newIndices = Uint16Array.from(indices);
      checks.push({ before: triangleSet(src, attrs), attrs: reordered, ia });

      replaced.set(ia.bufferView, { data: new Uint8Array(newIndices.buffer), count: ia.count, size: 2, mode: "TRIANGLES", target: ELEMENT_ARRAY_BUFFER });
      for (const a of reordered) replaced.set(a.view, { data: a.data, count: unique, size: a.stride, mode: "ATTRIBUTES", target: ARRAY_BUFFER });
    }
  }

  // Encode, decode again and compare with the reordered input; then compare triangles with the original.
  for (const [k, r] of replaced) {
    r.encoded = MeshoptEncoder.encodeGltfBuffer(r.data, r.count, r.size, r.mode);
    const back = new Uint8Array(r.count * r.size);
    MeshoptDecoder.decodeGltfBuffer(back, r.count, r.size, r.encoded, r.mode);
    r.decoded = back;
    // The index codec may rotate a triangle's vertices (never its winding): checked below as triangles.
    if (r.mode !== "TRIANGLES" && !equalBytes(back, r.data)) throw new Error(`${path}: bufferView ${k} does not round-trip`);
  }
  for (const c of checks) {
    const decoded = replaced.get(c.ia.bufferView).decoded;
    const indices = new Uint16Array(decoded.buffer, decoded.byteOffset, c.ia.count);
    const attrs = c.attrs.map((a) => ({ ...a, data: replaced.get(a.view).decoded }));
    if (!sameTriangles(c.before, triangleSet(indices, attrs))) throw new Error(`${path}: triangles changed`);
  }

  // New layout: buffer 0 holds the compressed streams and the untouched views (images); buffer 1 is
  // the fallback the decoded data is written to.
  const parts = [];
  let size0 = 0, size1 = 0;
  const views = json.bufferViews.map((v, i) => {
    const r = replaced.get(i);
    const data = r ? r.encoded : viewBytes(json, bin, i);
    const offset0 = size0;
    parts.push({ offset: offset0, data });
    size0 = pad4(size0 + data.length);
    if (!r) return { ...v, buffer: 0, byteOffset: offset0 };
    const byteLength = r.count * r.size;
    const nv = { buffer: 1, byteOffset: size1, byteLength, target: r.target };
    if (r.target === ARRAY_BUFFER && v.byteStride) nv.byteStride = v.byteStride;
    nv.extensions = { [EXT]: { buffer: 0, byteOffset: offset0, byteLength: data.length, byteStride: r.size, count: r.count, mode: r.mode } };
    size1 = pad4(size1 + byteLength);
    return nv;
  });
  const out = new Uint8Array(size0);
  for (const p of parts) out.set(p.data, p.offset);

  json.bufferViews = views;
  json.buffers = [{ byteLength: size0 }, { byteLength: size1, extensions: { [EXT]: { fallback: true } } }];
  json.extensionsUsed = [...(json.extensionsUsed ?? []), EXT];
  json.extensionsRequired = [...(json.extensionsRequired ?? []), EXT];
  const glb = writeGlb(json, out);
  writeFileSync(path, glb);
  return glb.length;
}

await MeshoptEncoder.ready;
await MeshoptDecoder.ready;
for (const path of process.argv.slice(2)) {
  const before = readFileSync(path).length;
  const after = await compress(path);
  console.log(after === null ? `${path}: already compressed` : `${path}: ${before} -> ${after} bytes`);
}
