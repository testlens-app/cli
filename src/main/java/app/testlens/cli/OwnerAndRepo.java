// SPDX-License-Identifier: Apache-2.0
package app.testlens.cli;

/** A GitHub repository identified by its owner and name, e.g. {@code junit-team/junit-framework}. */
record OwnerAndRepo(String owner, String repo) {}
