// SPDX-License-Identifier: Apache-2.0
package app.testlens.cli;

import org.jspecify.annotations.Nullable;
import picocli.CommandLine.Option;

/** The filters of the endpoints that list the executions or flakes of a test. */
class FilterOptions {

    @Option(names = "--branch", description = "Only results on this branch; PR builds count toward their target branch")
    @Nullable
    String branch;

    @Option(names = { "--task", "--project" }, description = "Only results for this task/project")
    @Nullable
    String workUnit;

    @Option(names = "--job", description = "Only results of this job, e.g. CI / build")
    @Nullable
    String job;
}
