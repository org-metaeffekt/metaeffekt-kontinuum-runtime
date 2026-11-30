package org.metaeffekt.kontinuum.runtime;

import lombok.Setter;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.metaeffekt.kontinuum.runtime.models.shared.OverwriteOptions;
import org.metaeffekt.kontinuum.runtime.models.shared.PortfolioManagerOptions;
import org.metaeffekt.kontinuum.runtime.models.shared.TermsMetadataOptions;

import java.io.File;

/**
 * Shared base class for Maven Mojos that generate a Kontinuum execution pipeline.
 */
@Setter
public abstract class AbstractGeneratePipelineMojo extends AbstractMojo {

    /**
     * Absolute path to the pipeline configuration YAML file.
     */
    @Parameter(property = "pipelineConfigPath", required = true)
    protected String pipelineConfigPath;

    /**
     * Absolute path to the generated pipeline file, including its file extension.
     */
    @Parameter(property = "outputFile", required = true)
    protected File outputFile;

    /**
     * Any additional Maven flags or options passed to every
     * Maven call in the pipeline.
     */
    @Parameter(property = "mavenCliOpts")
    protected String mavenCliOpts;

    /**
     * Absolute path to a local Maven repository directory. This is useful for
     * speeding up pipeline executions across runs.
     */
    @Parameter(property = "localMavenRepo", alias = "local.maven.repo")
    protected String localMavenRepo;

    /**
     * Absolute path to the resolver configuration file. This is only required
     * if the resolve step is forcibly enabled.
     */
    @Parameter(property = "artifactResolverConfigFile")
    protected String artifactResolverConfigFile;

    /**
     * Absolute path to the resolver proxy file. This is only required if the
     * resolve step is forcibly enabled.
     */
    @Parameter(property = "artifactResolverProxyFile")
    protected String artifactResolverProxyFile;

    /**
     * A Bash command, or a series of commands, executed before every
     * pipeline execution step.
     */
    @Parameter(property = "setupCommand")
    protected String setupCommand;

    /**
     * Absolute path to the scan properties file. This is only required if the
     * scan step is forcibly enabled.
     */
    @Parameter(property = "scanPropertiesFile")
    protected String scanPropertiesFile;

    /**
     * Absolute path to the directory in which the vulnerability mirror index
     * will be saved.
     */
    @Parameter(property = "vulnerabilityMirrorDir")
    protected String vulnerabilityMirrorDir;

    /**
     * The URL from which the vulnerability mirror index archive will be downloaded.
     */
    @Parameter(property = "vulnerabilityMirrorUrl")
    protected String vulnerabilityMirrorUrl;

    /**
     * Absolute path to the workbench directory, which contains project-specific
     * resources and configurations.
     */
    @Parameter(property = "workbenchDir", required = true)
    protected String workbenchDir;

    /**
     * Absolute path to the workspace directory, in which resources and assets
     * required or produced by the pipeline are stored.
     */
    @Parameter(property = "workspaceDir", required = true)
    protected String workspaceDir;

    /**
     * Absolute path to a compatible installation of metaeffekt-kontinuum. If
     * you use the pipeline generator with the
     * metaeffekt-kontinuum-runtime container, set this parameter only if you
     * wish to override the embedded metaeffekt-kontinuum.
     */
    @Parameter(property = "kontinuumDir", defaultValue = "/usr/src/metaeffekt-kontinuum/")
    protected String kontinuumDir;

    /**
     * Object containing a set of TermsMetadata-specific configuration options.
     */
    @Parameter
    protected TermsMetadataOptions termsMetadataOptions = new TermsMetadataOptions();

    /**
     * Object containing a set of portfolio-manager-specific configuration options.
     */
    @Parameter
    protected PortfolioManagerOptions portfolioManagerOptions = new PortfolioManagerOptions();

    /**
     * Object containing a set of overwrite flags that influence the underlying
     * pipeline processor flow or forcibly enable or disable certain features.
     */
    @Parameter
    protected OverwriteOptions overwriteOptions = new OverwriteOptions();
}
