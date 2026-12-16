# Test Cases

A test case `tc-NNNN` provides a workbench and a workspace for one or more configurations `tc-NNNN-NN`. Each
configuration is checked by a test class in `org.metaeffekt.kontinuum.runtime.testcases`. The prefix of a test method
names what it checks:

| Prefix            | Check                                                                                           |
|:------------------|:------------------------------------------------------------------------------------------------|
| `localPipeline_`  | The local pipeline is generated, and single steps of it are checked (processor and parameters). |
| `gitlabPipeline_` | The GitLab pipeline is generated, and the parameters of the processors are checked.             |
| `execution_`      | System test: the local pipeline is executed, and the produced files are checked.               |

System tests require a Kontinuum checkout and fail otherwise. The checkout is configured by `ae.kontinuum.dir` in
the `.local.properties` of the runtime root. Generation tests do not require Kontinuum.

The local and the GitLab pipeline are generated with the workbench checkout configured by `ae.workbench.dir` in the
`.local.properties`. Without the property, the workbench of the test case is used.

System tests of license documentations also require the TMD credentials `tmd.password` and `tmd.userkeys.file`
(absolute path of the keys file) in the `.local.properties` and fail without them. The first run downloads the
TMD artifact from the metaeffekt Maven repository. A system test may stop after a given step, e.g. before the document
generation, which requires the report templates of a workbench.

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
