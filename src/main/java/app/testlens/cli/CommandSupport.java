// SPDX-License-Identifier: Apache-2.0
package app.testlens.cli;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.Objects.requireNonNull;

import app.testlens.cli.client.ApiClient;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Shared plumbing of the commands: repository resolution, token handling and API client setup. The convention
 * established by {@link PrCommand}: {@code --repo} defaults to the GitHub remote of the current directory when it has
 * exactly one — or, with multiple remotes, to the default repository configured with {@code gh repo set-default} —
 * and {@code --token} to {@code $GITHUB_TOKEN} or {@code $GH_TOKEN}.
 */
public final class CommandSupport {

    private static final Pattern GITHUB_REMOTE = Pattern.compile("github\\.com[:/]([^/]+)/(.+?)(?:\\.git)?/?$");

    private CommandSupport() {}

    /**
     * Resolves owner/repo from the {@code --repo} option, or from git: the single configured remote when the directory
     * has exactly one, otherwise the default repository set with {@code gh repo set-default}. Returns an empty optional
     * and prints an explanation to {@code err} when the repository cannot be determined.
     */
    static Optional<OwnerAndRepo> resolveRepo(@Nullable String repoOption, PrintWriter err) {
        if (repoOption != null) {
            var ownerAndRepo = repoOption.split("/", 2);
            if (ownerAndRepo.length == 2) {
                return Optional.of(new OwnerAndRepo(ownerAndRepo[0], ownerAndRepo[1]));
            }
            err.println("Cannot determine repository (use --repo owner/repo)");
            return Optional.empty();
        }
        var remotes = gitRemotes();
        if (remotes.isEmpty()) {
            err.println("Cannot determine repository (use --repo owner/repo)");
            return Optional.empty();
        }
        if (remotes.size() == 1) {
            var remote = gitRemoteUrl(remotes.getFirst()).flatMap(CommandSupport::parseRemote);
            if (remote.isEmpty()) {
                err.println("Cannot determine repository (use --repo owner/repo)");
                return Optional.empty();
            }
            return remote;
        }
        var defaultRepo = ghDefaultRepo();
        if (defaultRepo.isEmpty()) {
            err.println(
                "Multiple git remotes found (" + String.join(", ", remotes)
                    + ") and no default repository is configured; run `gh repo set-default` to configure one"
                    + " (or use --repo owner/repo)"
            );
            return Optional.empty();
        }
        return defaultRepo;
    }

    /** Parses owner/repo from a GitHub remote URL; empty when the URL is not a GitHub remote. */
    static Optional<OwnerAndRepo> parseRemote(String url) {
        var matcher = GITHUB_REMOTE.matcher(url.strip());
        return matcher.find()
            ? Optional.of(new OwnerAndRepo(matcher.group(1), matcher.group(2)))
            : Optional.empty();
    }

    /**
     * Parses owner/repo from the output of {@code gh repo set-default --view}; empty for empty or unexpected output.
     */
    static Optional<OwnerAndRepo> parseGhDefaultRepo(String output) {
        var ownerAndRepo = output.strip().split("/", 2);
        return ownerAndRepo.length == 2 && !ownerAndRepo[0].isEmpty() && !ownerAndRepo[1].isEmpty()
            ? Optional.of(new OwnerAndRepo(ownerAndRepo[0], ownerAndRepo[1]))
            : Optional.empty();
    }

    static boolean isInteractiveTerminal() {
        var console = System.console();
        return console != null && console.isTerminal();
    }

    static ApiClient apiClient(String token, String baseUrl) {
        var apiClient = new ApiClient();
        apiClient.updateBaseUri(requireNonNull(baseUrl));
        apiClient.setRequestInterceptor(request -> request.header("Authorization", "Bearer " + token));
        return apiClient;
    }

    /** Title suffix naming the active filters, e.g. {@code " · branch main · job CI / build"}; empty without. */
    public static String filterSuffix(@Nullable String branch, @Nullable String workUnit, @Nullable String job) {
        return (branch == null ? "" : " · branch " + branch)
            + (workUnit == null ? "" : " · project/task " + workUnit)
            + (job == null ? "" : " · job " + job);
    }

    /** Says that only the first page was printed, so that readers (agents in particular) do not take it as complete. */
    static void printMoreExist(PrintWriter out, boolean hasMore, int shown, String noun, String advice) {
        if (hasMore) {
            out.println();
            out.println("Showing the first " + shown + " " + noun + "; more exist. " + advice);
        }
    }

    /** Display name of a test, skipping the first display name which denotes the test engine. */
    static String testName(List<String> displayNames) {
        return String.join(" > ", displayNames.subList(Math.min(1, displayNames.size()), displayNames.size()));
    }

    private static Optional<String> gitRemoteUrl(String remote) {
        try {
            var process = new ProcessBuilder("git", "remote", "get-url", remote)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
            var output = new String(process.getInputStream().readAllBytes(), UTF_8);
            return process.waitFor() == 0 ? Optional.of(output) : Optional.empty();
        } catch (IOException e) {
            return Optional.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }

    private static List<String> gitRemotes() {
        try {
            var process = new ProcessBuilder("git", "remote")
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
            var output = new String(process.getInputStream().readAllBytes(), UTF_8);
            return process.waitFor() == 0
                ? output.lines().map(String::strip).filter(name -> !name.isEmpty()).toList()
                : List.of();
        } catch (IOException e) {
            return List.of();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return List.of();
        }
    }

    /**
     * Queries gh for the default repository of the current directory; empty when gh is missing, fails or none is set.
     */
    private static Optional<OwnerAndRepo> ghDefaultRepo() {
        try {
            var process = new ProcessBuilder("gh", "repo", "set-default", "--view")
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
            var output = new String(process.getInputStream().readAllBytes(), UTF_8);
            return process.waitFor() == 0 ? parseGhDefaultRepo(output) : Optional.empty();
        } catch (IOException e) {
            return Optional.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }
}
