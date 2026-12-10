{
  description = "Dev shell for building the testlens CLI native image with GraalVM musl";

  inputs = {
    nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";
    pre-commit-hooks.url = "github:cachix/pre-commit-hooks.nix";
  };

  outputs =
    inputs:
    let
      forAll = f: builtins.mapAttrs (system: pkgs: f system pkgs) inputs.nixpkgs.legacyPackages;
    in
    {
      checks = forAll (
        system: pkgs: {
          pre-commit-check = pkgs.callPackage ./pre-commit.nix {
            pre-commit-hooks = inputs.pre-commit-hooks.lib.${system};
            skills-ref = pkgs.callPackage ./packages/skills-ref { };
            ste-lint = pkgs.callPackage ./packages/ste-lint { };
          };
        }
      );

      devShells = forAll (
        system: pkgs: {
          default =
            let
              inherit (inputs.self.checks.${system}.pre-commit-check) shellHook enabledPackages;
            in
            pkgs.mkShell {
              inherit shellHook;
              packages = [ pkgs.graalvmPackages.graalvm-ce-musl ] ++ enabledPackages;
              JAVA_HOME = pkgs.graalvmPackages.graalvm-ce-musl;
              GRAALVM_HOME = pkgs.graalvmPackages.graalvm-ce-musl;
            };
        }
      );
    };
}
