# Generated from .github/homebrew/formula_template.rb; edit the template, not this file.
class Testlens < Formula
  desc "CLI for analysing test executions and flaky tests"
  homepage "https://testlens.app"
  version "1.1.1"
  license "Apache-2.0"

  livecheck do
    url "https://github.com/testlens-app/cli/releases/latest"
    strategy :github_latest
  end

  on_macos do
    if Hardware::CPU.arm?
      url "https://github.com/testlens-app/cli/releases/download/v#{version}/testlens-macos-aarch64-#{version}.zip"
      sha256 "d719fe89f172d7b8938275904bee38913db9d16ae00a0cc75c4129fc1ead70a2"
    else
      odie "testlens is only available for Apple Silicon macOS"
    end
  end

  on_linux do
    if Hardware::CPU.intel? && Hardware::CPU.is_64_bit?
      url "https://github.com/testlens-app/cli/releases/download/v#{version}/testlens-linux-amd64-#{version}.zip"
      sha256 "3171687d855ebd6af8b54d867a2d40d59950cef37178be1523df703148b13bb1"
    else
      odie "testlens is only available for x86_64 Linux"
    end
  end

  def install
    bin.install "testlens-#{version}/testlens"
  end

  test do
    assert_match version.to_s, shell_output("#{bin}/testlens --version")
  end
end
