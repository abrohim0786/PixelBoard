import React, { useState } from "react";
import {
  CheckCircle2,
  Copy,
  FileArchive,
  FileText,
  PackageCheck,
  ShieldCheck,
} from "lucide-react";
import type { PixelBoardOverviewResponse } from "../types/pixelboard";

interface ReleaseArtifactsViewProps {
  overview: PixelBoardOverviewResponse;
  releaseNotesMarkdown: string;
}

function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  const kb = bytes / 1024;
  if (kb < 1024) return `${kb.toFixed(1)} KB`;
  return `${(kb / 1024).toFixed(2)} MB`;
}

export const ReleaseArtifactsView: React.FC<ReleaseArtifactsViewProps> = ({
  overview,
  releaseNotesMarkdown,
}) => {
  const [copiedHash, setCopiedHash] = useState<string | null>(null);

  const copyText = async (val: string) => {
    await navigator.clipboard.writeText(val);
    setCopiedHash(val);
    setTimeout(() => setCopiedHash(null), 1500);
  };

  return (
    <div className="space-y-6">
      {/* Top Row: Latest Patching Result + Release Verification Checks */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <div className="rounded-2xl border border-[#0F172A]/10 bg-white p-5 shadow-xs dark:border-white/10 dark:bg-[#161B22]">
          <div className="flex items-center gap-2 text-sm font-semibold">
            <PackageCheck className="h-4 w-4 text-[#1A73E8] dark:text-[#8AB4F8]" />
            <span>Latest Build Report (output/patching-result.json)</span>
          </div>
          {overview.lastPatchingResult ? (
            <div className="mt-3 space-y-3 text-xs">
              <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl bg-[#F5F7FB] px-3 py-2.5 dark:bg-[#0F1217]">
                <span className="text-[#5F6B7A] dark:text-[#AAB3C0]">
                  Target Base
                </span>
                <span className="font-mono font-semibold">
                  {overview.lastPatchingResult.packageName} @{" "}
                  {overview.lastPatchingResult.packageVersion}
                </span>
              </div>

              <div className="grid grid-cols-3 gap-2">
                {overview.lastPatchingResult.patchingSteps.map((step) => (
                  <div
                    key={step.step}
                    className={`flex items-center justify-center gap-1.5 rounded-xl px-2.5 py-2 font-mono text-[11px] font-semibold ${
                      step.success
                        ? "bg-emerald-500/10 text-emerald-700 dark:text-emerald-300"
                        : "bg-red-500/10 text-red-700 dark:text-red-300"
                    }`}
                  >
                    <CheckCircle2 className="h-3.5 w-3.5" />
                    <span>{step.step}</span>
                  </div>
                ))}
              </div>

              <div className="space-y-1.5">
                <div className="font-semibold text-[#5F6B7A] dark:text-[#AAB3C0]">
                  Applied Patches ({overview.lastPatchingResult.appliedPatches.length})
                </div>
                {overview.lastPatchingResult.appliedPatches.map((p) => (
                  <div
                    key={p.name}
                    className="rounded-xl border border-[#0F172A]/10 px-3 py-2 dark:border-white/10"
                  >
                    <div className="font-medium">{p.name}</div>
                    {p.options && p.options.length > 0 && (
                      <div className="mt-1 space-y-0.5 font-mono text-[11px] text-[#5F6B7A] dark:text-[#AAB3C0]">
                        {p.options.map((o) => (
                          <div key={o.key} className="truncate">
                            {o.key}: {o.value}
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                ))}
              </div>
            </div>
          ) : (
            <p className="mt-3 text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
              No patching-result.json found in output/.
            </p>
          )}
        </div>

        <div className="rounded-2xl border border-[#0F172A]/10 bg-white p-5 shadow-xs dark:border-white/10 dark:bg-[#161B22]">
          <div className="flex items-center gap-2 text-sm font-semibold">
            <ShieldCheck className="h-4 w-4 text-[#1A73E8] dark:text-[#8AB4F8]" />
            <span>Morphe Bundle &amp; Release Gate</span>
          </div>
          <div className="mt-3 space-y-3 text-xs">
            <div className="rounded-xl bg-[#EEF3FB] p-3 dark:bg-[#121821]">
              <div className="flex items-center justify-between font-semibold">
                <span>patches-bundle.json</span>
                <span className="font-mono text-[#1A73E8] dark:text-[#8AB4F8]">
                  v{overview.patchesBundle.version}
                </span>
              </div>
              <div className="mt-1 text-[11px] text-[#5F6B7A] dark:text-[#AAB3C0]">
                Created {overview.patchesBundle.created_at}
              </div>
              <div className="mt-2 flex items-center justify-between gap-2 rounded-lg bg-white/80 px-2.5 py-1.5 font-mono text-[11px] dark:bg-[#0F1217]">
                <span className="truncate">
                  {overview.patchesBundle.download_url}
                </span>
                <button
                  type="button"
                  onClick={() => copyText(overview.patchesBundle.download_url)}
                  className="shrink-0 text-[#1A73E8] hover:underline dark:text-[#8AB4F8]"
                >
                  {copiedHash === overview.patchesBundle.download_url
                    ? "Copied"
                    : "Copy"}
                </button>
              </div>
            </div>

            <div>
              <div className="mb-1.5 font-semibold text-[#5F6B7A] dark:text-[#AAB3C0]">
                build.sh --verify-release Required Evidence Keys
              </div>
              <div className="flex flex-wrap gap-1.5">
                {overview.requiredReleaseChecks.map((check) => (
                  <span
                    key={check}
                    className="rounded-lg border border-[#0F172A]/10 bg-[#F5F7FB] px-2.5 py-1 font-mono text-[11px] dark:border-white/10 dark:bg-[#0F1217]"
                  >
                    {check}
                  </span>
                ))}
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* MPP Bundle Inventory */}
      <div className="rounded-2xl border border-[#0F172A]/10 bg-white p-5 shadow-xs dark:border-white/10 dark:bg-[#161B22]">
        <div className="flex items-center gap-2 text-sm font-semibold">
          <FileArchive className="h-4 w-4 text-[#1A73E8] dark:text-[#8AB4F8]" />
          <span>Repository .mpp Patch Bundles ({overview.artifacts.length})</span>
        </div>
        <div className="mt-3 overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-[#0F172A]/10 text-[#5F6B7A] dark:border-white/10 dark:text-[#AAB3C0]">
                <th className="py-2 pr-4 font-medium">File</th>
                <th className="py-2 pr-4 font-medium">Size</th>
                <th className="py-2 pr-4 font-medium">SHA-256</th>
                <th className="py-2 font-medium text-right">Copy</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#0F172A]/10 dark:divide-white/10">
              {overview.artifacts.map((art) => (
                <tr key={art.fileName}>
                  <td className="py-2.5 pr-4 font-mono font-medium">
                    {art.fileName}
                    {art.isLatestAlias && (
                      <span className="ml-2 rounded bg-[#E8F0FE] px-1.5 py-0.5 text-[10px] text-[#1A73E8] dark:bg-[#172554] dark:text-[#8AB4F8]">
                        main
                      </span>
                    )}
                  </td>
                  <td className="py-2.5 pr-4 whitespace-nowrap text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {formatBytes(art.sizeBytes)}
                  </td>
                  <td className="py-2.5 pr-4 font-mono text-[11px] text-[#5F6B7A] dark:text-[#AAB3C0]">
                    {art.sha256}
                  </td>
                  <td className="py-2.5 text-right">
                    <button
                      type="button"
                      onClick={() => copyText(art.sha256)}
                      className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-[11px] font-medium text-[#1A73E8] hover:bg-[#E8F0FE] dark:text-[#8AB4F8] dark:hover:bg-[#172554]"
                    >
                      <Copy className="h-3 w-3" />
                      {copiedHash === art.sha256 ? "Copied" : "Hash"}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* Release Notes */}
      <div className="rounded-2xl border border-[#0F172A]/10 bg-white p-5 shadow-xs dark:border-white/10 dark:bg-[#161B22]">
        <div className="flex items-center gap-2 text-sm font-semibold">
          <FileText className="h-4 w-4 text-[#1A73E8] dark:text-[#8AB4F8]" />
          <span>RELEASE_NOTES.md</span>
        </div>
        <pre className="mt-3 max-h-96 overflow-auto rounded-xl bg-[#F5F7FB] p-4 font-mono text-xs whitespace-pre-wrap text-[#101828] dark:bg-[#0F1217] dark:text-[#E5E7EB]">
          {releaseNotesMarkdown}
        </pre>
      </div>
    </div>
  );
};
