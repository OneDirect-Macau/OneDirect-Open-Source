import { readdir, readFile } from "node:fs/promises";
import path from "node:path";
import process from "node:process";
import { pathToFileURL } from "node:url";

const ignoredDirectories = new Set([
  ".git",
  ".gradle",
  ".test-dist",
  "build",
  "node_modules",
  "dist",
]);
const ignoredFiles = new Set(["package-lock.json", "pnpm-lock.yaml", "yarn.lock"]);
const allowedExtensions = new Set([
  ".conf",
  ".css",
  ".example",
  ".html",
  ".java",
  ".js",
  ".json",
  ".kt",
  ".kts",
  ".md",
  ".mjs",
  ".plist",
  ".properties",
  ".ps1",
  ".py",
  ".sh",
  ".sql",
  ".svg",
  ".swift",
  ".toml",
  ".ts",
  ".tsx",
  ".txt",
  ".xml",
  ".yaml",
  ".yml",
]);
const forbiddenFileNames = new Set([
  "google-services.json",
  "GoogleService-Info.plist",
  "local.properties",
]);
const forbiddenFileExtensions = new Set([
  ".aab",
  ".apk",
  ".ipa",
  ".jks",
  ".key",
  ".keystore",
  ".mobileprovision",
  ".p12",
  ".pem",
  ".pfx",
]);
const approvedCommunityUrls = [
  "https://whatsapp.com/channel/0029VbE05XjDp2QCXyMP3Y04",
  "https://t.me/+HCNCdc0Kfzg2ZDc1",
];
const approvedStandardIdentifiers = [
  "https://json-schema.org/draft/2020-12/schema",
];

const checks = [
  {
    type: "operational URL",
    pattern: /https?:\/\//giu,
  },
  {
    type: "private or government host",
    pattern: /(?:dsat|mlm)\s*\.\s*com?\s*\.\s*mo|\.gov\s*\.\s*mo/giu,
  },
  {
    type: "IPv4 address",
    pattern: /(?<![\w.])(?:\d{1,3}\.){3}\d{1,3}(?![\w.])/gu,
  },
  {
    type: "suspected cloud token",
    pattern: /(?:AKIA[0-9A-Z]{16}|AIza[0-9A-Za-z_-]{20,}|gh[pousr]_[A-Za-z0-9]{20,}|sk-[A-Za-z0-9_-]{16,})/gu,
  },
  {
    type: "suspected JWT",
    pattern: /eyJ[a-zA-Z0-9_-]{20,}\.[a-zA-Z0-9_-]{10,}/gu,
  },
  {
    type: "non-empty secret assignment",
    pattern: /^[ \t]*(?:ADMIN_PASSWORD|ADMIN_TOKEN|API_KEY|API_SECRET|CLIENT_SECRET|DATABASE_URL|JWT_SECRET|MAPBOX_ACCESS_TOKEN|MAPBOX_SECRET_ACCESS_TOKEN|REDIS_URL|SENTRY_DSN|STRIPE_SECRET_KEY|SUPABASE_ANON_KEY|SUPABASE_SERVICE_ROLE_KEY|SUPABASE_URL|VITE_MAPBOX_ACCESS_TOKEN|VITE_SUPABASE_ANON_KEY)[ \t]*=[ \t]*\S+/dimu,
  },
  {
    type: "hard-coded credential literal",
    pattern: /(?<![a-z0-9_-])(?:api[_-]?key|api[_-]?secret|client[_-]?secret|access[_-]?token|refresh[_-]?token|secret[_-]?key|service[_-]?role[_-]?key)[ \t]*[:=][ \t]*["'][^"'\s]{8,}["']/giu,
  },
  {
    type: "private key block",
    pattern: /-----BEGIN (?:DSA |EC |OPENSSH |RSA )?PRIVATE KEY-----/gu,
  },
  {
    type: "anti-bot or credential header logic",
    pattern: /(?:user-agent\s*[:=]|set-cookie|authorization\s*:\s*bearer)/giu,
  },
  {
    type: "credential transport header",
    pattern: /(?:^|[\s"'`])(?:api-key|x-api-key|x-auth-token|x-client-secret|x-signature|proxy-authorization)\s*[:=]/dimu,
  },
  {
    type: "commercial checkout logic",
    pattern: /(?:^|[^a-z0-9])(?:billing(?:client)?|acknowledgepurchase|consumepurchase|queryproductdetails|productdetails|product[_-]?id|sku(?:details|id)?|donate|donation|donor|sponsor(?:ship)?|捐款|捐贈|付費|收費|贊助|金額級距|licen[cs]e tester)(?=$|[^a-z0-9])/giu,
  },
  {
    type: "local absolute path",
    pattern: /(?:[A-Za-z]:\\|(?<![\w])[/](?:Users|home|workspace|private|var|tmp)[/])/gu,
  },
];

export function findSensitivePathFinding(relative) {
  const normalized = relative.replaceAll("\\", "/");
  const baseName = path.posix.basename(normalized);
  const extension = path.posix.extname(baseName).toLowerCase();
  if (
    forbiddenFileNames.has(baseName) ||
    forbiddenFileExtensions.has(extension) ||
    (baseName === ".env" ||
      (baseName.startsWith(".env.") && baseName !== ".env.example"))
  ) {
    return `${normalized}: forbidden secret-bearing file`;
  }
  return null;
}

export function stripAllowedIdentifiers(content) {
  return content.replace(
    /http:\/\/www\.w3\.org\/(?:2000\/svg|1999\/xlink)/gu,
    "",
  ).replaceAll(
    approvedCommunityUrls[0],
    "",
  ).replaceAll(
    approvedCommunityUrls[1],
    "",
  ).replaceAll(
    approvedStandardIdentifiers[0],
    "",
  );
}

export function findSanitizationFindings(relative, content) {
  const scannedContent = stripAllowedIdentifiers(content);
  const findings = [];

  for (const check of checks) {
    check.pattern.lastIndex = 0;
    if (check.pattern.test(scannedContent)) {
      findings.push(`${relative}: ${check.type}`);
    }
  }

  return findings;
}

async function collectFiles(directory) {
  const entries = await readdir(directory, { withFileTypes: true });
  const files = [];

  for (const entry of entries) {
    if (entry.isDirectory() && ignoredDirectories.has(entry.name)) continue;
    if (entry.isSymbolicLink()) continue;
    const absolute = path.join(directory, entry.name);
    if (entry.isDirectory()) {
      files.push(...(await collectFiles(absolute)));
      continue;
    }
    if (ignoredFiles.has(entry.name)) continue;
    const extension = path.extname(entry.name).toLowerCase();
    const secretBearingName =
      forbiddenFileNames.has(entry.name) ||
      forbiddenFileExtensions.has(extension) ||
      entry.name === ".env" ||
      (entry.name.startsWith(".env.") && entry.name !== ".env.example");
    if (!secretBearingName && !allowedExtensions.has(extension)) continue;
    files.push(absolute);
  }

  return files;
}

async function main() {
  const root = process.cwd();
  const scannerPath = path.join(root, "scripts", "sanitize-check.mjs");
  const files = await collectFiles(root);
  const findings = [];

  for (const file of files) {
    if (file === scannerPath) continue;
    const relative = path.relative(root, file);
    const sensitivePathFinding = findSensitivePathFinding(relative);
    if (sensitivePathFinding) {
      findings.push(sensitivePathFinding);
      continue;
    }
    const content = await readFile(file, "utf8");
    findings.push(...findSanitizationFindings(relative, content));
  }

  if (findings.length > 0) {
    console.error("Sanitization check failed:");
    for (const finding of findings) console.error(`- ${finding}`);
    process.exitCode = 1;
  } else {
    console.log(`Sanitization check passed for ${files.length} files.`);
  }
}

if (
  process.argv[1] &&
  import.meta.url === pathToFileURL(path.resolve(process.argv[1])).href
) {
  await main();
}
