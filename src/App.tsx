import { useEffect, useState } from "react";
import {
  Keyboard,
  Moon,
  Package,
  Sliders,
  Sun,
} from "lucide-react";
import type {
  PixelBoardOverviewResponse,
  SettingsTextResponse,
} from "./types/pixelboard";
import {
  DEFAULT_PIXELBOARD_SETTINGS,
  type PixelBoardSettingsState,
} from "./lib/pixelboardRuntime";
import { DEFAULT_NEO_RGB_CONFIG } from "./lib/neoRgbEngine";
import { SettingsSimulator } from "./components/SettingsSimulator";
import { KeyboardPreview } from "./components/KeyboardPreview";
import { PatchConfigurator } from "./components/PatchConfigurator";
import { ReleaseArtifactsView } from "./components/ReleaseArtifactsView";

type ActiveTab = "simulator" | "patches" | "releases";

const SETTINGS_STORAGE_KEY = "pixelboard_studio_settings_v1";
const THEME_STORAGE_KEY = "pixelboard_studio_dark_v1";

export function App() {
  const [activeTab, setActiveTab] = useState<ActiveTab>("simulator");
  const [darkMode, setDarkMode] = useState<boolean>(() => {
    try {
      return localStorage.getItem(THEME_STORAGE_KEY) === "true";
    } catch {
      return false;
    }
  });
  const [settings, setSettings] = useState<PixelBoardSettingsState>(() => {
    try {
      const saved = localStorage.getItem(SETTINGS_STORAGE_KEY);
      if (saved) {
        const parsed = JSON.parse(saved) as Partial<PixelBoardSettingsState>;
        return {
          ...DEFAULT_PIXELBOARD_SETTINGS,
          ...parsed,
          neoRgb: {
            ...DEFAULT_NEO_RGB_CONFIG,
            ...(parsed.neoRgb ?? {}),
          },
        };
      }
    } catch {
      // ignore storage errors
    }
    return DEFAULT_PIXELBOARD_SETTINGS;
  });
  const [pulseKey, setPulseKey] = useState(0);

  const [overview, setOverview] = useState<PixelBoardOverviewResponse | null>(
    null
  );
  const [settingsText, setSettingsText] = useState<SettingsTextResponse | null>(
    null
  );
  const [releaseNotes, setReleaseNotes] = useState<string>("");
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    document.documentElement.classList.toggle("dark", darkMode);
    try {
      localStorage.setItem(THEME_STORAGE_KEY, String(darkMode));
    } catch {
      // ignore
    }
  }, [darkMode]);

  useEffect(() => {
    try {
      localStorage.setItem(SETTINGS_STORAGE_KEY, JSON.stringify(settings));
    } catch {
      // ignore
    }
  }, [settings]);

  useEffect(() => {
    let cancelled = false;
    Promise.all([
      fetch("/api/overview").then((r) => {
        if (!r.ok) throw new Error(`HTTP ${r.status}`);
        return r.json() as Promise<PixelBoardOverviewResponse>;
      }),
      fetch("/api/settings-text").then((r) => {
        if (!r.ok) throw new Error(`HTTP ${r.status}`);
        return r.json() as Promise<SettingsTextResponse>;
      }),
      fetch("/api/release-notes").then((r) => {
        if (!r.ok) throw new Error(`HTTP ${r.status}`);
        return r.json() as Promise<{ markdown: string }>;
      }),
    ])
      .then(([ov, st, rn]) => {
        if (cancelled) return;
        setOverview(ov);
        setSettingsText(st);
        setReleaseNotes(rn.markdown);
      })
      .catch((err: unknown) => {
        if (cancelled) return;
        setError(
          err instanceof Error ? err.message : "Failed to load PixelBoard data"
        );
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const updateSettings = (patch: Partial<PixelBoardSettingsState>) => {
    setSettings((prev) => ({ ...prev, ...patch }));
  };

  return (
    <div className="min-h-screen bg-[#F5F7FB] text-[#101828] transition-colors dark:bg-[#0F1217] dark:text-[#F3F5F8]">
      {/* Header */}
      <header className="sticky top-0 z-20 border-b border-[#0F172A]/10 bg-white/95 backdrop-blur dark:border-white/10 dark:bg-[#161B22]/95">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-4 px-4 py-3 sm:px-6">
          <div className="flex items-center gap-3">
            <img
              src="/docs/images/icon.png"
              alt="PixelBoard icon"
              className="h-9 w-9 rounded-xl object-cover shadow-xs"
            />
            <div>
              <div className="flex items-center gap-2">
                <h1 className="text-base font-bold tracking-tight">
                  PixelBoard
                </h1>
                {overview && (
                  <span className="rounded-md bg-[#E8F0FE] px-2 py-0.5 font-mono text-[11px] font-semibold text-[#1A73E8] dark:bg-[#172554] dark:text-[#8AB4F8]">
                    v{overview.projectVersion}
                  </span>
                )}
              </div>
              <p className="text-xs text-[#5F6B7A] dark:text-[#AAB3C0]">
                Rambler Voice Typing, AI Writing Tools &amp; Morphe Patch Studio
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <nav className="flex rounded-xl border border-[#0F172A]/10 bg-[#F5F7FB] p-1 dark:border-white/10 dark:bg-[#0F1217]">
              <button
                type="button"
                onClick={() => setActiveTab("simulator")}
                className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-medium transition ${
                  activeTab === "simulator"
                    ? "bg-white text-[#1A73E8] shadow-xs dark:bg-[#161B22] dark:text-[#8AB4F8]"
                    : "text-[#5F6B7A] hover:text-[#101828] dark:text-[#AAB3C0] dark:hover:text-[#F3F5F8]"
                }`}
              >
                <Keyboard className="h-3.5 w-3.5" />
                <span>Keyboard &amp; Settings</span>
              </button>
              <button
                type="button"
                onClick={() => setActiveTab("patches")}
                className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-medium transition ${
                  activeTab === "patches"
                    ? "bg-white text-[#1A73E8] shadow-xs dark:bg-[#161B22] dark:text-[#8AB4F8]"
                    : "text-[#5F6B7A] hover:text-[#101828] dark:text-[#AAB3C0] dark:hover:text-[#F3F5F8]"
                }`}
              >
                <Sliders className="h-3.5 w-3.5" />
                <span>Patch Configurator</span>
              </button>
              <button
                type="button"
                onClick={() => setActiveTab("releases")}
                className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-medium transition ${
                  activeTab === "releases"
                    ? "bg-white text-[#1A73E8] shadow-xs dark:bg-[#161B22] dark:text-[#8AB4F8]"
                    : "text-[#5F6B7A] hover:text-[#101828] dark:text-[#AAB3C0] dark:hover:text-[#F3F5F8]"
                }`}
              >
                <Package className="h-3.5 w-3.5" />
                <span>Bundles &amp; Releases</span>
              </button>
            </nav>

            <button
              type="button"
              onClick={() => setDarkMode((d) => !d)}
              aria-label="Toggle dark mode"
              className="flex h-9 w-9 items-center justify-center rounded-xl border border-[#0F172A]/10 bg-white text-[#5F6B7A] hover:text-[#101828] dark:border-white/10 dark:bg-[#0F1217] dark:text-[#AAB3C0] dark:hover:text-[#F3F5F8]"
            >
              {darkMode ? (
                <Sun className="h-4 w-4" />
              ) : (
                <Moon className="h-4 w-4" />
              )}
            </button>
          </div>
        </div>
      </header>

      {/* Main Content */}
      <main className="mx-auto max-w-7xl px-4 py-6 sm:px-6">
        {error && (
          <div className="mb-4 rounded-xl border border-red-500/30 bg-red-500/10 p-4 text-sm text-red-700 dark:text-red-300">
            {error}
          </div>
        )}

        {!overview && !error && (
          <div className="rounded-2xl border border-[#0F172A]/10 bg-white p-8 text-center text-sm text-[#5F6B7A] dark:border-white/10 dark:bg-[#161B22] dark:text-[#AAB3C0]">
            Loading PixelBoard patches, localized settings, and bundle
            metadata...
          </div>
        )}

        {overview && activeTab === "simulator" && (
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
            <div className="lg:col-span-5">
              <SettingsSimulator
                settings={settings}
                onUpdate={updateSettings}
                settingsText={settingsText}
                projectVersion={overview.projectVersion}
                onRestartPulse={() => setPulseKey((k) => k + 1)}
              />
            </div>
            <div className="lg:col-span-7">
              <KeyboardPreview
                settings={settings}
                pulseKey={pulseKey}
                onUpdateSettings={updateSettings}
              />
            </div>
          </div>
        )}

        {overview && activeTab === "patches" && (
          <PatchConfigurator overview={overview} />
        )}

        {overview && activeTab === "releases" && (
          <ReleaseArtifactsView
            overview={overview}
            releaseNotesMarkdown={releaseNotes}
          />
        )}
      </main>
    </div>
  );
}

export default App;
