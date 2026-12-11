// SPDX-License-Identifier: Apache-2.0
package app.testlens.cli;

import static app.testlens.cli.CommandSupport.apiClient;
import static app.testlens.cli.CommandSupport.resolveRepo;
import static app.testlens.cli.util.Console.link;
import static app.testlens.cli.util.Console.styled;
import static app.testlens.cli.util.TimeFormat.formatAgo;
import static app.testlens.cli.util.TimeFormat.formatTime;
import static java.util.Objects.requireNonNull;

import app.testlens.cli.client.ApiException;
import app.testlens.cli.client.api.StatusApi;
import app.testlens.cli.client.model.StatusResponse;
import app.testlens.cli.client.model.StatusResponse.StatusEnum;
import java.io.PrintWriter;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.Callable;
import org.jspecify.annotations.Nullable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Help.Ansi;
import picocli.CommandLine.Help.Ansi.Style;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Spec;

/**
 * {@code testlens status} tells whether TestLens is installed on a repository and receiving test data, and if not,
 * which step is missing. Unless writing to a terminal, the output is plain text whose first line is
 * {@code <owner>/<repo>: <state>}, and the exit code is 0 only for an active repository, so scripts and agents can rely
 * on both.
 */
@Command(
    name = "status",
    description = "Show whether TestLens is installed on a repository and receiving test data",
    mixinStandardHelpOptions = true
)
public class StatusCommand implements Callable<Integer> {

    private static final String MARKETPLACE_URL = "https://github.com/marketplace/testlens-app";

    @Spec
    @Nullable
    CommandSpec spec;

    @Mixin
    ApiOptions apiOptions = new ApiOptions();

    @Override
    public Integer call() {
        var out = requireNonNull(spec).commandLine().getOut();
        var err = spec.commandLine().getErr();
        if (apiOptions.token == null || apiOptions.token.isBlank()) {
            err.println("No GitHub token provided (use --token or set GITHUB_TOKEN)");
            return 2;
        }
        var ownerAndRepo = resolveRepo(apiOptions.repo);
        if (ownerAndRepo == null || ownerAndRepo.length != 2) {
            err.println("Cannot determine repository (use --repo owner/repo)");
            return 2;
        }
        var owner = ownerAndRepo[0];
        var repo = ownerAndRepo[1];
        try {
            var api = new StatusApi(apiClient(apiOptions.token, requireNonNull(apiOptions.baseUrl)));
            var status = api.getStatus(owner, repo);
            printStatus(out, spec.commandLine().getColorScheme().ansi(), owner, repo, status);
            return status.getStatus() == StatusEnum.ACTIVE ? 0 : 1;
        } catch (ApiException e) {
            return TestCommand.fail(err, e, "Repository not found or not accessible with this token");
        }
    }

    private static void printStatus(PrintWriter out, Ansi ansi, String owner, String repo, StatusResponse status) {
        // same icons as the severities of the statistics command
        var icon = switch (status.getStatus()) {
            case ACTIVE -> "🟢";
            case AWAITING_DATA -> "🟡";
            case NOT_INSTALLED, SUSPENDED, NO_ACTIVE_PLAN -> "🔴";
        };
        var color = switch (status.getStatus()) {
            case ACTIVE -> Style.fg_green;
            case AWAITING_DATA -> Style.fg_yellow;
            case NOT_INSTALLED, SUSPENDED, NO_ACTIVE_PLAN -> Style.fg_red;
        };
        // the icon would break the documented first line that scripts parse, so it is for terminals only
        out.println(
            (ansi.enabled() ? icon + " " : "") + styled(ansi, owner + "/" + repo, Style.bold) + ": "
                + styled(ansi, status.getStatus().getValue().replace('_', ' '), Style.bold, color)
        );
        switch (status.getStatus()) {
            case NOT_INSTALLED -> {
                out.println("The TestLens app is not installed on this repository.");
                out.println("Install it, or add the repository to your existing installation:");
                out.println(url(ansi, MARKETPLACE_URL));
            }
            case SUSPENDED -> {
                out.println("The TestLens app is installed, but the installation is suspended.");
                out.println("Unsuspend it in the GitHub settings of " + owner + " under \"GitHub Apps\".");
            }
            case NO_ACTIVE_PLAN -> {
                out.println("The TestLens app is installed, but " + owner + " has no active TestLens plan.");
                out.println("Choose a plan on the GitHub Marketplace:");
                out.println(url(ansi, MARKETPLACE_URL));
            }
            case AWAITING_DATA -> {
                out.println("The TestLens app is installed, but no test data has arrived yet.");
                out.println("Add the testlens-app/setup-testlens action to your test workflows:");
                out.println(url(ansi, "https://testlens.app/docs/introduction/prerequisites/"));
            }
            case ACTIVE -> {
                var since = status.getOperationalSince();
                if (since != null) {
                    out.println(
                        "TestLens has been receiving test data since "
                            + since.atZoneSameInstant(ZoneOffset.UTC).toLocalDate() + "."
                    );
                }
                var lastSession = status.getLastSessionStartTime();
                if (lastSession != null) {
                    out.println(
                        "Last test session started " + formatTime(lastSession, null) + " "
                            + styled(
                                ansi,
                                "(" + formatAgo(Duration.between(lastSession, OffsetDateTime.now())) + ")",
                                Style.faint
                            )
                            + "."
                    );
                }
            }
        }
    }

    private static String url(Ansi ansi, String url) {
        return ansi.enabled() ? link(styled(ansi, url, Style.underline), url) : url;
    }
}
