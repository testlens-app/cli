// SPDX-License-Identifier: Apache-2.0
package app.testlens.cli;

import org.jspecify.annotations.Nullable;
import picocli.CommandLine.Option;

/** Options shared by all commands that call the API. */
class ApiOptions {

    @Option(
        names = "--repo",
        description = "Repository as owner/repo (defaults to the GitHub remote when the directory has exactly one;"
            + " with multiple remotes, to the default repository configured with 'gh repo set-default')"
    )
    @Nullable
    String repo;

    @Option(
        names = "--token",
        description = "GitHub access token (defaults to $GITHUB_TOKEN or $GH_TOKEN)",
        defaultValue = "${env:GITHUB_TOKEN:-${env:GH_TOKEN}}"
    )
    @Nullable
    String token;

    @Option(
        names = "--base-url",
        description = "API base URL",
        defaultValue = "https://api.testlens.app",
        hidden = true
    )
    @Nullable
    String baseUrl;
}
