package org.metaeffekt.kontinuum.runtime.generator.gitlab;

import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.TestUtils;
import org.metaeffekt.kontinuum.runtime.models.gitlab.GitlabConfiguration;
import org.metaeffekt.kontinuum.runtime.models.shared.PipelineConfiguration;
import org.metaeffekt.kontinuum.runtime.models.shared.PipelineConfiguration.ProjectProperties.Asset;
import org.metaeffekt.kontinuum.runtime.placeholder.DeferredPlaceholder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GitlabPipelineDeferredPlaceholderTest {

    @Test
    void deferredReferencesBecomeRuntimeVariableReferences() {
        PipelineConfiguration configuration = TestUtils.buildMinimalPipelineConfiguration();
        Asset asset = configuration.getProjectProperties().getAssets().get(0);
        asset.getUrlResolver().setPassword("prefix-" + DeferredPlaceholder.encode("AE_SECRET_PASSWORD") + "-suffix");
        asset.getUrlResolver().setToken(DeferredPlaceholder.encode("AE_SECRET_TOKEN"));

        String pipeline = new GitlabPipeline(configuration, gitlabConfiguration()).generatePipeline();

        assertTrue(pipeline.contains("-Dparam.password='prefix-'\"${AE_SECRET_PASSWORD}\"'-suffix'"),
                "password parameter must combine literal and reference parts:\n" + pipeline);
        assertTrue(pipeline.contains("-Dparam.token=\"${AE_SECRET_TOKEN}\""),
                "token parameter must be a runtime reference:\n" + pipeline);
        assertFalse(pipeline.indexOf(DeferredPlaceholder.START) >= 0,
                "the generated pipeline must not contain deferred markers");
    }

    @Test
    void jobsUsingDeferredReferencesGuardAgainstMissingVariables() {
        PipelineConfiguration configuration = TestUtils.buildMinimalPipelineConfiguration();
        configuration.getProjectProperties().getAssets().get(0).getUrlResolver()
                .setToken(DeferredPlaceholder.encode("AE_SECRET_TOKEN"));

        String pipeline = new GitlabPipeline(configuration, gitlabConfiguration()).generatePipeline();

        assertTrue(pipeline.contains(": \"${AE_SECRET_TOKEN?Missing placeholder AE_SECRET_TOKEN}\""),
                "the job must fail when the variable is not available:\n" + pipeline);
    }

    @Test
    void deferredReferenceInStructuralFieldIsRejected() {
        PipelineConfiguration configuration = TestUtils.buildMinimalPipelineConfiguration();
        configuration.getProjectProperties().getAssets().get(0)
                .setId("asset-" + DeferredPlaceholder.encode("AE_SECRET_ID"));

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> new GitlabPipeline(configuration, gitlabConfiguration()).generatePipeline());

        assertTrue(exception.getMessage().contains("AE_SECRET_ID"), exception.getMessage());
    }

    @Test
    void deferredReferenceSurvivesJsonSerializationOfScriptParams() {
        PipelineConfiguration configuration = TestUtils.buildMinimalPipelineConfiguration();
        Asset asset = configuration.getProjectProperties().getAssets().get(0);

        Asset.ExtractionScript extractionScript = new Asset.ExtractionScript();
        extractionScript.setScript("scripts/select-inventory.kts");
        extractionScript.getParams().put("token", DeferredPlaceholder.encode("AE_SECRET_TOKEN"));
        asset.setExtractionScript(extractionScript);

        String pipeline = new GitlabPipeline(configuration, gitlabConfiguration()).generatePipeline();

        assertTrue(pipeline.contains("-Dparam.script.params='{\"token\":\"'\"${AE_SECRET_TOKEN}\"'\"}'"),
                "the json encoded parameter must still reference the runtime variable:\n" + pipeline);
        assertFalse(pipeline.indexOf(DeferredPlaceholder.START) >= 0,
                "the generated pipeline must not contain deferred markers");
    }

    private static GitlabConfiguration gitlabConfiguration() {
        return GitlabConfiguration.builder()
                .CONTAINER_IMAGE("metaeffekt-kontinuum-runtime:test")
                .WORKBENCH_DIR("workbench/")
                .WORKSPACE_DIR("workspace/")
                .KONTINUUM_DIR("/usr/src/metaeffekt-kontinuum/")
                .build();
    }
}
