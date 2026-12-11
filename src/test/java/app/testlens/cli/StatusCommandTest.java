// SPDX-License-Identifier: Apache-2.0
package app.testlens.cli;

import static app.testlens.cli.TestUtil.run;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.notFound;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import picocli.CommandLine.Help.Ansi;

class StatusCommandTest {

    private static final String STATUS_PATH = "/v1/repos/acme/widgets/status";

    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
        .options(wireMockConfig().dynamicPort())
        .failOnUnmatchedRequests(true)
        .build();

    @Test
    void not_installed() {
        var result = status("""
                            { "status": "not_installed" }
                            """);

        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.stdout().lines()).containsExactly(
            "acme/widgets: not installed",
            "The TestLens app is not installed on this repository.",
            "Install it, or add the repository to your existing installation:",
            "https://github.com/marketplace/testlens-app"
        );
    }

    @Test
    void suspended() {
        var result = status("""
                            { "status": "suspended" }
                            """);

        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.stdout().lines()).containsExactly(
            "acme/widgets: suspended",
            "The TestLens app is installed, but the installation is suspended.",
            "Unsuspend it in the GitHub settings of acme under \"GitHub Apps\"."
        );
    }

    @Test
    void no_active_plan() {
        var result = status("""
                            { "status": "no_active_plan" }
                            """);

        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.stdout().lines()).containsExactly(
            "acme/widgets: no active plan",
            "The TestLens app is installed, but acme has no active TestLens plan.",
            "Choose a plan on the GitHub Marketplace:",
            "https://github.com/marketplace/testlens-app"
        );
    }

    @Test
    void awaiting_data() {
        var result = status("""
                            { "status": "awaiting_data" }
                            """);

        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.stdout().lines()).containsExactly(
            "acme/widgets: awaiting data",
            "The TestLens app is installed, but no test data has arrived yet.",
            "Add the testlens-app/setup-testlens action to your test workflows:",
            "https://testlens.app/docs/introduction/prerequisites/"
        );
    }

    @Test
    void active() {
        var lastSession = Instant.now().minus(Duration.ofMinutes(130)).truncatedTo(ChronoUnit.SECONDS);
        var result = status("""
                            {
                              "status": "active",
                              "operationalSince": "2026-07-22T00:00:00Z",
                              "lastSessionStartTime": "%s"
                            }
                            """.formatted(lastSession));

        assertThat(result.exitCode()).isZero();
        assertThat(result.stdout().lines()).containsExactly(
            "acme/widgets: active",
            "TestLens has been receiving test data since 2026-07-22.",
            "Last test session started %s (2 hours ago).".formatted(lastSession.toString().replace('T', ' '))
        );
    }

    @Test
    void active_without_retained_sessions() {
        var result = status("""
                            { "status": "active", "operationalSince": "2026-07-22T00:00:00Z" }
                            """);

        assertThat(result.exitCode()).isZero();
        assertThat(result.stdout().lines()).containsExactly(
            "acme/widgets: active",
            "TestLens has been receiving test data since 2026-07-22."
        );
    }

    @Test
    void styles_output_on_a_terminal() {
        wireMock.stubFor(get(STATUS_PATH).willReturn(okJson("""
                                                            { "status": "awaiting_data" }
                                                            """)));

        var result = run(
            Ansi.ON,
            "status",
            "--repo",
            "acme/widgets",
            "--token",
            "good",
            "--base-url",
            wireMock.baseUrl()
        );

        var docs = "https://testlens.app/docs/introduction/prerequisites/";
        assertThat(result.stdout().replace("\u001B", "<esc>").lines()).containsExactly(
            "🟡 <esc>[1macme/widgets<esc>[0m: <esc>[1m<esc>[33mawaiting data<esc>[0m",
            "The TestLens app is installed, but no test data has arrived yet.",
            "Add the testlens-app/setup-testlens action to your test workflows:",
            "<esc>]8;;" + docs + "<esc>\\<esc>[4m" + docs + "<esc>[0m<esc>]8;;<esc>\\"
        );
    }

    @Test
    void inaccessible_repository_fails() {
        wireMock.stubFor(get(STATUS_PATH).willReturn(notFound()));

        var result = run("status", "--repo", "acme/widgets", "--token", "good", "--base-url", wireMock.baseUrl());

        assertThat(result.exitCode()).isEqualTo(1);
        assertThat(result.stdout()).isEmpty();
        assertThat(result.stderr().strip()).isEqualTo("Repository not found or not accessible with this token");
    }

    private static TestUtil.Result status(String json) {
        wireMock.stubFor(
            get(STATUS_PATH).withHeader("Authorization", equalTo("Bearer good")).willReturn(okJson(json))
        );
        return run("status", "--repo", "acme/widgets", "--token", "good", "--base-url", wireMock.baseUrl());
    }
}
