// SPDX-License-Identifier: Apache-2.0
package app.testlens.cli;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CommandSupportTest {

    @Test
    void parses_gh_default_repo() {
        assertThat(CommandSupport.parseGhDefaultRepo("some-org/some-repo\n"))
            .contains(new OwnerAndRepo("some-org", "some-repo"));
    }

    @Test
    void ignores_gh_output_without_default_repo() {
        assertThat(CommandSupport.parseGhDefaultRepo("")).isEmpty();
        assertThat(CommandSupport.parseGhDefaultRepo("\n")).isEmpty();
        assertThat(CommandSupport.parseGhDefaultRepo("No default remote repository has been set.\n")).isEmpty();
    }
}
