package org.metaeffekt.kontinuum.runtime.models.shared;

import lombok.Data;

/**
 * Connection and authentication options for the Terms metadata service.
 */
@Data
public class TermsMetadataOptions {
    private String password;
    private String userkeysFile;
    private String source = "ae-kosmos";
}
