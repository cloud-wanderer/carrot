{ pkgs ? import <nixpkgs> {
    config = {
      allowUnfree = true;
      android_sdk.accept_license = true;
    };
  }
}:
let
  android = pkgs.androidenv.composeAndroidPackages {
    platformVersions = [ "34" ];
    buildToolsVersions = [ "34.0.0" ];
    includeNDK = false;
    includeCmake = false;
    includeEmulator = false;
    includeSystemImages = false;
    includeSources = false;
  };
  androidSdk = "${android.androidsdk}/libexec/android-sdk";
in
pkgs.mkShell {
  name = "the-last-carrot-android";

  packages = [ pkgs.jdk17 pkgs.python3 android.androidsdk ];

  JAVA_HOME = "${pkgs.jdk17}";
  ANDROID_HOME = androidSdk;
  ANDROID_SDK_ROOT = androidSdk;

  shellHook = ''
    export PATH="$ANDROID_HOME/platform-tools:$PATH"
  '';
}
