# metaeffekt kontinuum-runtime

The metaeffekt kontinuum-runtime repository houses both the dynamic CI/CD pipeline
generator tooling and the runtime container environment used by metaeffekt-kontinuum.

## Container

The kontinuum runtime container is the main deliverable and the primary interface through
which users interact with the dynamic pipeline generator of the metaeffekt kontinuum. The
container image contains a set of resources and projects created or provided by metaeffekt
that are required for dynamic pipeline generation, independent of the environment in which
it is deployed.

Note: This excludes processes that depend on external resources the container cannot
provide because of the nature of the resource or process. Examples include externally
running services and third-party data that cannot be bundled due to licensing constraints
or that must be pulled live to obtain the most up-to-date information.

### Image

The container image is currently based on `maven:3.9.11-amazoncorretto-17-debian`, which
provides most of the tooling required by all processes during dynamic pipeline generation.

The following additional tools are installed on top of the base image:

- `fontconfig`
- `libfreetype6`
- `git`
- `rsync`
- `unzip`

The container image includes two embedded repositories: metaeffekt-kontinuum and
metaeffekt-kontinuum-runtime. It also contains a variety of Maven dependencies, including
most artifacts produced by metaeffekt and some third-party artifacts that do not pose
licensing concerns.

## Dynamic Pipeline Generator

The dynamic pipeline generator can generate either GitLab or local Bash pipelines from a set
of Maven parameters, resources, and a pipeline configuration file. The goal of this project
is to generate correct and deterministic pipelines quickly, so that a broad range of
metaeffekt processes can generate **Vulnerability Assessment Dashboards**, **Software Bills of
Materials**, **licensing and vulnerability documents**, and more. For an overview of our product
portfolio, see https://metaeffekt.com. The dynamic pipeline generator in this repository is
available as a set of Maven plugins that can be invoked in the standard way through the
Maven CLI.

## Using the Pipeline Generator

The following sections explain how to install and use the dynamic pipeline generator to
run metaeffekt processes.

### Prerequisites

The prerequisites depend on whether the dynamic pipeline generator will produce local Bash
pipelines or GitLab pipelines.

**Execution in GitLab:**

- A GitLab Runner.
- A mounted volume with at least 10 GB of space. The actual required space depends on the
  number of projects to be analyzed and their size and complexity.
- Access to the [metaeffekt-kontinuum-runtime images](https://hub.docker.com/r/metaeffekt/metaeffekt-kontinuum-runtime).
- Optional access to any required third-party services. This depends on the project
  configuration and processes.

**Local (non-GitLab) execution:**

- An environment capable of running Bash pipelines.
- A local version of [metaeffekt-kontinuum](https://github.com/org-metaeffekt/metaeffekt-kontinuum).
- A local version of [metaeffekt-workbench](https://github.com/org-metaeffekt/metaeffekt-workbench).
- A locally installed version
  of [metaeffekt-kontinuum-runtime](https://github.com/org-metaeffekt/metaeffekt-kontinuum-runtime).
- Access to Maven Central.
- Access to the [metaeffekt-kontinuum-runtime images](https://hub.docker.com/r/metaeffekt/metaeffekt-kontinuum-runtime).
- Optional access to any required third-party services. This depends on the project
  configuration and processes.

### Plugin Configuration

The pipeline generator is exposed by the `ae-kontinuum-runtime-execution` Maven plugin. Add it to the `build/plugins`
section of the POM that describes your project:

```xml

<plugin>
    <groupId>org.metaeffekt.kontinuum.runtime</groupId>
    <artifactId>ae-kontinuum-runtime-execution</artifactId>
    <version>${ae.kontinuum.runtime.version}</version>
</plugin>
```

Replace `${ae.kontinuum.runtime.version}` with the runtime version you are using, for example `HEAD-SNAPSHOT` for a
local build.

The plugin provides two goals:

| Goal                       | Description                          |
|----------------------------|--------------------------------------|
| `generate-gitlab-pipeline` | Generates a GitLab CI YAML pipeline. |
| `generate-local-pipeline`  | Generates a local Bash pipeline.     |

Both goals are bound to the `generate-resources` phase by default. Once the plugin is configured, a goal can also be
invoked directly, for example with `mvn kontinuum-execution:generate-gitlab-pipeline`.

#### GitLab Pipeline

```xml

<build>
    <plugins>
        <plugin>
            <groupId>org.metaeffekt.kontinuum.runtime</groupId>
            <artifactId>ae-kontinuum-runtime-execution</artifactId>
            <version>${ae.kontinuum.runtime.version}</version>
            <executions>
                <execution>
                    <id>generate-gitlab-pipeline</id>
                    <goals>
                        <goal>generate-gitlab-pipeline</goal>
                    </goals>
                    <configuration>
                        <!-- GitLab-specific parameters -->
                        <containerImage>${containerImage}</containerImage>
                        <runnerTag>${runnerTag}</runnerTag>
                        <containerPatchDirectory>${containerPatchDirectory}</containerPatchDirectory>

                        <!-- Common pipeline parameters -->
                        <pipelineConfigPath>${pipelineConfigPath}</pipelineConfigPath>
                        <outputFile>${outputFile}</outputFile>
                        <workbenchDir>${workbenchDir}</workbenchDir>
                        <workspaceDir>${workspaceDir}</workspaceDir>
                        <kontinuumDir>${kontinuumDir}</kontinuumDir>
                        <mavenCliOpts>${mavenCliOpts}</mavenCliOpts>
                        <localMavenRepo>${localMavenRepo}</localMavenRepo>
                        <artifactResolverConfigFile>${artifactResolverConfigFile}</artifactResolverConfigFile>
                        <artifactResolverProxyFile>${artifactResolverProxyFile}</artifactResolverProxyFile>
                        <scanPropertiesFile>${scanPropertiesFile}</scanPropertiesFile>
                        <setupCommand>${setupCommand}</setupCommand>
                        <vulnerabilityMirrorDir>${vulnerabilityMirrorDir}</vulnerabilityMirrorDir>
                        <vulnerabilityMirrorUrl>${vulnerabilityMirrorUrl}</vulnerabilityMirrorUrl>

                        <termsMetadataOptions>
                            <password>${termsMetadataPassword}</password>
                            <userkeysFile>${termsMetadataUserkeysFile}</userkeysFile>
                            <source>${termsMetadataSource}</source>
                        </termsMetadataOptions>

                        <portfolioManagerOptions>
                            <url>${portfolioManagerUrl}</url>
                            <token>${portfolioManagerToken}</token>
                            <clientKeystoreFile>${portfolioManagerClientKeystoreFile}</clientKeystoreFile>
                            <clientTruststoreFile>${portfolioManagerClientTruststoreFile}</clientTruststoreFile>
                            <clientKeystorePassword>${portfolioManagerClientKeystorePassword}</clientKeystorePassword>
                            <clientTruststorePassword>${portfolioManagerClientTruststorePassword}
                            </clientTruststorePassword>
                        </portfolioManagerOptions>

                        <overwriteOptions>
                            <forceDisablePortfolioManager>false</forceDisablePortfolioManager>
                            <forceEnableLocalResolve>false</forceEnableLocalResolve>
                            <forceEnableLocalScan>false</forceEnableLocalScan>
                        </overwriteOptions>
                    </configuration>
                </execution>
            </executions>
        </plugin>
    </plugins>
</build>
```

#### Local Pipeline

```xml

<build>
    <plugins>
        <plugin>
            <groupId>org.metaeffekt.kontinuum.runtime</groupId>
            <artifactId>ae-kontinuum-runtime-execution</artifactId>
            <version>${ae.kontinuum.runtime.version}</version>
            <executions>
                <execution>
                    <id>generate-local-pipeline</id>
                    <goals>
                        <goal>generate-local-pipeline</goal>
                    </goals>
                    <configuration>
                        <!-- Local-specific parameter -->
                        <executionEnvironment>UNIX</executionEnvironment>

                        <!-- Common pipeline parameters -->
                        <pipelineConfigPath>${pipelineConfigPath}</pipelineConfigPath>
                        <outputFile>${outputFile}</outputFile>
                        <workbenchDir>${workbenchDir}</workbenchDir>
                        <workspaceDir>${workspaceDir}</workspaceDir>
                        <kontinuumDir>${kontinuumDir}</kontinuumDir>
                        <mavenCliOpts>${mavenCliOpts}</mavenCliOpts>
                        <localMavenRepo>${localMavenRepo}</localMavenRepo>
                        <artifactResolverConfigFile>${artifactResolverConfigFile}</artifactResolverConfigFile>
                        <artifactResolverProxyFile>${artifactResolverProxyFile}</artifactResolverProxyFile>
                        <scanPropertiesFile>${scanPropertiesFile}</scanPropertiesFile>
                        <setupCommand>${setupCommand}</setupCommand>
                        <vulnerabilityMirrorDir>${vulnerabilityMirrorDir}</vulnerabilityMirrorDir>
                        <vulnerabilityMirrorUrl>${vulnerabilityMirrorUrl}</vulnerabilityMirrorUrl>

                        <termsMetadataOptions>
                            <password>${termsMetadataPassword}</password>
                            <userkeysFile>${termsMetadataUserkeysFile}</userkeysFile>
                            <source>${termsMetadataSource}</source>
                        </termsMetadataOptions>

                        <portfolioManagerOptions>
                            <url>${portfolioManagerUrl}</url>
                            <token>${portfolioManagerToken}</token>
                            <clientKeystoreFile>${portfolioManagerClientKeystoreFile}</clientKeystoreFile>
                            <clientTruststoreFile>${portfolioManagerClientTruststoreFile}</clientTruststoreFile>
                            <clientKeystorePassword>${portfolioManagerClientKeystorePassword}</clientKeystorePassword>
                            <clientTruststorePassword>${portfolioManagerClientTruststorePassword}
                            </clientTruststorePassword>
                        </portfolioManagerOptions>

                        <overwriteOptions>
                            <forceDisablePortfolioManager>false</forceDisablePortfolioManager>
                            <forceEnableLocalResolve>false</forceEnableLocalResolve>
                            <forceEnableLocalScan>false</forceEnableLocalScan>
                        </overwriteOptions>
                    </configuration>
                </execution>
            </executions>
        </plugin>
    </plugins>
</build>
```

The local goal accepts all of the shared parameters shown in the GitLab example, including the artifact resolver, scan,
Maven, setup, vulnerability mirror, portfolio manager, and overwrite options.

#### Shared Parameters

| Parameter                    | Required | Description                                                                                        |
|------------------------------|----------|----------------------------------------------------------------------------------------------------|
| `pipelineConfigPath`         | Yes      | Path to the pipeline configuration YAML file.                                                      |
| `outputFile`                 | Yes      | Path of the generated pipeline file, including its file extension.                                 |
| `workbenchDir`               | Yes      | Workbench directory containing project-specific resources and configurations.                      |
| `workspaceDir`               | Yes      | Workspace directory in which resources and assets required or produced by the pipeline are stored. |
| `kontinuumDir`               | No       | Compatible installation of metaeffekt-kontinuum. Defaults to `/usr/src/metaeffekt-kontinuum/`.     |
| `mavenCliOpts`               | No       | Additional Maven flags or options passed to every Maven call in the pipeline.                      |
| `localMavenRepo`             | No       | Local Maven repository directory, useful for speeding up pipeline executions across runs.          |
| `artifactResolverConfigFile` | No       | Resolver configuration file. Only required if the resolve step is forcibly enabled.                |
| `artifactResolverProxyFile`  | No       | Resolver proxy file. Only required if the resolve step is forcibly enabled.                        |
| `scanPropertiesFile`         | No       | Scan properties file. Only required if the scan step is forcibly enabled.                          |
| `setupCommand`               | No       | A Bash command, or a series of commands, executed before every pipeline execution step.            |
| `vulnerabilityMirrorDir`     | No       | Directory in which the vulnerability mirror index is saved.                                        |
| `vulnerabilityMirrorUrl`     | No       | URL from which the vulnerability mirror index archive is downloaded.                               |

#### GitLab-Specific Parameters

| Parameter                 | Required | Description                                                                                                                    |
|---------------------------|----------|--------------------------------------------------------------------------------------------------------------------------------|
| `containerImage`          | Yes      | Container image used to run all pipeline jobs. Usually a version of the metaeffekt-kontinuum-runtime container.                |
| `runnerTag`               | No       | Tag assigned to every GitLab job. Required if a runner only picks up jobs with a specific tag.                                 |
| `containerPatchDirectory` | No       | Container patch directory used for development purposes. Its contents are copied into the container before each job execution. |

#### Local-Specific Parameters

| Parameter              | Required | Description                                                                             |
|------------------------|----------|-----------------------------------------------------------------------------------------|
| `executionEnvironment` | No       | Environment in which the pipeline runs. Either `UNIX` or `WINDOWS`. Defaults to `UNIX`. |

#### `termsMetadataOptions`

| Parameter      | Default     | Description                                                      |
|----------------|-------------|------------------------------------------------------------------|
| `password`     | –           | Password for the Terms metadata service.                         |
| `userkeysFile` | –           | User keys file used to access the Terms metadata service.        |
| `source`       | `ae-kosmos` | Terms metadata source, for example `ae-kosmos` or `ae-universe`. |

#### `portfolioManagerOptions`

| Parameter                  | Default | Description                                                                 |
|----------------------------|---------|-----------------------------------------------------------------------------|
| `url`                      | –       | Portfolio Manager service URL.                                              |
| `token`                    | –       | Portfolio Manager authentication token.                                     |
| `clientKeystoreFile`       | –       | Client keystore file. Relative paths are resolved against `workbenchDir`.   |
| `clientTruststoreFile`     | –       | Client truststore file. Relative paths are resolved against `workbenchDir`. |
| `clientKeystorePassword`   | –       | Password for the client keystore.                                           |
| `clientTruststorePassword` | –       | Password for the client truststore.                                         |

#### `overwriteOptions`

| Parameter                      | Default | Description                                       |
|--------------------------------|---------|---------------------------------------------------|
| `forceDisablePortfolioManager` | `false` | Forces the Portfolio Manager step to be disabled. |
| `forceEnableLocalResolve`      | `false` | Forces local artifact resolution to be enabled.   |
| `forceEnableLocalScan`         | `false` | Forces local scanning to be enabled.              |

The examples use Maven property placeholders so that credentials and environment-specific values can be supplied from
`.local.properties`, `settings.xml`, or the command line. We strongly recommend not to define these parameters in the
pom,
as they might vary between projects or contain passwords and secrets.

### Pipeline Configuration File

The file referenced by `pipelineConfigPath` is a custom pipeline configuration file, the format for which is shown
below.
Before the pipeline generation is triggered, a validation step collects all present misconfigurations and either
produces
warnings or errors, depending on whether a pipeline can be generated or not.

A minimal configuration only needs project metadata and at least one asset with an ID, a
reference inventory, and its own resolver:

```yaml
projectProperties:
  project:
    id: "sample-project"
  assets:
    - id: "sample-asset"
      reference: "inventories/sample/inventory"
      urlResolver:
        url: "https://example.com/sample-asset-1.0.0.zip"
```

#### Top-Level Sections

| Section             | Required | Description                                                           |
|---------------------|----------|-----------------------------------------------------------------------|
| `projectProperties` | Yes      | Project metadata and the asset tree to analyze.                       |
| `reports`           | No       | Report definitions selecting assets and report types.                 |
| `dashboards`        | No       | Dashboard definitions selecting assets.                               |
| `overviews`         | No       | Overview definitions selecting assets.                                |
| `portfolioManager`  | No       | Portfolio Manager integration settings.                               |
| `options`           | No       | Global execution and enrichment options. Defaults apply when omitted. |

`projectProperties` must contain a `project` object and a non-empty top-level `assets` list.

#### `projectProperties`

##### `project`

| Field     | Required    | Description                                                                                                      |
|-----------|-------------|------------------------------------------------------------------------------------------------------------------|
| `id`      | Yes         | Unique project identifier. Must not be blank.                                                                    |
| `tenant`  | Conditional | Required when vulnerability enrichment is triggered by a dashboard or by a `CR`, `VR`, or `VSR` report.          |
| `name`    | No          | Human-readable project name. |
| `version` | No          | Project version.                                                                                                  |

##### `assets`

| Field               | Required    | Description                                                                                                                                    |
|---------------------|-------------|------------------------------------------------------------------------------------------------------------------------------------------------|
| `id`                | Yes         | Unique asset identifier across all nesting levels. Must not be blank.                                                                          |
| `reference`         | Yes         | Reference inventory directory or file, relative to the workbench directory. Top-level assets must set it; nested assets inherit it when blank. |
| `name`              | Yes           |  Asset name. Used in documents and file names.                                                                      |
| `version`           | Yes          | Asset version. Inherited from the parent when blank.                                                       |
| `assessmentId`      | Conditional | Required when the asset is listed in a dashboard or in a `CR`, `VR`, or `VSR` report.                                                          |
| `context`      | Conditional | Required when the asset is listed in a dashboard or in a `CR`, `VR`, or `VSR` report.                                                          |
| `type`              | No          | Asset type: `default`, `windows`, or `linux`. Defaults to `default`; `windows` and `linux` require a `urlResolver` to be set.                            |
| `urlResolver`       | Conditional | Downloads the asset from a URL or file URL. A top-level asset requires a resolver; a nested asset may omit it and use its parent's inventory.  |
| `mavenResolver`     | Conditional | Downloads the asset as a Maven artifact. A top-level asset requires a resolver; a nested asset may omit it.                                    |
| `containerResolver` | Conditional | Downloads the asset as a container image. A top-level asset requires a resolver; a nested asset may omit it.                                   |
| `extractionScript`  | No          | Kotlin script applied to the asset inventory.                                                                                                  |
| `inventory`         | No          | Inventory file name of the asset, used in all stages. Defaults to `<id>-inventory.xlsx`.                                                       |
| `assets`            | No          | Nested child assets.                                                                                                                           |

Each asset may define at most one resolver. Nested assets inherit `version`, `reference`,
and `context` from their direct parent when those fields are blank; inheritance cascades
through all nesting levels. `id`, `name`, `assessmentId`, and resolvers are not inherited.

The `GROUP` stage copies the inventories of all assets of a report into one directory.
Assets of the same report therefore need different `inventory` names, otherwise they
overwrite each other.

##### `urlResolver`

| Field                | Required    | Description                                                                                                                           |
|----------------------|-------------|---------------------------------------------------------------------------------------------------------------------------------------|
| `url`                | Conditional | A valid URL. Either `url` or `urlPattern` must be set.                                                                                |
| `urlPattern`         | Conditional | URL pattern supporting `${name}` and `${version}` placeholders. The corresponding asset fields must be set. Used when `url` is blank. |
| `username`           | No          | Username for authentication.                                                                                                          |
| `password`           | No          | Password for authentication.                                                                                                          |
| `token`              | No          | Token for authentication.                                                                                                             |
| `headerName`         | No          | Name of a custom request header.                                                                                                      |
| `headerValue`        | No          | Value of the custom request header.                                                                                                   |
| `excludePatternFile` | No          | Extraction exclude-pattern file, used for `windows` and `linux` assets.                                                               |

A relative `file:` URL is resolved against the workbench directory.

##### `mavenResolver`

| Field             | Required       | Description                                                                          |
|-------------------|----------------|--------------------------------------------------------------------------------------|
| `groupId`         | Yes | Maven group ID.                                                                      |
| `artifactId`      | Yes             | Maven artifact ID. |
| `artifactVersion` | Yes | Maven artifact version.                                                              |
| `repoUrl`         | No             | Maven repository URL. Defaults to `https://repo1.maven.org/maven2`.                  |

##### `containerResolver`

| Field     | Required       | Description                                      |
|-----------|----------------|--------------------------------------------------|
| `image`   | Yes | Container image name.                            |
| `tag`     | Yes | Container image tag.                             |
| `repoUrl` | No             | Container registry URL. Defaults to `docker.io`. |

##### `extractionScript`

Advanced extraction process for assets requiring additional steps and filtering.

| Field       | Required       | Description                                                                                        |
|-------------|----------------|----------------------------------------------------------------------------------------------------|
| `script`    | Yes | Path to the Kotlin script. Must not be blank.                                                      |
| `params`    | No             | Map of additional parameters passed to the script. Keys and values must not contain single quotes. |

The script writes the inventory named by the asset's `inventory` field.

#### `reports`

Each report entry selects the assets to include, the document types to generate, and the
locales to render. Each report entry generates a report of each type based on ALL listed assets in that report entry. For assets to be
documented and treated separately a new report entry has to be added.

```yaml
reports:
  - id: "sample-report"
    assetIds: [ "sample-asset" ]
    types: [ "VR" ]
    locales: [ "en_US" ]
    productName: "Sample Product"
    productVersion: "1.0.0"
    organization: "Example Organization"
    classificationRating: "DEFAULT"
    controlRating: "DEFAULT"
```

| Field                  | Required | Description                                                                                           |
|------------------------|----------|-------------------------------------------------------------------------------------------------------|
| `id`                   | No       | Report group identifier. Defaults to `group-1`, `group-2`, and so on in configuration order.          |
| `assetIds`             | Yes      | Non-empty list of existing asset IDs.                                                                 |
| `types`                | Yes      | Non-empty list of report type keys.                                                                   |
| `locales`              | Yes      | Non-empty list of supported locales: `en_US` or `de_DE` (aliases such as `en` and `de` are accepted). |
| `productName`          | Yes      | Product name used in the generated report.                                                            |
| `productVersion`       | Yes      | Product version used in the generated report.                                                         |
| `organization`         | No       | Organization shown in the report.                                                                     |
| `classificationRating` | No       | Security classification of the report.                                                                |
| `controlRating`        | No       | Control rating of the report.                                                                         |
| `productWatermark`     | No       | Watermark printed on report pages.                                                                    |
| `overviewAdvisors`     | No       | Advisory sources enabled for vulnerability reports.                                                   |
| `preReportFilterFile`  | No       | Kotlin script used to filter the report input inventory.                                              |
| `period`               | No       | Query period for cert reports.                                                                        |

If a `period` is configured, both values must be non-blank and must not contain single
quotes:

| Field          | Default  | Description                |
|----------------|----------|----------------------------|
| `period.since` | `1 week` | Start of the query period. |
| `period.until` | `now`    | End of the query period.   |

The `period` is only used by `CR` reports. Configuring it on another report type is
accepted but logged as a warning.

##### Report Types

| Key   | Name                          | Requires scan | Requires vulnerability enrichment |
|-------|-------------------------------|---------------|-----------------------------------|
| `CR`  | Cert Report                   | No            | Yes                               |
| `VR`  | Vulnerability Report          | No            | Yes                               |
| `VSR` | Vulnerability Summary Report  | No            | Yes                               |
| `SDA` | Software Distribution Annex   | Yes           | No                                |
| `LD`  | License Documentation         | Yes           | No                                |
| `ILD` | Initial License Documentation | Yes           | No                                |
| `CA`  | Custom Annex                  | No            | No                                |

Reports that require vulnerability enrichment also cause the project `tenant` and the
`assessmentId` and `context` of their assets to become required.

#### `dashboards`

Each dashboard entry generates a vulnerability dashboard for the listed assets. In comparison
to the report section, each asset listed here produces its own dashboard.

```yaml
dashboards:
  - assetIds: [ "sample-asset" ]
    assessmentApi: "https://example.com/assessments"
```

| Field           | Required | Description                                                                          |
|-----------------|----------|--------------------------------------------------------------------------------------|
| `assetIds`      | Yes      | Non-empty list of existing asset IDs.                                                |
| `assessmentApi` | No       | Assessment API passed to dashboard generation as `env.vulnerability.assessment.api`. |

Any dashboard triggers vulnerability enrichment for its assets. This makes the project
`tenant`, the affected assets' `assessmentId` and `context`, and
`options.enrichment.securityPolicyFile` required.

#### `overviews`

Each overview entry generates an overview for the listed assets.

```yaml
overviews:
  - assetIds: [ "sample-asset" ]
```

| Field      | Required | Description                           |
|------------|----------|---------------------------------------|
| `assetIds` | Yes      | Non-empty list of existing asset IDs. |

#### `portfolioManager`

The presence of this section enables Portfolio Manager integration.

```yaml
portfolioManager:
  project: "sample-project"
```

| Field     | Required       | Description                                                      |
|-----------|----------------|------------------------------------------------------------------|
| `project` | Yes, when used | Project name in the Portfolio Manager server. Must not be blank. |

#### `options`

##### `options.global`

| Field                | Default | Description                                                                          |
|----------------------|---------|--------------------------------------------------------------------------------------|
| `enableSpdxBom`      | `false` | Generates an SPDX SBOM.                                                              |
| `enableCycloneDxBom` | `false` | Generates a CycloneDX SBOM.                                                          |
| `bomOrganization`    | –       | Organization used in generated BOMs. Required when either BOM option is enabled.     |
| `bomOrganizationUrl` | –       | Organization URL used in generated BOMs. Required when either BOM option is enabled. |
| `debugParam`         | –       | Optional debug parameter passed to the grouping stage.                               |

##### `options.enrichment`

| Field                     | Default | Description                                                                                                              |
|---------------------------|---------|--------------------------------------------------------------------------------------------------------------------------|
| `securityPolicyFile`      | –       | Security policy file relative to the workbench directory. Required when reports or dashboards require assessment fields. |
| `securityPolicyActiveIds` | `[]`    | Active security policy configuration IDs.                                                                                |
| `activateMsrc`            | `true`  | Enables Microsoft Security Response Center advisory data.                                                                |
| `activateNvd`             | `true`  | Enables National Vulnerability Database enrichment.                                                                      |
| `activateCertFr`          | `true`  | Enables CERT-FR advisories.                                                                                              |
| `activateCertEu`          | `true`  | Enables CERT-EU advisories.                                                                                              |
| `activateCertSei`         | `true`  | Enables SEI CERT advisories.                                                                                             |
| `activateOsv`             | `true`  | Enables Open Source Vulnerabilities enrichment.                                                                          |
| `activateKev`             | `true`  | Enables CISA Known Exploited Vulnerabilities matching.                                                                   |
| `activateEpss`            | `true`  | Enables Exploit Prediction Scoring System enrichment.                                                                    |
| `activateEol`             | `true`  | Enables End-of-Life detection.                                                                                           |
| `activateCsaf`            | `true`  | Enables Common Security Advisory Framework enrichment.                                                                   |
| `osvProviders`            | –       | Optional OSV provider selection passed to enrichment.                                                                    |

#### Complete Example

```yaml
projectProperties:
  project:
    id: "sample-product"
    name: "Sample Product"
    version: "1.0.0"
    tenant: "sample-tenant"
  assets:
    - id: "backend-service"
      name: "backend-service"
      version: "1.0.0"
      reference: "inventories/backend-service/inventory"
      assessmentId: "backend-service"
      context: "local"
      urlResolver:
        url: "https://example.com/backend-service-1.0.0.zip"

reports:
  - id: "vulnerability-report"
    assetIds: [ "backend-service" ]
    types: [ "VR" ]
    locales: [ "en_US" ]
    productName: "Sample Product"
    productVersion: "1.0.0"
    organization: "Example Organization"
    classificationRating: "DEFAULT"
    controlRating: "DEFAULT"
    productWatermark: "INTERNAL"

dashboards:
  - assetIds: [ "backend-service" ]
    assessmentApi: "https://example.com/assessments"

overviews:
  - assetIds: [ "backend-service" ]

portfolioManager:
  project: "sample-product"

options:
  global:
    enableSpdxBom: true
    enableCycloneDxBom: true
    bomOrganization: "Example Organization"
    bomOrganizationUrl: "https://example.com"
  enrichment:
    securityPolicyFile: "policies/security-policy.json"
    securityPolicyActiveIds: [ "base_configuration" ]
```

