import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";
import express from "express";
import type {
  MppArtifact,
  OptionsProfileEntry,
  PatchesBundleMeta,
  PatchesListManifest,
  PatchingResult,
  ProductCatalog,
  SettingsTextResponse,
  VersionBindings,
} from "./src/types/pixelboard.ts";

const ROOT = process.cwd();
const PORT = Number(process.env.PORT) || 3000;
const HOST = "0.0.0.0";

const ALLOWED_DISPLAY_NAMES = new Set([
  "PixelBoard",
  "Gboard",
  "Gboard Dev",
  "Gboard Patches",
  "Gboard Mod",
]);

const SHA256_HEX_RE = /^[0-9A-Fa-f]{64}$/;

function readJsonFile<T>(relPath: string): T {
  const fullPath = path.join(ROOT, relPath);
  const raw = fs.readFileSync(fullPath, "utf-8");
  return JSON.parse(raw) as T;
}

function readGradleVersion(): string {
  try {
    const props = fs.readFileSync(
      path.join(ROOT, "pixelboard-patches/gradle.properties"),
      "utf-8"
    );
    const match = props.match(/^version\s*=\s*(.+)$/m);
    return match ? match[1].trim() : "1.4.1";
  } catch {
    return "1.4.1";
  }
}

function decodeXmlEntities(text: string): string {
  return text
    .replace(/&amp;/g, "&")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&quot;/g, '"')
    .replace(/&apos;/g, "'")
    .replace(/\\n/g, "\n")
    .replace(/\\'/g, "'")
    .replace(/\\\?/g, "?");
}

function parseSettingsTextXml(): SettingsTextResponse {
  const xmlPath = path.join(
    ROOT,
    "pixelboard-patches/extensions/extension/src/main/settings-text/gboard_settings_text.xml"
  );
  const xml = fs.readFileSync(xmlPath, "utf-8");

  const localesMatch = xml.match(/<settings-text\s+locales="([^"]+)"/);
  const locales = localesMatch
    ? localesMatch[1].trim().split(/\s+/).filter(Boolean)
    : ["en"];

  const strings: Record<string, Record<string, string>> = {};
  const plurals: Record<string, Record<string, Record<string, string>>> = {};

  const parseTranslations = (block: string): Record<string, string> => {
    const map: Record<string, string> = {};
    const tRegex =
      /<translation\s+locale="([^"]+)"(?:\s*\/>|>([\s\S]*?)<\/translation>)/g;
    let m: RegExpExecArray | null;
    while ((m = tRegex.exec(block)) !== null) {
      const locale = m[1];
      const val = m[2] !== undefined ? decodeXmlEntities(m[2]) : "";
      if (val.trim().length > 0) {
        map[locale] = val;
      }
    }
    const enFallback = map.en ?? "";
    const resolved: Record<string, string> = {};
    for (const loc of locales) {
      resolved[loc] = map[loc] ?? enFallback;
    }
    return resolved;
  };

  const stringBlockRegex =
    /<string\s+name="([^"]+)"[^>]*>([\s\S]*?)<\/string>/g;
  let sMatch: RegExpExecArray | null;
  while ((sMatch = stringBlockRegex.exec(xml)) !== null) {
    const name = sMatch[1];
    strings[name] = parseTranslations(sMatch[2]);
  }

  const pluralsBlockRegex =
    /<plurals\s+name="([^"]+)"[^>]*>([\s\S]*?)<\/plurals>/g;
  let pMatch: RegExpExecArray | null;
  while ((pMatch = pluralsBlockRegex.exec(xml)) !== null) {
    const name = pMatch[1];
    const quantities: Record<string, Record<string, string>> = {};
    const itemRegex =
      /<item\s+quantity="([^"]+)"[^>]*>([\s\S]*?)<\/item>/g;
    let iMatch: RegExpExecArray | null;
    while ((iMatch = itemRegex.exec(pMatch[2])) !== null) {
      quantities[iMatch[1]] = parseTranslations(iMatch[2]);
    }
    plurals[name] = quantities;
  }

  return { locales, strings, plurals };
}

function listMppArtifacts(): MppArtifact[] {
  const patchesDir = path.join(ROOT, "patches");
  if (!fs.existsSync(patchesDir)) {
    return [];
  }
  const files = fs
    .readdirSync(patchesDir)
    .filter((f) => f.endsWith(".mpp"))
    .sort((a, b) => {
      if (a === "PixelBoard.mpp") return -1;
      if (b === "PixelBoard.mpp") return 1;
      return b.localeCompare(a, undefined, { numeric: true });
    });

  return files.map((fileName) => {
    const fullPath = path.join(patchesDir, fileName);
    const buf = fs.readFileSync(fullPath);
    const sha256 = crypto.createHash("sha256").update(buf).digest("hex");
    return {
      fileName,
      sizeBytes: buf.byteLength,
      sha256,
      isLatestAlias: fileName === "PixelBoard.mpp",
    };
  });
}

let cachedSettingsText: SettingsTextResponse | null = null;
let cachedArtifacts: MppArtifact[] | null = null;

function getOverviewData() {
  const patchesList = readJsonFile<PatchesListManifest>("patches-list.json");
  const patchesBundle = readJsonFile<PatchesBundleMeta>("patches-bundle.json");
  const defaultOptions = readJsonFile<OptionsProfileEntry[]>("options.json");
  const productCatalog = readJsonFile<ProductCatalog>(
    "pixelboard-patches/patches/src/main/resources/gboard/gboard-port-product-catalog.json"
  );
  const versionBindings = readJsonFile<VersionBindings>(
    "pixelboard-patches/patches/src/main/resources/gboard/gboard-version-bindings.json"
  );

  let lastPatchingResult: PatchingResult | null = null;
  try {
    lastPatchingResult = readJsonFile<PatchingResult>(
      "output/patching-result.json"
    );
  } catch {
    lastPatchingResult = null;
  }

  if (!cachedArtifacts) {
    cachedArtifacts = listMppArtifacts();
  }

  const versionSet = new Set<string>();
  for (const patch of patchesList.patches) {
    const versions =
      patch.compatiblePackages["com.google.android.inputmethod.latin"] ?? [];
    for (const v of versions) {
      versionSet.add(v);
    }
  }

  return {
    projectVersion: readGradleVersion(),
    patchesList,
    patchesBundle,
    defaultOptions,
    lastPatchingResult,
    productCatalog,
    versionBindings,
    artifacts: cachedArtifacts,
    targetVersions: Array.from(versionSet),
    requiredReleaseChecks: [
      "gradle-tests",
      "fresh-install",
      "upgrade",
      "rambler-dictation",
      "whatsapp-search",
      "clipboard",
      "keyboard-and-launcher",
    ],
  };
}

async function startServer() {
  const app = express();
  app.use(express.json({ limit: "1mb" }));

  // Serve repository images (app icon, showcase, badges)
  app.use("/docs", express.static(path.join(ROOT, "docs")));

  app.get("/api/overview", (_req, res) => {
    try {
      res.json(getOverviewData());
    } catch (error) {
      res.status(500).json({
        error:
          error instanceof Error
            ? error.message
            : "Failed to read PixelBoard repository metadata",
      });
    }
  });

  app.get("/api/settings-text", (_req, res) => {
    try {
      if (!cachedSettingsText) {
        cachedSettingsText = parseSettingsTextXml();
      }
      res.json(cachedSettingsText);
    } catch (error) {
      res.status(500).json({
        error:
          error instanceof Error
            ? error.message
            : "Failed to parse gboard_settings_text.xml",
      });
    }
  });

  app.get("/api/release-notes", (_req, res) => {
    try {
      const markdown = fs.readFileSync(
        path.join(ROOT, "RELEASE_NOTES.md"),
        "utf-8"
      );
      res.json({ markdown });
    } catch (error) {
      res.status(500).json({
        error:
          error instanceof Error
            ? error.message
            : "Failed to read RELEASE_NOTES.md",
      });
    }
  });

  app.post("/api/validate-options", (req, res) => {
    try {
      const body = req.body as {
        targetVersion?: string;
        enabledPatches?: Record<string, boolean>;
        appDisplayName?: string;
        signingCertificateSha256?: string;
      };

      const overview = getOverviewData();
      const targetVersion =
        body.targetVersion ||
        overview.targetVersions[overview.targetVersions.length - 1] ||
        "18.8.3.1022711984-release-arm64-v8a";
      const enabledPatches = body.enabledPatches ?? {};
      const appDisplayName = (body.appDisplayName ?? "PixelBoard").trim();
      const certRaw = (body.signingCertificateSha256 ?? "").trim();

      const errors: string[] = [];
      const warnings: string[] = [];

      // Validate Package Rename options matching GboardPatchRegistry.kt
      if (enabledPatches["Package Rename"]) {
        if (!appDisplayName || !ALLOWED_DISPLAY_NAMES.has(appDisplayName)) {
          errors.push(
            `Invalid app_display_name "${appDisplayName}". Allowed values: ${Array.from(ALLOWED_DISPLAY_NAMES).join(", ")}.`
          );
        }
        if (certRaw.length > 0 && !SHA256_HEX_RE.test(certRaw)) {
          errors.push(
            "signing_certificate_sha256 must be blank or a 64-character hexadecimal SHA-256 digest."
          );
        }
        if (
          certRaw.length === 0 &&
          (targetVersion.startsWith("18.6.10") ||
            targetVersion.startsWith("18.8.3"))
        ) {
          warnings.push(
            "signing_certificate_sha256 left blank — on-device Morphe Manager signing allowance will be emitted at startup; ./build.sh populates this automatically from your keystore."
          );
        }
      }

      // Check build.sh required patches (lines 337-344)
      const requiredPatches = [
        "Advanced Voice Typing",
        "AI Writing Tools",
        "Package Rename",
      ];
      const appliedPatches: PatchingResult["appliedPatches"] = [];
      const failedPatches: string[] = [];

      for (const patchDef of overview.patchesList.patches) {
        const isEnabled = Boolean(enabledPatches[patchDef.name]);
        if (!isEnabled) continue;

        const compat =
          patchDef.compatiblePackages["com.google.android.inputmethod.latin"] ??
          [];
        if (!compat.includes(targetVersion)) {
          failedPatches.push(patchDef.name);
          warnings.push(
            `Patch "${patchDef.name}" does not target Gboard ${targetVersion} (note: Signature Bypass is omitted on 18.6.10 and 18.8.3).`
          );
          continue;
        }

        if (patchDef.name === "Package Rename") {
          const opts: Array<{ key: string; value: string }> = [
            { key: "app_display_name", value: appDisplayName },
          ];
          if (certRaw.length > 0) {
            opts.push({
              key: "signing_certificate_sha256",
              value: certRaw.toLowerCase(),
            });
          }
          appliedPatches.push({ name: patchDef.name, options: opts });
        } else {
          appliedPatches.push({ name: patchDef.name });
        }
      }

      const appliedNames = new Set(appliedPatches.map((p) => p.name));
      const missingRequired = requiredPatches.filter(
        (reqPatch) => !appliedNames.has(reqPatch)
      );
      if (missingRequired.length > 0) {
        errors.push(
          `build.sh verification requires: ${missingRequired.join(", ")}.`
        );
      }

      const normalizedEntry: OptionsProfileEntry = {
        patches: {
          "Advanced Voice Typing": {
            enabled: Boolean(enabledPatches["Advanced Voice Typing"]),
          },
          "AI Writing Tools": {
            enabled: Boolean(enabledPatches["AI Writing Tools"]),
          },
          "Add Gboard Signature Bypass": {
            enabled: Boolean(enabledPatches["Add Gboard Signature Bypass"]),
          },
          "Package Rename": {
            enabled: Boolean(enabledPatches["Package Rename"]),
            options: {
              app_display_name: appDisplayName,
              ...(certRaw.length > 0
                ? { signing_certificate_sha256: certRaw.toLowerCase() }
                : {}),
            },
          },
        },
      };

      const valid = errors.length === 0 && failedPatches.length === 0;
      const simulatedPatchingResult: PatchingResult = {
        packageName: "com.google.android.inputmethod.latin",
        packageVersion: targetVersion,
        patchingSteps: [
          { step: "PATCHING", success: failedPatches.length === 0 },
          { step: "REBUILDING", success: valid },
          { step: "SIGNING", success: valid },
        ],
        appliedPatches,
        failedPatches,
      };

      res.json({
        valid,
        errors,
        warnings,
        normalizedOptions: [normalizedEntry],
        simulatedPatchingResult,
      });
    } catch (error) {
      res.status(400).json({
        error:
          error instanceof Error ? error.message : "Validation request failed",
      });
    }
  });

  if (process.env.NODE_ENV !== "production") {
    const { createServer: createViteServer } = await import("vite");
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: "spa",
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.join(ROOT, "dist");
    app.use(express.static(distDir));
    app.use((_req, res) => {
      res.sendFile(path.join(distDir, "index.html"));
    });
  }

  app.listen(PORT, HOST, () => {
    console.log(`PixelBoard Studio running at http://${HOST}:${PORT}`);
  });
}

startServer().catch((err) => {
  console.error("Failed to start server:", err);
  process.exit(1);
});
