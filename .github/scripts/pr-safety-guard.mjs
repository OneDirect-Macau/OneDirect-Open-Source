#!/usr/bin/env node

import { execFileSync } from "node:child_process";

const profiles = {
  "open-source": {
    maxRemovedFiles: 20,
    maxRemovedPercent: 20,
    maxDeletedLines: 2500,
    requiredPaths: [
      "packages/core/bus-eta-engine",
      "packages/core/data-fetcher-provider-layer",
      "packages/core/smart-transit-search-keyboard",
      "packages/core/transit-navigation",
      "packages/auxiliary/geofencing-engine",
      "packages/auxiliary/map-viewport-ui",
      "packages/auxiliary/demo-hub",
      "kit-core",
      "kit-compose",
      "schemas",
      "scripts/verify.mjs",
      "scripts/sanitize-check.mjs",
      "package.json",
      "package-lock.json",
      "LICENSE",
      "SECURITY.md",
      "AGENTS.md",
      ".github/CODEOWNERS",
      ".github/workflows/build-check.yml",
      ".github/scripts/pr-safety-guard.mjs",
    ],
    protectedPrefixes: [".github/"],
    protectedFiles: [
      "LICENSE",
      "SECURITY.md",
      "CODE_OF_CONDUCT.md",
      "AGENTS.md",
      "package.json",
      "package-lock.json",
      "scripts/verify.mjs",
      "scripts/sanitize-check.mjs",
    ],
  },
  "public-data": {
    maxRemovedFiles: 3,
    maxRemovedPercent: 5,
    maxDeletedLines: 1000,
    requiredPaths: [
      "bus/routes.json",
      "bus/stops.json",
      "bus/route-stops.json",
      "bus/schedules.json",
      "bus/route-geometries.json",
      "lrt/lines.json",
      "lrt/stations.json",
      "lrt/line-stops.json",
      "lrt/line-geometries.json",
      "lrt/timetables/index.json",
      "manifest.json",
      "verification.json",
      "verify.mjs",
      "README.md",
      "README.en.md",
      "LICENSE",
      "AGENTS.md",
      ".github/CODEOWNERS",
      ".github/workflows/verify.yml",
      ".github/scripts/pr-safety-guard.mjs",
    ],
    protectedPrefixes: ["bus/", "lrt/", ".github/"],
    protectedFiles: [
      "manifest.json",
      "verification.json",
      "verify.mjs",
      "README.md",
      "README.en.md",
      "LICENSE",
      "AGENTS.md",
    ],
  },
  legal: {
    maxRemovedFiles: 2,
    maxRemovedPercent: 4,
    maxDeletedLines: 500,
    requiredPaths: [
      "LICENSE",
      "README.md",
      "SECURITY.md",
      "CODE_OF_CONDUCT.md",
      "_config.yml",
      "_layouts/default.html",
      "index.html",
      "index.en.md",
      "index.pt.md",
      "index.zh.md",
      "legal/terms-of-service.en.md",
      "legal/terms-of-service.pt.md",
      "legal/terms-of-service.zh.md",
      "legal/privacy-policy.en.md",
      "legal/privacy-policy.pt.md",
      "legal/privacy-policy.zh.md",
      "legal/licenses-and-data.en.md",
      "legal/licenses-and-data.pt.md",
      "legal/licenses-and-data.zh.md",
      "help/help-center.en.md",
      "help/help-center.pt.md",
      "help/help-center.zh.md",
      ".github/CODEOWNERS",
      ".github/workflows/legal-ci.yml",
      ".github/workflows/block-local-review-export.yml",
      ".github/scripts/pr-safety-guard.mjs",
      ".github/scripts/verify-legal.mjs",
    ],
    protectedPrefixes: ["legal/", "help/", ".github/"],
    protectedFiles: [
      "LICENSE",
      "README.md",
      "SECURITY.md",
      "CODE_OF_CONDUCT.md",
      "_config.yml",
      "_layouts/default.html",
      "index.html",
      "index.en.md",
      "index.pt.md",
      "index.zh.md",
    ],
  },
};

const profileName = process.env.GUARD_PROFILE;
const profile = profiles[profileName];
if (!profile) {
  console.error(`::error::Unknown or missing GUARD_PROFILE: ${profileName ?? "(empty)"}`);
  process.exit(2);
}

const git = (args, options = {}) =>
  execFileSync("git", args, {
    encoding: "utf8",
    maxBuffer: 32 * 1024 * 1024,
    stdio: ["ignore", "pipe", "pipe"],
    ...options,
  });

const resolveCommit = (value) => {
  if (!value || !/^[0-9a-f]{7,64}$/i.test(value)) return null;
  try {
    return git(["rev-parse", "--verify", `${value}^{commit}`]).trim();
  } catch {
    return null;
  }
};

let base = resolveCommit(process.env.BASE_SHA);
if (!base && profileName === "legal") {
  base = resolveCommit("origin/main");
}
const head = resolveCommit(process.env.HEAD_SHA ?? "HEAD");
if (!base || !head) {
  console.error("::error::PR safety guard could not resolve both base and head commits.");
  process.exit(2);
}

const changed = [];
const nameStatus = git(["diff", "--name-status", "-z", "--find-renames", base, head]).split("\0");
for (let index = 0; index < nameStatus.length;) {
  const statusToken = nameStatus[index++];
  if (!statusToken) continue;
  const status = statusToken[0];
  if (status === "R" || status === "C") {
    const oldPath = nameStatus[index++];
    const path = nameStatus[index++];
    changed.push({ status, oldPath, path });
  } else {
    changed.push({ status, path: nameStatus[index++] });
  }
}

const baseFiles = git(["ls-tree", "-r", "--name-only", base])
  .split("\n")
  .filter(Boolean);
const baseFileSet = new Set(baseFiles);
const removed = changed.filter(
  (entry) =>
    (entry.status === "D" || entry.status === "R") &&
    baseFileSet.has(entry.oldPath ?? entry.path),
);

let deletedLines = 0;
for (const line of git(["diff", "--numstat", base, head]).split("\n")) {
  const columns = line.split("\t");
  if (columns.length >= 2 && /^\d+$/.test(columns[1])) {
    deletedLines += Number(columns[1]);
  }
}

const overrideRequested = (process.env.PR_LABELS ?? "")
  .split(",")
  .map((label) => label.trim())
  .includes("maintenance:allow-large-change");
const trustedAuthor = new Set(["OWNER", "MEMBER", "COLLABORATOR"]).has(
  process.env.AUTHOR_ASSOCIATION ?? "",
);
const overrideApproved = profileName !== "legal" && overrideRequested && trustedAuthor;

const critical = [];
const thresholds = [];

for (const requiredPath of profile.requiredPaths) {
  try {
    git(["cat-file", "-e", `${head}:${requiredPath}`]);
  } catch {
    critical.push(`Required path is missing from the proposed tree: ${requiredPath}`);
  }
}

for (const entry of removed) {
  const oldPath = entry.oldPath ?? entry.path;
  if (
    profile.protectedFiles.includes(oldPath) ||
    profile.protectedPrefixes.some((prefix) => oldPath.startsWith(prefix))
  ) {
    critical.push(`Protected path cannot be deleted or renamed: ${oldPath}`);
  }
}

const summary = git(["diff", "--summary", base, head]);
if (/\b(?:120000|160000)\b/.test(summary)) {
  critical.push("Symlink or submodule mode changes are not allowed in this repository.");
}

const removedPercent = baseFiles.length === 0 ? 0 : (removed.length / baseFiles.length) * 100;
if (removed.length > profile.maxRemovedFiles) {
  thresholds.push(
    `Removed ${removed.length} tracked files; limit is ${profile.maxRemovedFiles}.`,
  );
}
if (removedPercent > profile.maxRemovedPercent) {
  thresholds.push(
    `Removal touches ${removedPercent.toFixed(1)}% of the base tree; limit is ${profile.maxRemovedPercent}%.`,
  );
}
if (deletedLines > profile.maxDeletedLines) {
  thresholds.push(
    `Deleted ${deletedLines} text lines; limit is ${profile.maxDeletedLines}.`,
  );
}

const counts = changed.reduce((result, entry) => {
  result[entry.status] = (result[entry.status] ?? 0) + 1;
  return result;
}, {});
console.log(`PR safety guard profile: ${profileName}`);
console.log(`Base: ${base} (${baseFiles.length} tracked files)`);
console.log(`Head: ${head}`);
console.log(`Changes: ${JSON.stringify(counts)}`);
console.log(
  `Removal budget: ${removed.length}/${profile.maxRemovedFiles} files, ` +
    `${removedPercent.toFixed(1)}%/${profile.maxRemovedPercent}%, ` +
    `${deletedLines}/${profile.maxDeletedLines} deleted lines.`,
);

if (overrideApproved) {
  console.log(
    "Trusted contributor applied maintenance:allow-large-change; threshold findings are downgraded.",
  );
} else if (overrideRequested) {
  console.log(
    "Ignoring maintenance:allow-large-change because the PR author is not a trusted collaborator.",
  );
}

for (const finding of thresholds) {
  if (overrideApproved) console.log(`::warning::${finding}`);
  else console.error(`::error::${finding}`);
}
for (const finding of critical) console.error(`::error::${finding}`);

if (critical.length > 0 || (thresholds.length > 0 && !overrideApproved)) {
  console.error("PR safety guard failed. Split the change or restore protected content.");
  process.exit(1);
}

console.log("PR safety guard passed.");
