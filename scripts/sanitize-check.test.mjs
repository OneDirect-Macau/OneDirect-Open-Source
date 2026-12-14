import assert from "node:assert/strict";
import test from "node:test";
import { findSanitizationFindings } from "./sanitize-check.mjs";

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
