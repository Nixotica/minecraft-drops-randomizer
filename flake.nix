{
  description = "Minecraft Randomizer plugin (Spigot/Paper 1.21.x)";

  inputs = {
    nixpkgs.url = "github:NixOS/nixpkgs/nixpkgs-unstable";
  };

  outputs = { self, nixpkgs }:
    let
      systems = [ "x86_64-linux" "aarch64-linux" "x86_64-darwin" "aarch64-darwin" ];
      forAllSystems = f: nixpkgs.lib.genAttrs systems (system: f {
        inherit system;
        pkgs = import nixpkgs { inherit system; };
      });
    in
    {
      devShells = forAllSystems ({ pkgs, ... }: {
        default = pkgs.mkShell {
          packages = with pkgs; [
            jdk21
            maven
            curl
            jq
            git
          ];

          shellHook = ''
            export JAVA_HOME="${pkgs.jdk21}/lib/openjdk"
            echo "Randomizer plugin dev shell"
            echo "  mvn package           # build the plugin JAR"
            echo "  nix run .#server      # launch a local Paper 1.21 test server"
          '';
        };
      });

      apps = forAllSystems ({ pkgs, system, ... }:
        let
          runServer = pkgs.writeShellApplication {
            name = "randomizer-run-server";
            runtimeInputs = with pkgs; [ jdk21 maven curl jq coreutils ];
            text = ''
              export JAVA_HOME="${pkgs.jdk21}/lib/openjdk"
              exec "${toString ./scripts/run-server.sh}" "$@"
            '';
          };
        in
        {
          server = {
            type = "app";
            program = "${runServer}/bin/randomizer-run-server";
          };
          default = self.apps.${system}.server;
        });

      formatter = forAllSystems ({ pkgs, ... }: pkgs.nixpkgs-fmt);
    };
}
