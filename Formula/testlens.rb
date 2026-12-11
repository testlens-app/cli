# Homebrew formula template; rendered to Formula/testlens.rb at release time.
class Testlens < Formula
  desc "CLI for analysing test executions and flaky tests"
  homepage "https://testlens.app"
  version "1.2.0"
  license "Apache-2.0"

  livecheck do
    url "https://github.com/testlens-app/cli/releases/latest"
    strategy :github_latest
  end

  on_macos do
    if Hardware::CPU.arm?
      url "https://github.com/testlens-app/cli/releases/download/v#{version}/testlens-macos-aarch64-#{version}.zip"
      sha256 "c7cb6653f4e0b259b63f1a8830a5f1c92e6c685c71136d7ab55b30157df02217"
    else
      odie "testlens is only available for Apple Silicon macOS"
    end
  end

  on_linux do
    if Hardware::CPU.intel? && Hardware::CPU.is_64_bit?
      url "https://github.com/testlens-app/cli/releases/download/v#{version}/testlens-linux-amd64-#{version}.zip"
      sha256 "cd7df2c775db01af96d06e7b7c4393f22d686868e736a9cfdd006a213a913337"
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
