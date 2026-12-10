// SPDX-License-Identifier: Apache-2.0
package app.testlens.cli;

import picocli.CommandLine.Option;

/** The {@code --mode} option of the commands that have a TUI. */
class ModeOption {

    @Option(
        names = "--mode",
        description = "Output mode: ${COMPLETION-CANDIDATES} (default: ${DEFAULT-VALUE}, uses the TUI in an interactive terminal)",
        defaultValue = "auto"
    )
    Mode mode = Mode.AUTO;

    boolean useTui() {
        return mode == Mode.TUI || (mode == Mode.AUTO && CommandSupport.isInteractiveTerminal());
    }

    enum Mode {
        AUTO,
        TUI,
        CLI
    }
}
