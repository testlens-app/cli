# Homebrew formula template; rendered to Formula/testlens.rb at release time.
class Testlens < Formula
  desc "CLI for analysing test executions and flaky tests"
  homepage "https://testlens.app"
  version "@@VERSION@@"
  license "Apache-2.0"

  livecheck do
    url "https://github.com/testlens-app/cli/releases/latest"
    strategy :github_latest
  end

  on_macos do
    if Hardware::CPU.arm?
      url "https://github.com/testlens-app/cli/releases/download/v#{version}/testlens-macos-aarch64-#{version}.zip"
      sha256 "@@MACOS_SHA256@@"
    else
      odie "testlens is only available for Apple Silicon macOS"
    end
  end

  on_linux do
    if Hardware::CPU.intel? && Hardware::CPU.is_64_bit?
      url "https://github.com/testlens-app/cli/releases/download/v#{version}/testlens-linux-amd64-#{version}.zip"
      sha256 "@@LINUX_SHA256@@"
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
