{
  lib,
  pre-commit-hooks,
  pkgs,
  skills-ref,
  ste-lint,
}:
# - nixfmt checks the formatting of all nix files.
# - skills-ref validates every Agent Skill directory against the Agent Skills
#   spec.
# - ste-lint checks the skill prose against Simplified Technical English.
pre-commit-hooks.run {
  src = ./.;

  hooks = {
    nixfmt.enable = true;

    skills-ref = {
      enable = true;
      files = "(^|/)SKILL\\.md$";
      # skills-ref validates a skill directory, while pre-commit passes the
      # changed files, so validate the parent directory of each SKILL.md.
      entry = "${pkgs.writeShellScript "skills-ref-validate" ''
        status=0
        for file in "$@"; do
          "${lib.getExe' skills-ref "skills-ref"}" validate "$(dirname "$file")" || status=1
        done
        exit "$status"
      ''}";
    };

    ste-lint = {
      enable = true;
      files = "(^|/)SKILL\\.md$";
      entry = "${lib.getExe ste-lint}";
    };
  };
}
