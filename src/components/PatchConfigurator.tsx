import React, { useEffect, useState } from "react";
import {
  AlertTriangle,
  CheckCircle2,
  Copy,
  Download,
  FileCode2,
  Play,
  ShieldAlert,
} from "lucide-react";
import type {
  PixelBoardOverviewResponse,
  ValidationResult,
} from "../types/pixelboard";

interface PatchConfiguratorProps {
  overview: PixelBoardOverviewResponse;
}

export const PatchConfigurator: React.FC<PatchConfiguratorProps> = ({
  overview,
}) => {
  const defaultEntry = overview.defaultOptions[0]?.patches ?? {};
  const [targetVersion, setTargetVersion] = useState(
    overview.targetVersions[overview.targetVersions.length - 1] ??
      "18.8.3.1022711984-release-arm64-v8a"
  );
  const [enabledPatches, setEnabledPatches] = useState<Record<string, boolean>>(
    () => {
      const initial: Record<string, boolean> = {};
      for (const patch of overview.patchesList.patches) {
        initial[patch.name] =
          defaultEntry[patch.name]?.enabled ?? patch.use ?? true;
      }
      return initial;
    }
  );
  const [appDisplayName, setAppDisplayName] = useState(
    defaultEntry["Package Rename"]?.options?.app_display_name ?? "PixelBoard"
  );
  const [signingCertificateSha256, setSigningCertificateSha256] = useState("");
  const [validation, setValidation] = useState<ValidationResult | null>(null);
  const [validating, setValidating] = useState(false);
  const [copied, setCopied] = useState(false);

  const runValidation = async () => {
    setValidating(true);
    try {
      const res = await fetch("/api/validate-options", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          targetVersion,
          enabledPatches,
          appDisplayName,
          signingCertificateSha256,
        }),
      });
      const data = (await res.json()) as ValidationResult;
      setValidation(data);
    } finally {
      setValidating(false);
    }
  };

  useEffect(() => {
    void runValidation();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [targetVersion, enabledPatches, appDisplayName, signingCertificateSha256]);

  const optionsJsonText = JSON.stringify(
    validation?.normalizedOptions ?? overview.defaultOptions,
    null,
    4
  );

  const copyOptions = async () => {
    await navigator.clipboard.writeText(optionsJsonText);
    setCopied(true);
    setTimeout(() => setCopied(false), 1500);
  };

  const downloadOptions = () => {
    const blob = new Blob([optionsJsonText + "\n"], {
      type: "application/json",
    });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "options.json";
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* Left: Patch Selection & Options */}
        <div className="space-y-4 lg:col-span-7">
          <div className="rounded-2xl border border-[#0F172A]/10 bg-white p-5 shadow-xs dark:border-white/10 dark:bg-[#161B22]">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h2 className="text-base font-semibold">
                  Morphe Patch Selection &amp; Compatibility
                </h2>
                <p className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                  Target Package: com.google.android.inputmethod.latin →
                  com.akshaykadam.pixelboard
                </p>
              </div>
              <select
                aria-label="Target Gboard version"
                value={targetVersion}
                onChange={(e) => setTargetVersion(e.target.value)}
                className="rounded-xl border border-[#0F172A]/15 bg-[#F5F7FB] px-3 py-1.5 font-mono text-xs text-[#101828] dark:border-white/15 dark:bg-[#0F1217] dark:text-[#F3F5F8]"
              >
                {overview.targetVersions.map((ver) => (
                  <option key={ver} value={ver}>
                    {ver}
                  </option>
                ))}
              </select>
            </div>

            <div className="mt-4 space-y-3">
              {overview.patchesList.patches.map((patch) => {
                const compat =
                  patch.compatiblePackages[
                    "com.google.android.inputmethod.latin"
                  ] ?? [];
                const isCompatible = compat.includes(targetVersion);
                const enabled = Boolean(enabledPatches[patch.name]);
                const catalogFeature = overview.productCatalog.features.find(
                  (f) => f.public_patch_name === patch.name
                );

                return (
                  <div
                    key={patch.name}
                    className={`rounded-xl border p-4 transition ${
                      enabled
                        ? "border-[#1A73E8]/40 bg-[#F7F9FC] dark:border-[#8AB4F8]/40 dark:bg-[#111A2A]"
                        : "border-[#0F172A]/10 bg-white dark:border-white/10 dark:bg-[#161B22]"
                    }`}
                  >
                    <div className="flex items-start justify-between gap-3">
                      <div>
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="text-sm font-semibold">
                            {patch.name}
                          </span>
                          <span
                            className={`rounded-md px-2 py-0.5 text-[11px] font-medium ${
                              isCompatible
                                ? "bg-emerald-500/15 text-emerald-700 dark:text-emerald-300"
                                : "bg-amber-500/15 text-amber-700 dark:text-amber-300"
                            }`}
                          >
                            {isCompatible
                              ? "Compatible"
                              : "Unsupported on selected version"}
                          </span>
                        </div>
                        <p className="mt-1 text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                          {patch.description}
                        </p>
                      </div>
                      <input
                        type="checkbox"
                        checked={enabled}
                        onChange={(e) =>
                          setEnabledPatches((prev) => ({
                            ...prev,
                            [patch.name]: e.target.checked,
                          }))
                        }
                        aria-label={`Toggle ${patch.name}`}
                        className="mt-1 h-4 w-4 accent-[#1A73E8]"
                      />
                    </div>

                    {catalogFeature && (
                      <div className="mt-3 border-t border-[#0F172A]/10 pt-2.5 text-[11px] text-[#5F6B7A] dark:border-white/10 dark:text-[#AAB3C0]">
                        <span className="font-semibold">Catalog scope:</span>{" "}
                        {catalogFeature.migration_scope} ·{" "}
                        {catalogFeature.contributions.length} contribution(s)
                        {catalogFeature.contributions.some(
                          (c) => c.runtime_calls.length > 0
                        ) && (
                          <div className="mt-1 flex flex-wrap gap-1">
                            {catalogFeature.contributions
                              .flatMap((c) => c.runtime_calls)
                              .slice(0, 4)
                              .map((call) => (
                                <code
                                  key={call}
                                  className="rounded bg-black/5 px-1.5 py-0.5 font-mono text-[10px] dark:bg-white/10"
                                >
                                  {call}
                                </code>
                              ))}
                          </div>
                        )}
                      </div>
                    )}

                    {patch.name === "Package Rename" && enabled && (
                      <div className="mt-3 grid grid-cols-1 gap-3 border-t border-[#0F172A]/10 pt-3 sm:grid-cols-2 dark:border-white/10">
                        <label className="block text-xs">
                          <span className="font-medium">
                            App Name (app_display_name)
                          </span>
                          <select
                            value={appDisplayName}
                            onChange={(e) => setAppDisplayName(e.target.value)}
                            className="mt-1 w-full rounded-lg border border-[#0F172A]/15 bg-white px-2.5 py-1.5 text-xs dark:border-white/15 dark:bg-[#0F1217]"
                          >
                            {Object.keys(
                              patch.options.find(
                                (o) => o.key === "app_display_name"
                              )?.values ?? { PixelBoard: "PixelBoard" }
                            ).map((name) => (
                              <option key={name} value={name}>
                                {name}
                              </option>
                            ))}
                          </select>
                        </label>
                        <label className="block text-xs">
                          <span className="font-medium">
                            Signing certificate SHA-256 (optional)
                          </span>
                          <input
                            type="text"
                            value={signingCertificateSha256}
                            onChange={(e) =>
                              setSigningCertificateSha256(e.target.value)
                            }
                            placeholder="64 hex chars or leave blank"
                            className="mt-1 w-full rounded-lg border border-[#0F172A]/15 bg-white px-2.5 py-1.5 font-mono text-xs dark:border-white/15 dark:bg-[#0F1217]"
                          />
                        </label>
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          </div>

          {/* Version Bindings Schema Card */}
          <div className="rounded-2xl border border-[#0F172A]/10 bg-white p-5 shadow-xs dark:border-white/10 dark:bg-[#161B22]">
            <div className="flex items-center gap-2 text-sm font-semibold">
              <FileCode2 className="h-4 w-4 text-[#1A73E8] dark:text-[#8AB4F8]" />
              <span>
                Target Version Bindings ({overview.versionBindings.target_version}
                )
              </span>
            </div>
            <p className="mt-1 text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
              From{" "}
              <code className="font-mono">gboard-version-bindings.json</code> ·
              Profile v{overview.versionBindings.profile_version}
            </p>
            <div className="mt-3 grid grid-cols-1 gap-2 sm:grid-cols-2">
              {Object.entries(overview.versionBindings.bindings).map(
                ([key, b]) => (
                  <div
                    key={key}
                    className="rounded-xl border border-[#0F172A]/10 bg-[#F5F7FB] p-3 text-xs dark:border-white/10 dark:bg-[#0F1217]"
                  >
                    <div className="flex items-center justify-between font-mono font-semibold">
                      <span>{key}</span>
                      <span className="text-[#1A73E8] dark:text-[#8AB4F8]">
                        {(b.confidence * 100).toFixed(0)}%
                      </span>
                    </div>
                    <div className="mt-1 font-mono text-[11px] text-[#5F6B7A] dark:text-[#AAB3C0]">
                      {b.class_type}→{b.method_name ?? b.field_name}
                      {b.kind === "method"
                        ? `(${(b.parameter_types ?? []).join("")})${b.return_type}`
                        : `:${b.field_type}`}
                    </div>
                  </div>
                )
              )}
            </div>
          </div>
        </div>

        {/* Right: Live options.json + build.sh Verification */}
        <div className="space-y-4 lg:col-span-5">
          <div className="rounded-2xl border border-[#0F172A]/10 bg-white p-5 shadow-xs dark:border-white/10 dark:bg-[#161B22]">
            <div className="flex items-center justify-between">
              <h3 className="text-sm font-semibold">
                build.sh Pre-Flight Verification
              </h3>
              <button
                type="button"
                onClick={runValidation}
                disabled={validating}
                className="inline-flex items-center gap-1 rounded-lg bg-[#1A73E8] px-3 py-1.5 text-xs font-semibold text-white hover:opacity-90 dark:bg-[#8AB4F8] dark:text-[#0F1217]"
              >
                <Play className="h-3.5 w-3.5" />
                Validate
              </button>
            </div>

            {validation && (
              <div className="mt-3 space-y-2.5 text-xs">
                <div
                  className={`flex items-center gap-2 rounded-xl p-3 font-medium ${
                    validation.valid
                      ? "bg-emerald-500/10 text-emerald-700 dark:text-emerald-300"
                      : "bg-red-500/10 text-red-700 dark:text-red-300"
                  }`}
                >
                  {validation.valid ? (
                    <CheckCircle2 className="h-4 w-4 shrink-0" />
                  ) : (
                    <ShieldAlert className="h-4 w-4 shrink-0" />
                  )}
                  <span>
                    {validation.valid
                      ? `All required patches verified for Gboard ${targetVersion}`
                      : "Patch configuration failed pre-flight checks"}
                  </span>
                </div>

                {validation.errors.map((err, i) => (
                  <div
                    key={i}
                    className="rounded-lg bg-red-500/10 px-3 py-2 text-red-700 dark:text-red-300"
                  >
                    {err}
                  </div>
                ))}

                {validation.warnings.map((warn, i) => (
                  <div
                    key={i}
                    className="flex items-start gap-2 rounded-lg bg-[#FEF3C7] px-3 py-2 text-[#92400E] dark:bg-[#3F2D16] dark:text-[#FCD34D]"
                  >
                    <AlertTriangle className="mt-0.5 h-3.5 w-3.5 shrink-0" />
                    <span>{warn}</span>
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="rounded-2xl border border-[#0F172A]/10 bg-white p-5 shadow-xs dark:border-white/10 dark:bg-[#161B22]">
            <div className="mb-3 flex items-center justify-between">
              <span className="font-mono text-xs font-semibold">
                options.json
              </span>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={copyOptions}
                  className="inline-flex items-center gap-1 rounded-lg border border-[#0F172A]/15 px-2.5 py-1 text-xs font-medium hover:bg-[#F5F7FB] dark:border-white/15 dark:hover:bg-[#121821]"
                >
                  <Copy className="h-3.5 w-3.5" />
                  {copied ? "Copied" : "Copy"}
                </button>
                <button
                  type="button"
                  onClick={downloadOptions}
                  className="inline-flex items-center gap-1 rounded-lg border border-[#0F172A]/15 px-2.5 py-1 text-xs font-medium hover:bg-[#F5F7FB] dark:border-white/15 dark:hover:bg-[#121821]"
                >
                  <Download className="h-3.5 w-3.5" />
                  Export
                </button>
              </div>
            </div>
            <pre className="max-h-72 overflow-auto rounded-xl bg-[#0F1217] p-3.5 font-mono text-xs text-[#E5E7EB]">
              {optionsJsonText}
            </pre>
          </div>
        </div>
      </div>
    </div>
  );
};
