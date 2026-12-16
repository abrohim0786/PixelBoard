export interface PatchOptionSchema {
  key: string;
  title: string;
  description: string;
  required: boolean;
  type: string;
  default: string | null;
  values: Record<string, string> | null;
}

export interface PatchDefinition {
  name: string;
  description: string;
  use: boolean;
  dependencies: string[];
  compatiblePackages: Record<string, string[]>;
  options: PatchOptionSchema[];
}

export interface PatchesListManifest {
  version: string;
  patches: PatchDefinition[];
}

export interface PatchesBundleMeta {
  version: string;
  created_at: string;
  description: string;
  download_url: string;
  signature_download_url: string;
}

export interface OptionsProfileEntry {
  patches: Record<
    string,
    {
      enabled: boolean;
      options?: Record<string, string>;
    }
  >;
}

export interface PatchingResult {
  packageName: string;
  packageVersion: string;
  patchingSteps: Array<{ step: string; success: boolean }>;
  appliedPatches: Array<{
    name: string;
    options?: Array<{ key: string; value: string }>;
  }>;
  failedPatches: string[];
}

export interface ProductCatalogContribution {
  contribution_id: string;
  anchor_family_id: string;
  phase: string;
  order: number;
  required_bindings: string[];
  runtime_calls: string[];
}

export interface ProductCatalogFeature {
  feature_id: string;
  public_patch_name: string;
  feature_marker: string | null;
  target_family_ids: string[];
  migration_scope: string;
  consumer_files: string[];
  contributions: ProductCatalogContribution[];
}

export interface ProductCatalog {
  format: string;
  catalog_version: string;
  composition: {
    selected_only_call_chain: boolean;
    runtime_feature_mask: boolean;
  };
  binding_contracts: Record<string, string>;
  anchor_families: string[];
  features: ProductCatalogFeature[];
}

export interface VersionBindings {
  format: string;
  target_version: string;
  profile_version: string;
  projection_sha256: string;
  profile_sha256: string;
  port_bundle_sha256: string;
  bindings: Record<
    string,
    {
      kind: string;
      class_type: string;
      method_name?: string;
      parameter_types?: string[];
      return_type?: string;
      field_name?: string;
      field_type?: string;
      confidence: number;
    }
  >;
}

export interface MppArtifact {
  fileName: string;
  sizeBytes: number;
  sha256: string;
  isLatestAlias: boolean;
}

export interface PixelBoardOverviewResponse {
  projectVersion: string;
  patchesList: PatchesListManifest;
  patchesBundle: PatchesBundleMeta;
  defaultOptions: OptionsProfileEntry[];
  lastPatchingResult: PatchingResult | null;
  productCatalog: ProductCatalog;
  versionBindings: VersionBindings;
  artifacts: MppArtifact[];
  targetVersions: string[];
  requiredReleaseChecks: string[];
}

export interface SettingsTextResponse {
  locales: string[];
  strings: Record<string, Record<string, string>>;
  plurals: Record<string, Record<string, Record<string, string>>>;
}

export interface ValidationResult {
  valid: boolean;
  errors: string[];
  warnings: string[];
  normalizedOptions: OptionsProfileEntry[];
  simulatedPatchingResult: PatchingResult;
}
