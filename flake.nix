{
  description = "BSB development flake";

  outputs =
    { nixpkgs, ... }:
    let
      pkgs = import nixpkgs { system = "x86_64-linux"; };

      jdk = pkgs.jdk25;
      maven = pkgs.maven.override {
        jdk_headless = jdk;
      };
    in
    {
      packages.x86_64-linux = {
        inherit maven jdk;
      };

      devShells.x86_64-linux.default = pkgs.mkShellNoCC {
        shellHook = ''
          podman system service -t 0 &
          export DOCKER_HOST=unix://"$XDG_RUNTIME_DIR"/podman/podman.sock mvn test
        '';

        packages = [
          maven
          jdk

          pkgs.podman
        ];
      };
    };
}
