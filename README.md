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
| `placeholderValuesFile`      | No       | File providing the values of the `${...}` placeholders used by the pipeline configuration.         |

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

#### Placeholder Values

The pipeline configuration may use `${AE_KEY}` placeholders in any string value; they are resolved before the
configuration is validated. The values are supplied through `placeholderValuesFile`, which contains one `KEY=value`
entry per line:

```properties
# Values are taken literally; only the key is trimmed.
AE_ASSET_URL=https://example.com/sample-asset-1.0.0.zip
AE_SECRET_TOKEN=s3cr3t
```

- A line is split at its **first** `=`; the key is trimmed and the value is used verbatim. No escape processing is
  applied, so URLs, regular expressions and Windows paths survive unchanged.
- Blank lines and lines starting with `#` are ignored. Files with CRLF line endings are accepted.
- Keys must match `[A-Za-z_][A-Za-z0-9_.-]*` and must not be used twice.
- Values must be single-line. Empty values are allowed.
- Every placeholder used by the configuration must have a value, otherwise generation fails and reports all missing
  placeholders with their location in the configuration. Values that are not used only produce a warning.

The placeholder syntax, the built-in `name` and `version` placeholders of `urlResolver.urlPattern`, and the escaping
of literal `${...}` are documented in
[pipeline-configuration.md](pipeline-configuration.md#11-placeholders).

**Sensitive placeholders.** Values of `urlResolver.username`, `password`, `token` and `headerValue`, as well as every
value whose key starts with `AE_SECRET_`, are never written into a generated GitLab pipeline. They are replaced by
references that the generated jobs resolve from their environment at runtime, for example:

```yaml
-Dparam.token="${AE_SECRET_TOKEN}"
```

Each job that uses such a reference starts with a guard that fails the job when the variable is not available:

```sh
: "${AE_SECRET_TOKEN?Missing placeholder AE_SECRET_TOKEN}"
```

The variables must therefore be available in the child pipeline. When the child pipeline is triggered from a parent
pipeline, forward the pipeline variables:

```yaml
trigger:
  include:
    - artifact: dynamic-pipeline.yml
      job: generate-dynamic-pipeline
  strategy: depend
  forward:
    yaml_variables: true
    pipeline_variables: true
```

Sensitive placeholders cannot be used in values that the generator needs to compute job names, ids, paths,
dependencies or file names; such a configuration is rejected. Use a non-sensitive placeholder for those fields.

The local goal accepts the same file, but resolves every placeholder into the generated script.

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

The complete reference of all sections and fields is documented in
[pipeline-configuration.md](pipeline-configuration.md).
