package org.metaeffekt.kontinuum.runtime.testcases;

import org.apache.commons.lang3.StringUtils;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import org.metaeffekt.core.inventory.processor.model.Artifact;
import org.metaeffekt.core.inventory.processor.reader.InventoryReader;
import org.metaeffekt.core.util.FileUtils;
import org.metaeffekt.core.util.PropertiesUtils;
import org.metaeffekt.kontinuum.runtime.generator.gitlab.GitlabPipeline;
import org.metaeffekt.kontinuum.runtime.generator.local.LocalPipeline;
import org.metaeffekt.kontinuum.runtime.generator.shared.PipelineConfigurationLoader;
import org.metaeffekt.kontinuum.runtime.models.gitlab.GitlabConfiguration;
import org.metaeffekt.kontinuum.runtime.models.local.LocalConfiguration;
import org.metaeffekt.kontinuum.runtime.models.shared.PipelineConfiguration;
import org.metaeffekt.kontinuum.runtime.models.shared.Processors;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;
import org.metaeffekt.kontinuum.runtime.models.shared.TermsMetadataOptions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Base class of the test cases. The test case and its configuration are derived from the class name
 * {@code TestCase<NNNN>Config<NN>Test}, e.g. {@code TestCase0001Config02Test} uses the configuration template
 * {@code tc-0001/workbench/tc-0001-02-config.yaml} and writes its results to {@code target/test-cases/tc-0001-02/}.
 * <p>
 * Before the tests of a class, the result directory is cleaned and the placeholders of the configuration template
 * are replaced with absolute paths. The tests generate the local or GitLab pipeline from this resolved copy and check
 * it with {@link GeneratedPipeline}. System tests (tagged {@value #SYSTEM}) also execute the local pipeline. It
 * is executed from the result directory, not from the workbench, so paths must not work by accident. Tests are
 * never skipped: they fail if a prerequisite is missing, i.e. the Kontinuum checkout, the workbench checkout (report
 * system tests), the TMD credentials (license system tests) and the settings of the vulnerability mirror (system tests
 * of vulnerability reports), which all test cases share.
 * <p>
 * One instance is used for all tests of a class, so the local pipeline is executed at most once and all system
 * tests of a class check the same result, which is kept after the run. See {@code test-cases/README.md} for the
 * layout and the placeholders of the templates.
 */
@Slf4j
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class AbstractTestCase {

    /**
     * Tag of the tests that execute the local pipeline. System tests take long and require a Kontinuum checkout, so
     * they only run with the profile {@code system-tests} ({@code -Psystem-tests}).
     */
    protected static final String SYSTEM = "system";

    /**
     * Tag of the system tests that generate report documents. They take much longer than the other system tests, so
     * the profile {@code system-tests} excludes them and they only run with the profile {@code slow-tests}
     * ({@code -Pslow-tests}).
     */
    protected static final String SLOW = "slow";

    private static final Pattern CLASS_NAME = Pattern.compile("TestCase(\\d{4})Config(\\d{2})Test");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([^}]+)}");

    private static final Path TEST_CASES_BASE_DIR = Path.of("src/test/resources/test-cases").toAbsolutePath().normalize();
    private static final Path RESULTS_BASE_DIR = Path.of("target/test-cases").toAbsolutePath().normalize();
    private static final Path SHARED_WORKBENCH_DIR = TEST_CASES_BASE_DIR.resolve("shared").resolve("workbench");

    private static final Path LOCAL_PROPERTIES_FILE = Path.of("../.local.properties").toAbsolutePath().normalize();
    private static final Properties LOCAL_PROPERTIES = readLocalProperties();

    private static final String KONTINUUM_DIR_PROPERTY = "ae.kontinuum.dir";

    private static final String TMD_PASSWORD_PROPERTY = "tmd.password";
    private static final String TMD_USERKEYS_FILE_PROPERTY = "tmd.userkeys.file";

    private static final TermsMetadataOptions TERMS_METADATA_OPTIONS = resolveTermsMetadataConfiguration();

    private static final String WORKBENCH_DIR_PROPERTY = "ae.workbench.dir";

    private static final String MIRROR_DIR_PROPERTY = "vulnerability.mirror.dir";
    private static final String MIRROR_URL_PROPERTY = "vulnerability.mirror.url";

    private static final String LOCAL_PIPELINE_FILE = "pipeline.sh";
    private static final String GITLAB_PIPELINE_FILE = "gitlab-ci.yml";
    private static final String PIPELINE_LOG_FILE = "pipeline.log";

    private static final long TIMEOUT_MINUTES = 10;

    /**
     * By default, logging to file is activated. Set to <code>false</code> to deactivate file logging and log to console.
     */
    private static final boolean LOG_TO_FILE = true;

    /** The test case, e.g. {@code tc-0001}. */
    private final String testCaseId;

    /** The configuration of the test case, e.g. {@code tc-0001-02}. */
    private final String configId;

    private final Path kontinuumDir;
    private final Path testCaseWorkbenchDir;
    private final Path testCaseWorkspaceDir;
    private final Path resultBaseDir;
    private final Path resultWorkingDir;
    private final Path resultWorkspaceDir;
    private final Path workbenchDir;

    /** The configuration of the resolved template, loaded once for all tests of the class. */
    private PipelineConfiguration configuration;

    private boolean localPipelineExecuted;
    private Throwable localPipelineFailure;

    protected AbstractTestCase() {
        Matcher className = CLASS_NAME.matcher(getClass().getSimpleName());
        if (!className.matches()) {
            throw new IllegalStateException("Test case class " + getClass().getSimpleName()
                                            + " must be named TestCase<NNNN>Config<NN>Test, e.g. TestCase0001Config01Test.");
        }
        testCaseId = "tc-" + className.group(1);
        configId = testCaseId + "-" + className.group(2);

        testCaseWorkbenchDir = TEST_CASES_BASE_DIR.resolve(testCaseId).resolve("workbench");
        testCaseWorkspaceDir = TEST_CASES_BASE_DIR.resolve(testCaseId).resolve("workspace");
        resultBaseDir = RESULTS_BASE_DIR.resolve(configId);
        resultWorkingDir = resultBaseDir.resolve("working");
        resultWorkspaceDir = resultBaseDir.resolve("workspace");

        kontinuumDir = requireDirSetting(KONTINUUM_DIR_PROPERTY);
        workbenchDir = requireDirSetting(WORKBENCH_DIR_PROPERTY);
    }

    @BeforeAll
    void prepareResultDir() throws IOException {
        FileUtils.deleteDirectory(resultBaseDir.toFile());
        configuration = new PipelineConfigurationLoader().readConfig(resolveConfigTemplate().toFile());
    }

    /**
     * Generates the local pipeline script of the configuration and writes it to the result directory. The configured
     * TMD credentials are passed, so the script contains them.
     *
     * @return the generated script
     *
     * @throws IOException if the script cannot be written
     */
    protected GeneratedPipeline generateLocalPipeline() throws IOException {
        LocalConfiguration localConfiguration = LocalConfiguration.builder()
                .WORKBENCH_DIR(getWorkbenchDir().toString())
                .WORKSPACE_DIR(resultWorkspaceDir.toString())
                .KONTINUUM_DIR(kontinuumDir.toString())
                .VULNERABILITY_MIRROR_DIR(getMirrorDir())
                .VULNERABILITY_MIRROR_URL(getSetting(MIRROR_URL_PROPERTY))
                .termsMetadataOptions(TERMS_METADATA_OPTIONS)
                .build();
        String script = new LocalPipeline(configuration, localConfiguration).generatePipeline();
        write(resultWorkingDir.resolve(LOCAL_PIPELINE_FILE), script);
        return new GeneratedPipeline(script);
    }

    /**
     * Generates the GitLab pipeline of the configuration and writes it to the result directory. It uses the same
     * workbench as the local pipeline, so both pipelines pass the same workbench paths.
     *
     * @return the generated pipeline
     *
     * @throws IOException if the pipeline cannot be written
     */
    protected GeneratedPipeline generateGitlabPipeline() throws IOException {
        GitlabConfiguration gitlabConfiguration = GitlabConfiguration.builder()
                .WORKBENCH_DIR(getWorkbenchDir().toString())
                .WORKSPACE_DIR(resultWorkspaceDir.toString())
                .KONTINUUM_DIR(kontinuumDir.toString())
                .VULNERABILITY_MIRROR_DIR(getMirrorDir())
                .VULNERABILITY_MIRROR_URL(getSetting(MIRROR_URL_PROPERTY))
                .MAVEN_CLI_OPTS("-q")
                .build();
        String pipeline = new GitlabPipeline(configuration, gitlabConfiguration).generatePipeline();
        write(resultWorkingDir.resolve(GITLAB_PIPELINE_FILE), pipeline);
        return new GeneratedPipeline(pipeline);
    }

    /**
     * Generates and executes the local pipeline of the configuration. The pipeline is executed at most once per test
     * class; later calls reuse the result or fail with the error of the first execution. Fails the test if no
     * Kontinuum checkout is available.
     *
     * @throws Exception if the pipeline cannot be generated or executed
     */
    protected void runLocalPipeline() throws Exception {
        runLocalPipeline(GeneratedPipeline::toString);
    }

    /**
     * Like {@link #runLocalPipeline()}, but executes the local pipeline only up to and including the given step. Used
     * when later steps require resources the test case does not provide, e.g. the report templates required by the
     * document generation.
     *
     * @param stage     the stage of the last executed step
     * @param processor the processor of the last executed step
     * @param context   the asset id, the report group or {@code pipeline}
     *
     * @throws Exception if the pipeline cannot be generated or executed
     */
    protected void runLocalPipelineUntil(Stage stage, Processors processor, String context) throws Exception {
        runLocalPipeline(pipeline -> pipeline.until(stage, processor, context));
    }

    private void runLocalPipeline(Function<GeneratedPipeline, String> toScript) throws Exception {
        assertTrue(Files.isDirectory(kontinuumDir.resolve("processors")),
                "Kontinuum checkout not found at [" + kontinuumDir + "], set [" + KONTINUUM_DIR_PROPERTY + "].");
        if (localPipelineExecuted) {
            if (localPipelineFailure != null) {
                fail("Execution of the local pipeline already failed in an earlier test.", localPipelineFailure);
            }
            return;
        }

        localPipelineExecuted = true;
        try {
            Path scriptFile = resultWorkingDir.resolve(LOCAL_PIPELINE_FILE);
            write(scriptFile, toScript.apply(generateLocalPipeline()));
            runScript(scriptFile);
        } catch (Exception | AssertionError e) {
            localPipelineFailure = e;
            throw e;
        }
    }

    /**
     * Fails the test if no TMD credentials are configured. The processors of license documentations, e.g.
     * {@code apply-business-case} and {@code aggregate-licenses}, require them. The keys file must exist, so the
     * placeholder of the {@code .local.properties.template} fails the test with this message instead of failing the
     * pipeline.
     */
    protected void assertTmdConfigured() {
        String userkeysFile = TERMS_METADATA_OPTIONS.getUserkeysFile();
        boolean keysFileExists = userkeysFile != null && Files.isRegularFile(Path.of(userkeysFile));
        assertTrue(TERMS_METADATA_OPTIONS.getPassword() != null && keysFileExists,
                "TMD credentials not configured, set " + TMD_PASSWORD_PROPERTY + " and " + TMD_USERKEYS_FILE_PROPERTY
                + " (path of an existing keys file) in [" + LOCAL_PROPERTIES_FILE + "] or with -D<key>=<value>.");
    }

    //region Getters

    protected Path getTestCaseWorkbenchDir() {
        return testCaseWorkbenchDir;
    }

    protected Path getTestCaseWorkspaceDir() {
        return testCaseWorkspaceDir;
    }

    /**
     * Returns the workbench shared by all test cases.
     *
     * @return the shared workbench directory
     */
    protected Path getSharedWorkbenchDir() {
        return SHARED_WORKBENCH_DIR;
    }

    /**
     * Returns the workspace directory of the project, named after the project id of the configuration.
     *
     * @return the project workspace directory in the result directory
     */
    protected Path getResultProjectWorkspaceDir() {
        return resultWorkspaceDir.resolve(configuration.getProjectProperties().getProject().getId());
    }

    /**
     * Returns the workbench the local and the GitLab pipeline are generated with: the workbench checkout configured by
     * the setting {@code ae.workbench.dir}. Test cases may override it.
     *
     * @return the workbench directory of the pipelines
     */
    protected Path getWorkbenchDir() {
        return workbenchDir;
    }

    /**
     * Returns the absolute directory of the vulnerability mirror, or null if it is not configured. Null and not the
     * default of the environment, so the step {@code download-index} fails instead of creating a mirror relative to
     * the processor in the Kontinuum checkout.
     */
    private String getMirrorDir() {
        String mirrorDir = getSetting(MIRROR_DIR_PROPERTY);
        return StringUtils.isEmpty(mirrorDir) ? null : Path.of(mirrorDir).toAbsolutePath().normalize().toString();
    }

    //endregion

    /**
     * Returns a file of an asset in the project workspace, e.g. {@code 01_extracted/a/a-inventory.xlsx}.
     *
     * @param stage    the stage whose directory contains the file
     * @param assetId  the asset whose directory contains the file
     * @param fileName the name of the file
     *
     * @return the file in the result directory
     */
    protected Path stageFile(Stage stage, String assetId, String fileName) {
        return getResultProjectWorkspaceDir().resolve(stage.getStageDirectory()).resolve(assetId).resolve(fileName);
    }

    /**
     * Returns a file of a report entry in the project workspace, e.g. {@code 08_reported/ld/sources}.
     *
     * @param reportId the id of the report entry, which names the report directory
     * @param fileName the name of the file
     *
     * @return the file in the result directory
     */
    protected Path reportFile(String reportId, String fileName) {
        return stageFile(Stage.REPORT, reportId, fileName);
    }

    /**
     * Returns the document of a report entry in the project workspace, e.g. {@code 08_reported/vr/vr-VR-en_US.pdf}.
     *
     * @param reportId the id of the report entry, which names the report directory and the document
     * @param type     the key of the report type, e.g. {@code VR}
     * @param locale   the identifier of the locale, e.g. {@code en_US}
     *
     * @return the document in the result directory
     */
    protected Path reportDocument(String reportId, String type, String locale) {
        return reportFile(reportId, reportId + "-" + type + "-" + locale + ".pdf");
    }

    /**
     * Returns the artifacts of an inventory. Fails the test if the inventory does not exist.
     *
     * @param inventoryFile the inventory
     *
     * @return the artifacts of the inventory
     *
     * @throws IOException if the inventory cannot be read
     */
    protected static List<Artifact> readArtifacts(Path inventoryFile) throws IOException {
        assertFileExists(inventoryFile);
        return new InventoryReader().readInventory(inventoryFile.toFile()).getArtifacts();
    }

    protected static void assertFileExists(Path file) {
        assertTrue(Files.isRegularFile(file), "File was not created: " + file);
    }

    /**
     * Fails the test if the actual file does not exist or differs from the expected file.
     */
    protected static void assertSameContent(Path expected, Path actual) throws IOException {
        assertFileExists(actual);
        assertEquals(-1, Files.mismatch(expected, actual), "File " + actual + " differs from " + expected + ".");
    }

    private void runScript(Path scriptFile) throws Exception {
        Path logFile = resultBaseDir.resolve(PIPELINE_LOG_FILE);
        if (LOG_TO_FILE) {
            log.info("Running pipeline script [{}]. Output is written to [{}].", scriptFile, logFile);
        } else {
            log.info("Running pipeline script [{}].", scriptFile);
        }
        Instant start = Instant.now();

        ProcessBuilder processBuilder = new ProcessBuilder(List.of("bash", scriptFile.toString()))
            .directory(resultBaseDir.toFile())
            .redirectErrorStream(true);
        if (LOG_TO_FILE) {
            processBuilder.redirectOutput(logFile.toFile());
        } else {
            processBuilder.redirectOutput(ProcessBuilder.Redirect.INHERIT);
        }

        final Process process = processBuilder.start();

        if (!process.waitFor(TIMEOUT_MINUTES, TimeUnit.MINUTES)) {
            // also stop the Maven processes of the script, so none keeps writing to the shared mirror
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
            fail("Execution of the pipeline script timed out after " + TIMEOUT_MINUTES + " minutes:\n"
                    + Files.readString(logFile));
        }

        log.info("Pipeline script [{}] finished with exit code [{}] in [{}] seconds.",
                scriptFile, process.exitValue(), Duration.between(start, Instant.now()).toSeconds());

        assertEquals(0, process.exitValue(), (LOG_TO_FILE ?
                "Execution of the pipeline script failed: file:" + logFile.toFile().getAbsolutePath() :
                "Execution of the pipeline script failed."));
    }

    /**
     * Replaces the placeholders of the configuration template with absolute paths and writes the result to the
     * result directory. Only this copy is to be used by the test. Fails the test if the template does not exist or a
     * placeholder is left after the replacement.
     *
     * @return the resolved configuration file
     *
     * @throws IOException if the template cannot be read or the resolved configuration cannot be written
     */
    private Path resolveConfigTemplate() throws IOException {
        String configFileName = configId + "-config.yaml";
        Path template = testCaseWorkbenchDir.resolve(configFileName);
        assertTrue(Files.isRegularFile(template),
                "Configuration template of " + getClass().getSimpleName() + " not found: " + template);

        Map<String, Path> placeholders = Map.of(
                "workbench.dir", testCaseWorkbenchDir,
                "local.workbench.dir", testCaseWorkbenchDir,
                "workspace.dir", testCaseWorkspaceDir,
                "shared.workbench.dir", SHARED_WORKBENCH_DIR);

        String config = Files.readString(template);
        for (Map.Entry<String, Path> placeholder : placeholders.entrySet()) {
            config = config.replace("${" + placeholder.getKey() + "}", placeholder.getValue().toString());
        }

        Matcher unresolved = PLACEHOLDER.matcher(config);
        if (unresolved.find()) {
            fail("Unknown placeholder ${" + unresolved.group(1) + "} in " + configFileName
                 + ", known placeholders: " + placeholders.keySet());
        }

        Path resolvedConfig = resultBaseDir.resolve(configFileName);
        write(resolvedConfig, config);
        return resolvedConfig;
    }

    private static void write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    /**
     * Returns the terms metadata options with the settings {@code tmd.password} and {@code tmd.userkeys.file}. The
     * source keeps its default ({@code ae-kosmos}).
     */
    private static TermsMetadataOptions resolveTermsMetadataConfiguration() {
        TermsMetadataOptions options = new TermsMetadataOptions();
        options.setPassword(getSetting(TMD_PASSWORD_PROPERTY));
        options.setUserkeysFile(getSetting(TMD_USERKEYS_FILE_PROPERTY));
        return options;
    }

    /**
     * Returns a setting of the tests: the system property, or else the entry of the {@code .local.properties} of the
     * runtime, or {@code null} if neither is set or the value is empty. All settings are read this way.
     */
    private static String getSetting(String key) {
        String value = StringUtils.trimToNull(System.getProperty(key));
        if (value != null) {
            return value;
        }
        // values in .local.properties may be quoted
        return StringUtils.trimToNull(StringUtils.unwrap(StringUtils.trim(LOCAL_PROPERTIES.getProperty(key)), '"'));
    }

    /**
     * Returns a setting of the tests and fails the test if it is not set. There are no default values.
     */
    private static String requireSetting(String key) {
        String value = getSetting(key);
        if (value == null) {
            fail("Setting [" + key + "] is required, set it in [" + LOCAL_PROPERTIES_FILE + "] or with -D" + key + "=<value>.");
        }
        return value;
    }

    private static Path requireDirSetting(String key) {
        return Path.of(requireSetting(key)).toAbsolutePath().normalize();
    }

    private static Properties readLocalProperties() {
        if (!Files.isRegularFile(LOCAL_PROPERTIES_FILE)) {
            return new Properties();
        }
        return PropertiesUtils.loadPropertiesFile(LOCAL_PROPERTIES_FILE.toFile(), true);
    }

    /**
     * Fails the test if the vulnerability mirror is not configured. The step {@code download-index} of pipelines with
     * vulnerability reports requires the directory and the url of the mirror, even if the directory already contains
     * a mirror.
     */
    protected void assertMirrorConfigured() {
        requireSetting(MIRROR_DIR_PROPERTY);
        requireSetting(MIRROR_URL_PROPERTY);
    }

    protected void assertReportTemplateAvailable() {
        assertTrue(Files.isRegularFile(getWorkbenchDir().resolve("templates/report-template/pom.xml")),
                "No report templates found, set [" + WORKBENCH_DIR_PROPERTY + "] to a workbench checkout.");
    }


}
