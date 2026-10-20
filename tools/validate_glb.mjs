// Validates every .glb in a directory with the Khronos glTF validator; exits 1 on any error.
import { readFileSync, readdirSync } from "node:fs";
import { join } from "node:path";
import validator from "gltf-validator";

const dir = process.argv[2] ?? "../assets-src/models";
let failed = false;
for (const name of readdirSync(dir).filter((f) => f.endsWith(".glb")).sort()) {
  const report = await validator.validateBytes(new Uint8Array(readFileSync(join(dir, name))), { maxIssues: 50 });
  const { numErrors, numWarnings, numInfos, numHints, messages } = report.issues;
  console.log(`${name}: ${numErrors} errors, ${numWarnings} warnings, ${numInfos} infos, ${numHints} hints`);
  for (const m of messages) console.log(`  [${["E", "W", "I", "H"][m.severity]}] ${m.code} ${m.pointer ?? ""} ${m.message}`);
  failed ||= numErrors > 0;
}
process.exit(failed ? 1 : 0);
