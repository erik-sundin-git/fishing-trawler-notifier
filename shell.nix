# Development shell: provides Java 11 plus the OpenGL library RuneLite's GPU plugin loads.
{ pkgs ? import <nixpkgs> { } }:
pkgs.mkShell {
  packages = [ pkgs.jdk11 ];
  LD_LIBRARY_PATH = pkgs.lib.makeLibraryPath [ pkgs.libGL ];
}
