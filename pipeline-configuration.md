# Pipeline Configuration Guide (`pipeline-configuration.yaml`)

This document provides a comprehensive reference for the pipeline configuration file (`pipeline-configuration.yaml` or
`sample-product-pipeline.yaml`) consumed by `metaeffekt-kontinuum-runtime`.

The pipeline generator compiles this YAML configuration into either a dynamic **GitLab CI Downstream Pipeline** (
`.gitlab-ci.yml`) or a local **bash pipeline script** (`sample-product-pipeline.sh`).

---

## Table of Contents

1. [High-Level Structure](#1-high-level-structure)
    - [Placeholders](#11-placeholders)
2. [Project Properties (`projectProperties`)](#2-project-properties-projectproperties)
    - [Project Metadata (`project`)](#21-project-metadata-project)
    - [Asset Definitions (`assets`)](#22-asset-definitions-assets)
    - [Asset Resolvers (`urlResolver`, `mavenResolver`, `containerResolver`)](#23-asset-resolvers)
    - [Asset Types (`type`)](#24-asset-types-type)
    - [Asset Hierarchies and Extraction Scripts (`assets`,
      `extractionScript`)](#25-asset-hierarchies-and-extraction-scripts)
3. [Reports Configuration (`reports`)](#3-reports-configuration-reports)
    - [Supported Report Types](#31-supported-report-types)
4. [Dashboards Configuration (`dashboards`)](#4-dashboards-configuration-dashboards)
5. [Overviews Configuration (`overviews`)](#5-overviews-configuration-overviews)
6. [Portfolio Manager Integration (`portfolioManager`)](#6-portfolio-manager-integration-portfoliomanager)
7. [Pipeline Options (`options`)](#7-pipeline-options-options)
    - [Global Options (`options.global`)](#71-global-options-optionsglobal)
    - [Enrichment Options (`options.enrichment`)](#72-enrichment-options-optionsenrichment)
8. [Complete Reference Example](#8-complete-reference-example)

---

## 1. High-Level Structure

The pipeline configuration is structured into six top-level sections:

```yaml
projectProperties:
  project: { ... }
  assets: [ ... ]

reports: [ ... ]

dashboards: [ ... ]

overviews: [ ... ]

portfolioManager: { ... }

options:
  global: { ... }
  enrichment: { ... }
```

| Section             | Required | Description                                                           |
|:--------------------|:---------|:----------------------------------------------------------------------|
| `projectProperties` | **Yes**  | Project metadata and the asset tree to analyze.                       |
| `reports`           | Optional | Report definitions selecting assets and report types.                 |
| `dashboards`        | Optional | Dashboard definitions selecting assets.                               |
| `overviews`         | Optional | Overview definitions selecting assets.                                |
| `portfolioManager`  | Optional | Portfolio Manager integration settings.                               |
| `options`           | Optional | Global execution and enrichment options. Defaults apply when omitted. |

`projectProperties` must contain a `project` object and a non-empty top-level `assets` list.

Any string value of the configuration may contain placeholders that are filled from outside the configuration; see
[Placeholders](#11-placeholders).

---

### 1.1 Placeholders

Every string value of the configuration may contain `${KEY}` placeholders. They are resolved before the configuration
is validated, so a single configuration file can be reused for different assets, environments and credentials without
being edited:

```yaml
projectProperties:
  project:
    id: "${AE_PROJECT_ID}"
  assets:
    - id: "sample-asset"
      reference: "inventories/sample/inventory"
      urlResolver:
        url: "${AE_ASSET_URL}"
        token: "${AE_SECRET_TOKEN}"
```

The values are supplied from outside the configuration through the `placeholderValuesFile` plugin parameter, see
[Placeholder Values](README.md#placeholder-values).

| Aspect              | Behavior                                                                                                                                            |
|:--------------------|:----------------------------------------------------------------------------------------------------------------------------------------------------|
| Syntax              | `${AE_KEY}`, where `KEY` matches `[A-Za-z_][A-Za-z0-9_.-]*`.                                                                                        |
| Scope               | Every string value, including list items and map values. Object keys are not affected.                                                              |
| Structure           | Placeholders cannot add or remove YAML keys and cannot change non-string values such as booleans or numbers.                                        |
| Resolution order    | An explicitly provided value wins, then the built-in `name` and `version` of `urlResolver.urlPattern`, otherwise the placeholder counts as missing. |
| Missing placeholder | Generation fails and reports every missing placeholder together with its location in the configuration.                                             |
| Unused value        | A provided value that no placeholder uses only produces a warning.                                                                                  |
| Empty value         | Allowed; the placeholder is replaced by an empty string.                                                                                            |
| Value constraints   | Values must be single-line.                                                                                                                         |
| Escaping            | `$${KEY}` produces the literal text `${KEY}`.                                                                                                       |

#### Built-in placeholders of `urlPattern`

`urlResolver.urlPattern` additionally supports the built-in placeholders `${name}` and `${version}`, which are resolved
from the `name` and `version` of the asset. A provided value for `name` or `version` takes precedence over the asset
field.

#### Sensitive placeholders

A placeholder is sensitive if it is used in `urlResolver.username`, `password`, `token` or `headerValue`, or if its key
starts with `AE_SECRET_`. Sensitive values are never written into a generated GitLab pipeline; the generated jobs
resolve them from their environment at runtime:

```yaml
-Dparam.token="${AE_SECRET_TOKEN}"
```

Each job that uses such a reference starts with a guard that fails the job when the variable is not available, so the
value must be forwarded to the child pipeline.

Sensitive placeholders cannot be used in values that the generator needs to compute job names, ids, paths, dependencies
or file names. The following fields are rejected for sensitive placeholders:

`id`, `name`, `version`, `tenant`, `reference`, `context`, `assessmentId`, `inventory`, `url`, `urlPattern`,
`assetIds`, `types`, `locales`

In particular, a secret must not be part of `url` or `urlPattern`, because the URL determines the downloaded file name
and whether the asset is treated as an already extracted inventory. Put secrets into the credential fields instead.

The key of a sensitive placeholder must be a valid environment variable name (`[A-Za-z_][A-Za-z0-9_]*`), since it is
referenced as a shell variable in the generated jobs.

Local pipelines resolve every placeholder into the generated script, including sensitive ones.

---

## 2. Project Properties (`projectProperties`)

### 2.1 Project Metadata (`project`)

Defines the identity of the project.

```yaml
projectProperties:
  project:
    id: "metaeffekt-workbench"
    name: "Metaeffekt Workbench"
    version: "1.0.0"
    tenant: "metaeffekt"
```

| Parameter | Type   | Required    | Description                                                                                             | What It Produces / Affects                                                                                      |
|:----------|:-------|:------------|:--------------------------------------------------------------------------------------------------------|:----------------------------------------------------------------------------------------------------------------|
| `id`      | String | **Yes**     | Unique project identifier. Must not be blank.                                                           | Used to construct the workspace.                                                                                |
| `tenant`  | String | Conditional | Required when vulnerability enrichment is triggered by a dashboard or by a `CR`, `VR`, or `VSR` report. | Locates the assessments (`assessments/<tenant>/...`) and is passed to dashboard generation (`param.tenant.id`). |
| `name`    | String | Optional    | Human-readable project name.                                                                            |                                                                                                                 |
| `version` | String | Optional    | Project version.                                                                                        |                                                                                                                 |

---

### 2.2 Asset Definitions (`assets`)

The `assets` list specifies each software component, archive, container image, or repository to be extracted and
analyzed.

```yaml
projectProperties:
  assets:
    - id: "sample-asset"
      name: "sample-asset"
      version: "1.0.0"
      reference: "inventories/example-reference-inventory/inventory"
      assessmentId: "sample-product-1"
      context: "local"
      urlResolver:
        url: "https://example.com/downloads/sample-asset-1.0.0.zip"
```

| Parameter           | Type   | Required    | Description                                                                                                                                    | What It Produces / Affects                                                                                                       |
|:--------------------|:-------|:------------|:-----------------------------------------------------------------------------------------------------------------------------------------------|:---------------------------------------------------------------------------------------------------------------------------------|
| `id`                | String | **Yes**     | Unique asset identifier across all nesting levels. Must not be blank.                                                                          | Forms workspace stage directories (`<stage>/<asset-id>/...`) and links report, dashboard and overview definitions to this asset. |
| `reference`         | String | **Yes**     | Reference inventory directory or file, relative to the workbench directory. Top-level assets must set it; nested assets inherit it when blank. | Used as an information repository from which information missing in the extracted asset is pulled.                               |
| `name`              | String | **Yes**     | Asset name. Used in documents and file names.                                                                                                  | Asset name utilized throughout the pipeline run.                                                                                 |
| `version`           | String | **Yes**     | Asset version. Inherited from the parent when blank.                                                                                           | Asset version utilized throughout the pipeline run.                                                                              |
| `assessmentId`      | String | Conditional | Required when the asset is listed in a dashboard or in a `CR`, `VR`, or `VSR` report.                                                          | Locates manual assessments in the workbench directory: `assessments/<tenant>/<assessmentId>/<context>/context`.                  |
| `context`           | String | Conditional | Required when the asset is listed in a dashboard or in a `CR`, `VR`, or `VSR` report.                                                          | Sub-directory qualifier to dynamically resolve context information.                                                              |
| `type`              | Enum   | Optional    | Asset type controlling the extraction: `DEFAULT`, `WINDOWS`, `LINUX` or `CYCLONEDX`. Defaults to `DEFAULT`. | Selects the extraction processor in the `EXTRACT` stage. See [Asset Types](#24-asset-types-type).                                |
| `urlResolver`       | Object | Conditional | Downloads the asset from a URL or file URL. A top-level asset requires a resolver; a nested asset may omit it and use its parent's inventory.  | See [Asset Resolvers](#23-asset-resolvers).                                                                                      |
| `mavenResolver`     | Object | Conditional | Downloads the asset as a Maven artifact. A top-level asset requires a resolver; a nested asset may omit it.                                    | See [Asset Resolvers](#23-asset-resolvers).                                                                                      |
| `containerResolver` | Object | Conditional | Downloads the asset as a container image. A top-level asset requires a resolver; a nested asset may omit it.                                   | See [Asset Resolvers](#23-asset-resolvers).                                                                                      |
| `extractionScript`  | Object | Optional    | Kotlin script applied to the asset inventory.                                                                                                  | Produces the final inventory of the asset. See [Asset Hierarchies](#25-asset-hierarchies-and-extraction-scripts).                |
| `inventory`         | String | Optional    | Inventory file name of the asset, used in all stages. Defaults to `<id>-inventory.xlsx`.                                                       | Names the inventory of the asset in all stages (`<stage>/<asset-id>/<inventory>`). See note below.                               |
| `assets`            | List   | Optional    | Nested child assets.                                                                                                                           | Models asset hierarchies. Child assets without a resolver use the inventory of their parent asset.                               |

Each asset may define at most one resolver. Nested assets inherit `version`, `reference`, and `context` from their
direct parent when those fields are blank; inheritance cascades through all nesting levels. `id`, `name`,
`assessmentId`, and resolvers are not inherited.

The `GROUP` stage copies the inventories of all assets of a report into one directory. Assets of the same report
therefore need different `inventory` names, otherwise they overwrite each other. This is not validated.

---

### 2.3 Asset Resolvers

A resolver defines how an asset is downloaded or retrieved in the `FETCH` stage. Each asset must define **at most
one** resolver:

- **Top-level assets** require exactly one resolver.
- **Nested assets** may define their own resolver. Without a resolver, they skip the `FETCH` stage and use the inventory
  of their parent asset instead.

#### `urlResolver`

Downloads an asset from an HTTP (S) URL or a local/remote file URL.

```yaml
urlResolver:
  url: "https://github.com/example/example/archive/refs/tags/v0.17.0.zip"
  # Optional, only used for asset types windows and linux:
  excludePatternFile: "config/extraction/exclude-patterns.yaml"
  # Optional authentication options:
  username: "user"
  password: "secret-password"
  token: "secret-token"
  headerName: "Authorization"
  headerValue: "Bearer secret-token"
```

| Parameter            | Type   | Required    | Description                                                                                                                                                                                                    |
|:---------------------|:-------|:------------|:---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `url`                | String | Conditional | A valid URL. Either `url` or `urlPattern` must be set.                                                                                                                                                         |
| `urlPattern`         | String | Conditional | URL pattern supporting `${name}` and `${version}` placeholders, as well as the generic placeholders of [Placeholders](#11-placeholders). The corresponding asset fields must be set. Used when `url` is blank. |
| `username`           | String | Optional    | Username for authentication.                                                                                                                                                                                   |
| `password`           | String | Optional    | Password for authentication.                                                                                                                                                                                   |
| `token`              | String | Optional    | Token for authentication.                                                                                                                                                                                      |
| `headerName`         | String | Optional    | Name of a custom request header.                                                                                                                                                                               |
| `headerValue`        | String | Optional    | Value of the custom request header.                                                                                                                                                                            |
| `excludePatternFile` | String | Optional    | Extraction exclude-pattern file relative to the workbench directory, used for `windows` and `linux` assets.                                                                                                    |

`file:` URLs reference local files. A relative file URL (`file:path`) is resolved against the workbench directory by the
runtime; absolute file URLs (`file:/path`, `file:///path`) are used as they are. A file URL ending in `.xls` or `.xlsx`
references an already extracted inventory: the file is copied in the `FETCH` stage and the `EXTRACT` stage copies it to
`01_extracted/<asset-id>/` instead of extracting it, unless an `extractionScript` is applied to it.

```yaml
urlResolver:
  url: "file:inventories/app/app-inventory.xlsx"   # <workbench>/inventories/app/app-inventory.xlsx
```

Parameterized URLs can also be expressed with `urlPattern`:

```yaml
urlResolver:
  urlPattern: "https://github.com/example/${name}/archive/refs/tags/v${version}.zip"
```

A value provided from outside the configuration takes precedence over the asset fields, see
[Placeholders](#11-placeholders).

#### `mavenResolver`

Downloads an artifact from a standard Maven repository using group ID, artifact ID, and version conventions.

```yaml
mavenResolver:
  groupId: "org.metaeffekt.core"
  artifactId: "ae-inventory-processor"
  artifactVersion: "0.159.0"
  repoUrl: "https://repo1.maven.org/maven2"  # Optional; defaults to Maven Central
```

| Parameter         | Type   | Required | Description                                                         |
|:------------------|:-------|:---------|:--------------------------------------------------------------------|
| `groupId`         | String | **Yes**  | Maven group ID.                                                     |
| `artifactId`      | String | **Yes**  | Maven artifact ID.                                                  |
| `artifactVersion` | String | **Yes**  | Maven artifact version.                                             |
| `repoUrl`         | String | Optional | Maven repository URL. Defaults to `https://repo1.maven.org/maven2`. |

#### `containerResolver`

Pulls and saves a container image tarball from Docker Hub or a custom container registry.

```yaml
containerResolver:
  image: "alpine"
  tag: "3.20"
  repoUrl: "docker.io"  # Optional; defaults to docker.io
```

| Parameter | Type   | Required | Description                                      |
|:----------|:-------|:---------|:-------------------------------------------------|
| `image`   | String | **Yes**  | Container image name.                            |
| `tag`     | String | **Yes**  | Container image tag.                             |
| `repoUrl` | String | Optional | Container registry URL. Defaults to `docker.io`. |

---

### 2.4 Asset Types (`type`)

The asset type controls how the inventory is extracted from the fetched files in the `EXTRACT` stage.

```yaml
- id: "windows-appliance"
  type: "windows"
  urlResolver:
    url: "file:///data/windows-extract.tar"
    excludePatternFile: "config/extraction/exclude-patterns.yaml"
```

| Type      | Extraction                                                                      |
|:----------|:--------------------------------------------------------------------------------|
| `default` | Scans the fetched directory (`prepare_scan-directory`).                         |
| `windows` | Extracts a Windows appliance extraction archive (`extract_windows-inventory`).  |
| `linux`   | Extracts a Linux appliance extraction archive (`extract_linux-arch-inventory`). |
| `cyclonedx`   | Converts a fetched CycloneDX document (JSON/XML) to an inventory (`convert_cyclonedx-to-inventory`). |

`windows`, `linux` and `cyclonedx` require a `urlResolver` to be set. For `cyclonedx`, the resolved file must be the
CycloneDX document itself (file name ending in `.json` or `.xml`), no directory scan is performed.


---

### 2.5 Asset Hierarchies and Extraction Scripts

Assets can be nested to model hierarchies. Each asset, at any nesting level, can define an `extractionScript` that is
applied to its inventory. Extraction scripts provide an advanced extraction process for assets requiring additional
steps and filtering.

```yaml
projectProperties:
  assets:
    - id: "appliance"
      name: "appliance"
      version: "1.0.0"
      reference: "inventories/appliance/inventory"
      context: "local"
      type: "windows"
      urlResolver:
        url: "file:///data/appliance-extract.tar"
      assets:
        - id: "appliance-os"
          name: "appliance-os"
          assessmentId: "appliance-os"
          inventory: "os-inventory.xlsx"
          extractionScript:
            script: "scripts/extract-os.kts"
            params:
              filter: "os"
        - id: "appliance-drivers"
          name: "appliance-drivers"
          assessmentId: "appliance-drivers"
          extractionScript:
            script: "scripts/extract-drivers.kts"
```

| Parameter                 | Type   | Required | Description                                                                                                                                 |
|:--------------------------|:-------|:---------|:--------------------------------------------------------------------------------------------------------------------------------------------|
| `extractionScript.script` | String | **Yes**  | Path to the Kotlin script relative to the workbench directory. Must not be blank.                                                           |
| `extractionScript.params` | Map    | Optional | Map of additional parameters passed to the script as a JSON object (`param.script.params`). Keys and values must not contain single quotes. |

The script writes the inventory named by the asset's `inventory` field (see
[Asset Definitions](#22-asset-definitions-assets)).

The inventory of each asset is determined in the `EXTRACT` stage:

1. **Source:** Assets with a resolver extract their inventory from the fetched files (see
   [Asset Types](#24-asset-types-type)). Assets without a resolver use the inventory of their direct parent asset.
2. **Script:** If an `extractionScript` is configured, it is applied to that inventory using
   `util_execute-kotlin-script`. The script result becomes the inventory of the asset and the input for its nested
   assets.

Scripts of nested assets wait for the inventory of their parent asset, so the generated GitLab pipeline declares the
corresponding `needs` dependencies.

---

## 3. Reports Configuration (`reports`)

Each report entry selects the assets to include, the document types to generate, and the locales to render. Each report
entry generates a report of each type based on ALL listed assets in that report entry. With `perAsset: true` the entry
instead generates a report of each type for EVERY listed asset on its own.

```yaml
reports:
  - id: "report-group-1"
    name: "Sample Product"           # Title shown in the report documents
    perAsset: false                  # true: separate reports for every asset
    assetIds: [ "sample-asset" ]     # Assets included in this report
    types: [ "VR", "SDA" ]           # Report types to generate
    locales: [ "en_US", "de_DE" ]    # Locales to render
    productName: "product-name"
    productVersion: "1.0.0"
    organization: "metaeffekt GmbH"
    classificationRating: "DEFAULT"
    controlRating: "DEFAULT"
    productWatermark: "CONFIDENTIAL"
    overviewAdvisors: [ "CERT_FR", "NVD" ]
    preReportFilterFile: "scripts/prepare.kts"
    period: # Query period of cert reports (CR only)
      since: "1 week"
      until: "now"
```

| Parameter              | Type    | Required | Description                                                                                           | What It Produces / Affects                                                        |
|:-----------------------|:--------|:---------|:------------------------------------------------------------------------------------------------------|:----------------------------------------------------------------------------------|
| `id`                   | String  | **Yes**  | Report group identifier.                                                                              | Names the output folder and the report files of the report entry.                 |
| `name`                 | String  | **Yes**  | Title of the report.                                                  | Passed as the asset name to the documents, e.g. shown in chapter headings.                      |
| `perAsset`             | Boolean | Optional | `false` (default) merges all assets into one report, `true` generates one report per asset.           | Per asset reports are written to `08_reported/<id>/<asset-id>/`.                  |
| `assetIds`             | List    | **Yes**  | Non-empty list of existing asset IDs.                                                                 | Influences which assets make up a given report.                                   |
| `types`                | List    | **Yes**  | Non-empty list of report type keys (see [Supported Report Types](#31-supported-report-types)).        | Dictates which document generation processors and dependency chains run.          |
| `locales`              | List    | **Yes**  | Non-empty list of supported locales: `en_US` or `de_DE` (aliases such as `en` and `de` are accepted). | Renders documents in the specified languages.                                     |
| `productName`          | String  | **Yes**  | Product name used in the generated report.                                                            | Encompassing product name listed in the report.                                   |
| `productVersion`       | String  | **Yes**  | Product version used in the generated report.                                                         | Encompassing product version listed in the report.                                |
| `organization`         | String  | Optional | Organization shown in the report.                                                                     | Rendered in document headers, footers, and title blocks.                          |
| `classificationRating` | String  | Optional | Security classification of the report (e.g. `RESTRICTED`, `DEFAULT`).                                 | Sets the security classification in the report.                                   |
| `controlRating`        | String  | Optional | Control rating of the report (e.g. `CONFIDENTIAL`, `OPEN`).                                           | Sets the control rating in the report.                                            |
| `productWatermark`     | String  | Optional | Watermark printed on report pages.                                                                    | Displays a customer specific watermark in the report.                             |
| `overviewAdvisors`     | List    | Optional | Advisory sources enabled for vulnerability reports (e.g. `["CERT_FR", "NVD"]`).                       | Enables the set overview advisors for vulnerability centric reports.              |
| `preReportFilterFile`  | String  | Optional | Kotlin script used to filter the report input inventory.                                              | Enables customer specific filtering and adjustment of the report-input inventory. |
| `period`               | Object  | Optional | Query period for cert reports.                                                                        | See below.                                                                        |

If a `period` is configured, both values must be non-blank and must not contain single quotes:

| Parameter      | Default  | Description                                                                               |
|:---------------|:---------|:------------------------------------------------------------------------------------------|
| `period.since` | `1 week` | Start of the query period. Passed as `param.report.period.since` to the report processor. |
| `period.until` | `now`    | End of the query period. Passed as `param.report.period.until` to the report processor.   |

The `period` is only used by `CR` reports. Configuring it on another report type is accepted but logged as a warning.

---

### 3.1 Supported Report Types

| Key   | Name                          | Requires scan | Requires vulnerability enrichment |
|:------|:------------------------------|:--------------|:----------------------------------|
| `CR`  | Cert Report                   | No            | Yes                               |
| `VR`  | Vulnerability Report          | No            | Yes                               |
| `VSR` | Vulnerability Summary Report  | No            | Yes                               |
| `SDA` | Software Distribution Annex   | Yes           | No                                |
| `LD`  | License Documentation         | Yes           | No                                |
| `ILD` | Initial License Documentation | Yes           | No                                |
| `CA`  | Custom Annex                  | No            | No                                |

Reports that require vulnerability enrichment also cause the project `tenant` and the `assessmentId` and `context` of
their assets to become required.

---

## 4. Dashboards Configuration (`dashboards`)

Each dashboard entry generates a vulnerability dashboard for the listed assets. In comparison to the report section,
each asset listed here produces its own dashboard.

```yaml
dashboards:
  - assetIds: [ "sample-asset", "sample-asset-2" ]
    assessmentApi: "https://example.com/assessments"
```

| Parameter       | Type   | Required | Description                                    | What It Produces / Affects                                                    |
|:----------------|:-------|:---------|:-----------------------------------------------|:------------------------------------------------------------------------------|
| `assetIds`      | List   | **Yes**  | Non-empty list of existing asset IDs.          | Triggers vulnerability enrichment and generates a dashboard per listed asset. |
| `assessmentApi` | String | Optional | Assessment API passed to dashboard generation. | Passed as `env.vulnerability.assessment.api` to the dashboard processor.      |

Any dashboard triggers vulnerability enrichment for its assets. This makes the project `tenant`, the affected assets'
`assessmentId` and `context`, and `options.enrichment.securityPolicyFile` required.

---

## 5. Overviews Configuration (`overviews`)

Each overview entry generates an overview for the listed assets.

```yaml
overviews:
  - assetIds: [ "sample-asset" ]
```

| Parameter  | Type | Required | Description                           |
|:-----------|:-----|:---------|:--------------------------------------|
| `assetIds` | List | **Yes**  | Non-empty list of existing asset IDs. |

---

## 6. Portfolio Manager Integration (`portfolioManager`)

Configures an external portfolio manager service capable of resolving, scanning and enriching asset inventories. The
presence of this section enables Portfolio Manager integration.

```yaml
portfolioManager:
  project: "metaeffekt-examples"
```

| Parameter | Type   | Required           | Description                                                      | What It Produces / Affects                              |
|:----------|:-------|:-------------------|:-----------------------------------------------------------------|:--------------------------------------------------------|
| `project` | String | **Yes**, when used | Project name in the Portfolio Manager server. Must not be blank. | Identifies the project scope for uploads and downloads. |

### Lifecycle Impact When Enabled:

1. **`PREPARE` Stage**:
   Uploads the extracted asset inventory to Portfolio Manager using the credentials of the plugin parameter
   `portfolioManagerOptions` (see [README](README.md#portfoliomanageroptions)).
2. **`PREPARE` Stage**:
   Downloads the latest collective reference inventory from Portfolio Manager.
3. **`AGGREGATE` Stage**:
   Enriches the asset inventory with the downloaded Portfolio Manager reference inventory.

> [!NOTE]
> In short, the portfolio manager is currently meant to replace local resolve and scan workflows,
> as these are long-running processes requiring external data to produce sufficient results.
> For this process to work, the relevant configuration files have to be available in the pipeline and the portfolio
> manager service has to be configured correctly.

---

## 7. Pipeline Options (`options`)

### 7.1 Global Options (`options.global`)

Controls standalone SBOM generation.

```yaml
options:
  global:
    enableCycloneDxBom: true
    enableSpdxBom: true
    bomOrganization: "My Organization Inc."
    bomOrganizationUrl: "https://example.com"
```

| Parameter            | Type    | Default | Description                                                                          | What It Produces / Affects                                  |
|:---------------------|:--------|:--------|:-------------------------------------------------------------------------------------|:------------------------------------------------------------|
| `enableSpdxBom`      | Boolean | `false` | Generates an SPDX SBOM.                                                              | Creates a SPDX Bom.                                         |
| `enableCycloneDxBom` | Boolean | `false` | Generates a CycloneDX SBOM.                                                          | Creates a CycloneDX Bom.                                    |
| `bomOrganization`    | String  | None    | Organization used in generated BOMs. Required when either BOM option is enabled.     | Passed as document organization to the SBOM generation.     |
| `bomOrganizationUrl` | String  | None    | Organization URL used in generated BOMs. Required when either BOM option is enabled. | Passed as document organization URL to the SBOM generation. |
| `debugParam`         | String  | None    | Optional debug parameter passed to the grouping stage.                               |                                                             |

Local resolving and scanning are not configured here. They are enabled with the plugin parameters
`overwriteOptions.forceEnableLocalResolve` and `overwriteOptions.forceEnableLocalScan` (see
[README](README.md#overwriteoptions)).

---

### 7.2 Enrichment Options (`options.enrichment`)

Configures security policy rules and activates or disables specific vulnerability advisory databases.

```yaml
options:
  enrichment:
    securityPolicyFile: "policies/security-policy/security-policy.json"
    securityPolicyActiveIds: [ "base_configuration" ]
    activateNvd: true
    activateCertFr: true
    activateCertEu: true
    activateCertSei: true
    activateMsrc: true
    activateOsv: true
    activateKev: true
    activateEpss: true
    activateEol: true
    activateCsaf: false
```

| Parameter                 | Type    | Default | Description                                                                                                                                                                                                |
|:--------------------------|:--------|:--------|:-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `securityPolicyFile`      | String  | None    | Path to security policy JSON file relative to the workbench directory. Sets security thresholds, CVSS score mappings, and assessment rules. Required when reports or dashboards require assessment fields. |
| `securityPolicyActiveIds` | List    | `[]`    | List of active rule configuration profile IDs defined inside the security policy.                                                                                                                          |
| `activateMsrc`            | Boolean | `true`  | Enables Microsoft Security Response Center (MSRC) advisory data.                                                                                                                                           |
| `activateNvd`             | Boolean | `true`  | Enables vulnerability enrichment from the National Vulnerability Database (CVE/NVD).                                                                                                                       |
| `activateCertFr`          | Boolean | `true`  | Enables security advisories from CERT-FR.                                                                                                                                                                  |
| `activateCertEu`          | Boolean | `true`  | Enables security advisories from CERT-EU.                                                                                                                                                                  |
| `activateCertSei`         | Boolean | `true`  | Enables security advisories from SEI CERT.                                                                                                                                                                 |
| `activateOsv`             | Boolean | `true`  | Enables Open Source Vulnerabilities (OSV) database enrichment.                                                                                                                                             |
| `activateKev`             | Boolean | `true`  | Enables CISA Known Exploited Vulnerabilities (KEV) catalog matching.                                                                                                                                       |
| `activateEpss`            | Boolean | `true`  | Enriches CVEs with Exploit Prediction Scoring System (EPSS) probabilities.                                                                                                                                 |
| `activateEol`             | Boolean | `true`  | Enables End-of-Life (EOL) component lifecycle detection.                                                                                                                                                   |
| `activateCsaf`            | Boolean | `true`  | Enables Common Security Advisory Framework (CSAF) vendor advisory enrichment.                                                                                                                              |
| `osvProviders`            | String  | None    | Optional OSV provider selection passed to enrichment.                                                                                                                                                      |

---

## 8. Complete Reference Example

Below is a complete, production-ready `pipeline-configuration.yaml` showing all sections:

```yaml
projectProperties:
  project:
    id: "sample-product"
    name: "Sample Product Suite"
    version: "2.5.0"
    tenant: "sample-tenant"

  assets:
    # Asset 1: Downloaded from remote URL archive
    - id: "backend-service"
      name: "backend-service"
      version: "2.5.0"
      reference: "inventories/backend-service/inventory"
      assessmentId: "sample-product-assessments"
      context: "production"
      urlResolver:
        url: "https://github.com/my-org/backend-service/archive/refs/tags/v2.5.0.zip"

    # Asset 2: Downloaded from Maven Central
    - id: "common-utils"
      name: "common-utils"
      version: "1.2.0"
      reference: "inventories/common-utils/inventory"
      assessmentId: "sample-product-assessments"
      context: "production"
      mavenResolver:
        groupId: "org.myorg.utils"
        artifactId: "common-utils"
        artifactVersion: "1.2.0"

    # Asset 3: Pulled from Docker container registry
    - id: "gateway-proxy"
      name: "gateway-proxy"
      version: "1.25-alpine"
      reference: "inventories/gateway-proxy/inventory"
      assessmentId: "sample-product-assessments"
      context: "production"
      containerResolver:
        image: "nginx"
        tag: "1.25-alpine"

    # Asset 4: Windows appliance with nested assets derived by kotlin scripts
    - id: "windows-appliance"
      name: "windows-appliance"
      version: "1.0.0"
      reference: "inventories/windows-appliance/inventory"
      context: "production"
      type: "windows"
      urlResolver:
        url: "file:///data/windows-appliance-extract.tar"
        excludePatternFile: "config/extraction/exclude-patterns.yaml"
      assets:
        - id: "windows-appliance-drivers"
          name: "windows-appliance-drivers"
          assessmentId: "windows-appliance-drivers"
          extractionScript:
            script: "scripts/extract-drivers.kts"

reports:
  # Multi-asset Vulnerability Report
  - id: "full-vulnerability-report"
    name: "Sample Product Suite"
    assetIds: [ "backend-service", "common-utils", "gateway-proxy" ]
    types: [ "VR", "VSR" ]
    locales: [ "en_US", "de_DE" ]
    productName: "Sample Product Suite"
    productVersion: "2.5.0"
    organization: "My Organization Inc."
    classificationRating: "INTERNAL"
    controlRating: "DEFAULT"
    productWatermark: "CONFIDENTIAL"
    overviewAdvisors: [ "CERT_FR", "NVD" ]

  # Software Distribution Annex with full source aggregation
  - id: "software-distribution-annex"
    name: "Sample Product Suite"
    assetIds: [ "backend-service" ]
    types: [ "SDA" ]
    locales: [ "en_US" ]
    productName: "Sample Product Suite"
    productVersion: "2.5.0"
    organization: "My Organization Inc."
    classificationRating: "PUBLIC"
    controlRating: "DEFAULT"

dashboards:
  - assetIds: [ "backend-service", "gateway-proxy" ]
    assessmentApi: "https://example.com/assessments"

overviews:
  - assetIds: [ "backend-service" ]

portfolioManager:
  project: "sample-product-suite"

options:
  global:
    enableCycloneDxBom: true
    enableSpdxBom: true
    bomOrganization: "My Organization Inc."
    bomOrganizationUrl: "https://example.com"

  enrichment:
    securityPolicyFile: "policies/security-policy/security-policy.json"
    securityPolicyActiveIds: [ "base_configuration" ]
    activateNvd: true
    activateCertFr: true
    activateCertEu: true
    activateOsv: true
    activateKev: true
    activateEpss: true
    activateEol: true
    activateCsaf: false
```
