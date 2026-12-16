import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";
import { FREQUENT_COUNTRIES, SUPPORTED_COUNTRIES } from "@/lib/countries";
import { TERMS_VERSION } from "@/lib/legal";

/*
 * Values this app shares with the API and the dealer app in the same repository. Each side reads
 * its own copy at runtime; these tests fail the moment one copy moves without the others.
 */
const repo = resolve(__dirname, "../../../..");
const read = (path: string) => readFileSync(resolve(repo, path), "utf8");

describe("contracts with the API and the dealer app", () => {
  it("offers exactly the countries the API accepts", () => {
    const java = read(
      "services/api/src/main/java/com/autolendio/autolendio_analytics/domain/model/transport/SupportedCountries.java",
    );
    const block = java.slice(java.indexOf("Set.of("), java.indexOf(");", java.indexOf("Set.of(")));
    const apiCodes = [...block.matchAll(/"([A-Z]{2})"/g)].map((m) => m[1]).sort();
    expect([...SUPPORTED_COUNTRIES].sort()).toEqual(apiCodes);
    expect(new Set(SUPPORTED_COUNTRIES).size).toBe(SUPPORTED_COUNTRIES.length);
    for (const code of FREQUENT_COUNTRIES) expect(SUPPORTED_COUNTRIES).toContain(code);
  });

  it("accepts the same terms version as the API and the dealer app", () => {
    const yml = read("services/api/src/main/resources/application.yml");
    expect(yml).toMatch(new RegExp(`legal-terms-version: \\$\\{APP_LEGAL_TERMS_VERSION:${TERMS_VERSION}\\}`));
    expect(read("apps/dealer/src/lib/legal.ts")).toContain(`TERMS_VERSION = '${TERMS_VERSION}'`);
  });
});
