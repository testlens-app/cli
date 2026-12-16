# Generated from .github/homebrew/formula_template.rb; edit the template, not this file.
class Testlens < Formula
  desc "CLI for analysing test executions and flaky tests"
  homepage "https://testlens.app"
  version "1.3.0"
  license "Apache-2.0"

  livecheck do
    url "https://github.com/testlens-app/cli/releases/latest"
    strategy :github_latest
  end

  on_macos do
    if Hardware::CPU.arm?
      url "https://github.com/testlens-app/cli/releases/download/v#{version}/testlens-macos-aarch64-#{version}.zip"
      sha256 "fe6cce201d98346a7ff0f06f8d0522b1d22937a5611b26b90c8982cecdb86e7f"
    else
      odie "testlens is only available for Apple Silicon macOS"
    end
  end

  on_linux do
    if Hardware::CPU.intel? && Hardware::CPU.is_64_bit?
      url "https://github.com/testlens-app/cli/releases/download/v#{version}/testlens-linux-amd64-#{version}.zip"
      sha256 "d416d12fbb0cfe75db0e340abcc7a1f0b7889aee770437e9ba980d47bfee5db3"
    else
      odie "testlens is only available for x86_64 Linux"
    end
  end

  def install
    bin.install "testlens"
  end

  test do
    assert_match version.to_s, shell_output("#{bin}/testlens --version")
  end
end
