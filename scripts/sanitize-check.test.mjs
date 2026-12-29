import assert from "node:assert/strict";
import test from "node:test";
import {
  findSanitizationFindings,
  findSensitivePathFinding,
} from "./sanitize-check.mjs";

test("allows the JSON Schema 2020-12 meta-schema identifier", () => {
  const findings = findSanitizationFindings(
    "schemas/catalog.schema.json",
    JSON.stringify({
      $schema: "https://json-schema.org/draft/2020-12/schema",
    }),
  );

  assert.deepEqual(findings, []);
});

test("still rejects unapproved operational URLs", () => {
  const unapprovedUrl = ["https:", "", "example.invalid", "eta"].join("/");
  const findings = findSanitizationFindings(
    "src/endpoint.ts",
    `const endpoint = "${unapprovedUrl}";\n`,
  );

  assert.deepEqual(findings, ["src/endpoint.ts: operational URL"]);
});

test("rejects commercial checkout identifiers in Kotlin source", () => {
  const checkoutIdentifier =
    `${["bil", "ling"].join("")}${"client"}-checkout`;
  const findings = findSanitizationFindings(
    "kit-core/src/main/kotlin/Checkout.kt",
    `const val provider = "${checkoutIdentifier}"\n`,
  );

  assert.deepEqual(findings, [
    "kit-core/src/main/kotlin/Checkout.kt: commercial checkout logic",
  ]);
});

test("rejects local absolute paths in source comments", () => {
  const localPath = ["", "home", "sample", "project", "secret.txt"].join("/");
  const findings = findSanitizationFindings(
    "kit-core/src/main/kotlin/Config.kt",
    `// source: ${localPath}\n`,
  );

  assert.deepEqual(findings, [
    "kit-core/src/main/kotlin/Config.kt: local absolute path",
  ]);
});

test("rejects hard-coded credential literals without echoing their value", () => {
  const credentialName = ["api", "key"].join("_");
  const credentialValue = ["example", "credential", "value"].join("-");
  const findings = findSanitizationFindings(
    "kit-core/src/main/kotlin/Config.kt",
    `const val ${credentialName} = "${credentialValue}"\n`,
  );

  assert.deepEqual(findings, [
    "kit-core/src/main/kotlin/Config.kt: hard-coded credential literal",
  ]);
});

test("rejects private key blocks and credential transport headers", () => {
  const privateKeyMarker = ["-----BEGIN", "PRIVATE KEY-----"].join(" ");
  const headerName = ["x", "api", "key"].join("-");
  const findings = findSanitizationFindings(
    "host/config.toml",
    `${headerName} = "redacted"\n${privateKeyMarker}\n`,
  );

  assert.deepEqual(findings, [
    "host/config.toml: private key block",
    "host/config.toml: credential transport header",
  ]);
});

test("rejects secret-bearing filenames and signing artifacts", () => {
  assert.equal(
    findSensitivePathFinding("android/local.properties"),
    "android/local.properties: forbidden secret-bearing file",
  );
  assert.equal(
    findSensitivePathFinding(".env.local"),
    ".env.local: forbidden secret-bearing file",
  );
  assert.equal(
    findSensitivePathFinding("release/signing.keystore"),
    "release/signing.keystore: forbidden secret-bearing file",
  );
  assert.equal(findSensitivePathFinding(".env.example"), null);
  assert.equal(findSensitivePathFinding("kit-core/src/main/kotlin/Config.kt"), null);
});
