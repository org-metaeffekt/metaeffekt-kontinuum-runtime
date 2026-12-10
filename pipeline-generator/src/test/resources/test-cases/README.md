# Test Cases

A test case `tc-NNNN` provides a workbench and a workspace for one or more configurations `tc-NNNN-NN`. Each
configuration is checked by a test class in `org.metaeffekt.kontinuum.runtime.testcases`. The prefix of a test method
names what it checks:

| Prefix            | Check                                                                                           |
|:------------------|:------------------------------------------------------------------------------------------------|
| `localPipeline_`  | The local pipeline is generated, and single steps of it are checked (processor and parameters). |
| `gitlabPipeline_` | The GitLab pipeline is generated, and the parameters of the processors are checked.             |
| `execution_`      | System test: the local pipeline is executed, and the produced files are checked.               |

| Configuration | Scenario                                                                                         |
|:--------------|:-------------------------------------------------------------------------------------------------|
| `tc-0001-01`  | An extraction script selects the inventory of an artifact from a prepared inventory.             |
| `tc-0002-01`  | The period of cert reports is passed to the report processor.                                    |
| `tc-0003-01`  | A Windows appliance is extracted, split into parts and an inventory is selected by a script.     |
| `tc-0004-01`  | The inventories of all stages are named after the asset-level `inventory` or the default.        |
| `tc-0005-01`  | The prepared inventory is uploaded to the portfolio manager and the report inventory downloaded. |
| `tc-0006-01`  | The sources of a license documentation are aggregated from the merged inventory.                 |
| `tc-0007-01`  | The licenses of an initial license documentation are aggregated from the merged inventory.       |
| `tc-0010-01`  | SPDX generation enabled: `inventory-to-spdx` in the prepare and summarize stage.                 |
| `tc-0010-02`  | SPDX generation disabled, CycloneDX enabled: no SPDX document is created.                        |
| `tc-0011-01`  | CycloneDX generation enabled: `inventory-to-cyclonedx` in the prepare and summarize stage.       |
| `tc-0011-02`  | No options: no SBOM is created.                                                                  |
| `tc-0012-01`  | SBOM generation for an empty inventory (headers only) and for an inventory with content.         |
| `tc-0013-01`  | An asset of type `cyclonedx` is converted to an inventory.                                       |
| `tc-0013-02`  | A CycloneDX document with an empty components array is converted to an (empty) inventory.        |
| `tc-0015-01`  | A vulnerability report (VR) in English for a single asset (needs the vulnerability mirror).  |
| `tc-0016-01`  | VR (English and German) and CR for a single asset, checked in both pipelines and executed.   |
| `tc-0017-01`  | VR and CR for two assets in one report entry, and a second entry for one asset.              |
| `tc-0018-01`  | SDA for a single asset (two languages) and two assets (execution needs Kosmos).              |
| `tc-0019-01`  | VSR for a single asset.                                                                      |

System tests require a Kontinuum checkout and fail otherwise. The checkout is configured by `ae.kontinuum.dir` in
the `.local.properties` of the runtime root. Generation tests do not require Kontinuum.

The local and the GitLab pipeline are generated with the workbench checkout configured by `ae.workbench.dir` in the
`.local.properties`. Without the property, the workbench of the test case is used.

System tests of license documentations also require the TMD credentials `tmd.password` and `tmd.userkeys.file`
(absolute path of the keys file) in the `.local.properties` and fail without them. The first run downloads the
TMD artifact from the metaeffekt Maven repository. A system test may stop after a given step, e.g. before the document
generation, which requires the report templates of a workbench.

System tests of vulnerability reports (VR, VSR, CR) also require the settings of the vulnerability mirror in the
`.local.properties` and fail without them: `vulnerability.mirror.dir` (the directory of the mirror, shared by all test
cases) and `vulnerability.mirror.url` (the archive of the mirror index). The pipeline downloads the mirror at most once
a day.

System tests are tagged with `@Tag(SYSTEM)` (tag `system`). They are excluded by default and run with the profile
`system-tests`, as in Jenkins, together with all other tests or on their own:

```
mvn -pl pipeline-generator test -Psystem-tests
mvn -pl pipeline-generator test -Psystem-tests -DincludedTestGroups=system
```

System tests that generate report documents are also tagged with `@Tag(SLOW)` (tag `slow`). They take much longer,
so the profile `system-tests` excludes them. The profile `slow-tests` runs all tests including them, or only them:

```
mvn -pl pipeline-generator test -Pslow-tests
mvn -pl pipeline-generator test -Pslow-tests -DincludedTestGroups=slow
```

## Naming

The test case and the configuration are derived from the name of the test class, so no further mapping is needed:

| Element                | Pattern                                          | Example                                    |
|:-----------------------|:-------------------------------------------------|:-------------------------------------------|
| Test class             | `TestCase<NNNN>Config<NN>Test`                   | `TestCase0001Config02Test`                 |
| Configuration template | `tc-<NNNN>/workbench/tc-<NNNN>-<NN>-config.yaml` | `tc-0001/workbench/tc-0001-02-config.yaml` |
| Result directory       | `target/test-cases/tc-<NNNN>-<NN>/`              | `target/test-cases/tc-0001-02/`            |

To add a configuration, add the template to the workbench of the test case and a test class named after it. A test
class whose name does not match the pattern, or whose template does not exist, fails.

## Layout

```
test-cases/
  shared/workbench/        resources shared by all test cases (e.g. the reference inventory)
  tc-NNNN/workbench/       workbench of the test case: configuration templates, scripts, inventories
  tc-NNNN/workspace/       prepared inputs of the test case (e.g. an already extracted inventory)
```

The workbench and the workspace are shared by all configurations of a test case.

## Configuration Templates

The configurations in `tc-NNNN/workbench/` are templates. All paths in them use placeholders, which the test replaces
with absolute paths before the configuration is used:

| Placeholder               | Replaced with                              |
|:--------------------------|:-------------------------------------------|
| `${workspace.dir}`        | `test-cases/tc-NNNN/workspace`             |
| `${workbench.dir}`        | `test-cases/tc-NNNN/workbench`; deprecated |
| `${local.workbench.dir}`  | `test-cases/tc-NNNN/workbench`             |
| `${shared.workbench.dir}` | `test-cases/shared/workbench`              |

The test writes the resolved configuration to its result directory and only uses that copy for loading the
configuration, generating the pipeline and executing it. A placeholder left after the replacement fails the test.
The runtime does not replace placeholders. The replacement is implemented once in `AbstractTestCase` and shared by
all test classes.

## Results

The result directory of a test class contains the resolved configuration, the generated pipelines in `working/`, the
log of the executed pipeline in `pipeline.log` and the workspace of the pipeline in `workspace/<project id>/`.

The result directory is cleaned once before the tests of a class. The local pipeline is executed at most once per
class, so all system tests of a class check the same result, and the result is kept after the run.
